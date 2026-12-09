package com.example.alter.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class SupabaseAuthRequest(
    val email: String,
    val password: String
)

data class SupabaseUserDto(
    val id: String? = null,
    val email: String? = null
)

data class SupabaseAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    val user: SupabaseUserDto? = null
)

data class SupabaseNoteDto(
    val id: String? = null,
    @Json(name = "world_id") val worldId: String,
    @Json(name = "target_type") val targetType: String,
    @Json(name = "target_id") val targetId: String,
    val title: String,
    val body: String,
    @Json(name = "pos_x") val posX: Float,
    @Json(name = "pos_y") val posY: Float,
    @Json(name = "pos_z") val posZ: Float
)

interface SupabaseRestApi {
    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseAuthRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithPassword(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseAuthRequest
    ): Response<SupabaseAuthResponse>

    @GET("rest/v1/notes?select=*")
    suspend fun fetchNotes(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("world_id") worldFilter: String
    ): Response<List<SupabaseNoteDto>>

    @POST("rest/v1/notes")
    suspend fun publishNote(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body note: SupabaseNoteDto
    ): Response<List<SupabaseNoteDto>>
}

object SupabaseClientFactory {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun create(baseUrl: String): SupabaseRestApi? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return null
        val retrofit = Retrofit.Builder()
            .baseUrl("$trimmed/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        return retrofit.create(SupabaseRestApi::class.java)
    }
}
