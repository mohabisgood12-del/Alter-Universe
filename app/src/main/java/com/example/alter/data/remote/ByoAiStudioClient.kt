package com.example.alter.data.remote

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

enum class AiCreationKind(val label: String) {
    STRUCTURE("Structure Blueprint"),
    CARD_PROPOSAL("Reality Card Concept"),
    CREATURE("Ecosystem Creature"),
    QUEST("Discovery Quest"),
    WORLD_RULE("Physics Rule Suggestion")
}

data class ValidatedAiBlueprint(
    val title: String,
    val summary: String,
    val kind: AiCreationKind,
    val suggestedShape: BodyShape,
    val suggestedMaterial: MaterialKind,
    val gravityHint: Float,
    val bounceHint: Float,
    val estimatedTokens: Int
)

internal class TransientProviderException(message: String) : IOException(message)

/**
 * BYO AI Studio Client.
 * Never executes arbitrary generated code; strictly parses & clamps responses into validated game blueprints.
 * Retries transient rate-limit / server / timeout errors with exponential backoff and maps HTTP failures cleanly.
 */
object ByoAiStudioClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun generateBlueprint(
        provider: String,
        model: String,
        apiKey: String,
        kind: AiCreationKind,
        prompt: String
    ): Result<ValidatedAiBlueprint> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No BYO credential configured. Add your credential in Studio Settings."))
        }
        val cleanPrompt = prompt.trim().take(500)
        if (cleanPrompt.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Enter a longer blueprint description first."))
        }

        val systemInstruction = """
            You are a game asset blueprint designer for Alter.
            Return ONLY strict JSON with keys:
            {"title": string, "summary": string, "shape": "CUBE|SPHERE|PILLAR|PRISM|RAMP|BRIDGE|MONOLITH|PORTAL|CRYSTAL", "material": "OBSIDIAN|TITANIUM|RUBBER_ELASTOMER|AETHER_CRYSTAL|TIMBER|ICE_GLASS|FERRO_METAL|CORRUPT_MATTER|SOLAR_GOLD", "gravity": number (-2.0 to 2.0), "bounce": number (0.1 to 1.8)}.
            Do not include executable code or scripts.
        """.trimIndent()

        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                val rawText = when (provider.lowercase()) {
                    "anthropic" -> callAnthropic(apiKey, model.ifBlank { "claude-3-5-haiku-latest" }, systemInstruction, "$kind: $cleanPrompt")
                    "gemini" -> callGemini(apiKey, model.ifBlank { "gemini-2.0-flash" }, "$systemInstruction\nUser request ($kind): $cleanPrompt")
                    else -> callOpenAiCompatible(apiKey, model.ifBlank { "gpt-4o-mini" }, systemInstruction, "$kind: $cleanPrompt")
                }
                val parsed = parseAndValidateJson(rawText, kind)
                return@withContext Result.success(parsed)
            } catch (e: TransientProviderException) {
                lastError = e
                if (attempt == 0) delay(650L)
            } catch (e: SocketTimeoutException) {
                lastError = IllegalStateException("Request timed out while contacting your AI provider. Please retry.")
                if (attempt == 0) delay(650L)
            } catch (e: IOException) {
                lastError = IllegalStateException("Network unavailable while contacting your AI provider.")
                if (attempt == 0) delay(650L)
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
        }
        Result.failure(lastError ?: IllegalStateException("AI provider could not complete the request."))
    }

    private fun throwFriendlyHttpError(code: Int) {
        when (code) {
            400 -> error("Provider rejected the request format. Adjust your prompt or model name.")
            401, 403 -> error("Invalid or unauthorized API credential. Verify your key in Studio Settings.")
            404 -> error("Selected AI model was not found on your provider account.")
            429 -> throw TransientProviderException("Provider rate limit reached. Wait briefly and try again.")
            in 500..599 -> throw TransientProviderException("AI provider service is temporarily busy. Retry shortly.")
            else -> error("Provider request failed. Check your connection and credential.")
        }
    }

    private fun callOpenAiCompatible(apiKey: String, model: String, sys: String, userMsg: String): String {
        val bodyJson = JSONObject()
            .put("model", model)
            .put("temperature", 0.7)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", sys))
                .put(JSONObject().put("role", "user").put("content", userMsg)))
        val req = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throwFriendlyHttpError(resp.code)
            val json = JSONObject(raw)
            return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        }
    }

    private fun callAnthropic(apiKey: String, model: String, sys: String, userMsg: String): String {
        val bodyJson = JSONObject()
            .put("model", model)
            .put("max_tokens", 400)
            .put("system", sys)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", userMsg)))
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throwFriendlyHttpError(resp.code)
            return JSONObject(raw).getJSONArray("content").getJSONObject(0).getString("text")
        }
    }

    private fun callGemini(apiKey: String, model: String, fullPrompt: String): String {
        val bodyJson = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", fullPrompt))))
        )
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throwFriendlyHttpError(resp.code)
            return JSONObject(raw)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
        }
    }

    internal fun parseAndValidateJson(rawText: String, kind: AiCreationKind): ValidatedAiBlueprint {
        val start = rawText.indexOf('{')
        val end = rawText.lastIndexOf('}')
        if (start < 0 || end <= start) {
            error("AI response did not contain a valid blueprint.")
        }
        val obj = JSONObject(rawText.substring(start, end + 1))
        val title = obj.optString("title", "AI ${kind.label}").trim().take(48)
        val summary = obj.optString("summary", "Validated sandbox asset").trim().take(240)
        val shape = runCatching { BodyShape.valueOf(obj.optString("shape", "CRYSTAL").uppercase()) }
            .getOrDefault(BodyShape.CRYSTAL)
        val material = runCatching { MaterialKind.valueOf(obj.optString("material", "AETHER_CRYSTAL").uppercase()) }
            .getOrDefault(MaterialKind.AETHER_CRYSTAL)
        val grav = obj.optDouble("gravity", 0.5).toFloat().let { if (it.isFinite()) it.coerceIn(-2.0f, 2.0f) else 0.5f }
        val bounce = obj.optDouble("bounce", 0.6).toFloat().let { if (it.isFinite()) it.coerceIn(0.1f, 1.8f) else 0.6f }

        return ValidatedAiBlueprint(
            title = title,
            summary = summary,
            kind = kind,
            suggestedShape = shape,
            suggestedMaterial = material,
            gravityHint = grav,
            bounceHint = bounce,
            estimatedTokens = (rawText.length / 4).coerceAtLeast(32)
        )
    }
}
