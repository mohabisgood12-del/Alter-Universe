package com.example.alter.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.alter.data.remote.AiCreationKind
import com.example.alter.data.subscriptions.SubscriptionPlan
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.ui.theme.AlterAmber
import com.example.alter.ui.theme.AlterAuroraBackdrop
import com.example.alter.ui.theme.AlterCrimson
import com.example.alter.ui.theme.AlterCyan
import com.example.alter.ui.theme.AlterEmerald
import com.example.alter.ui.theme.AlterGlassSurface
import com.example.alter.ui.theme.AlterObsidian
import com.example.alter.ui.theme.AlterTextSecondary
import com.example.alter.ui.theme.AlterViolet
import com.example.alter.viewmodel.AlterUiState
import com.example.alter.viewmodel.AlterViewModel
import com.example.alter.viewmodel.AppDestination
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorStudioAndApiScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    var selectedProvider by remember { mutableStateOf(state.aiConnectionInfo.provider) }
    var modelInput by remember { mutableStateOf(state.aiConnectionInfo.model) }
    var apiKeyInput by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(AiCreationKind.STRUCTURE) }
    var prompt by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("BYO AI Creation Studio") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.MAIN_MENU) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AlterObsidian.copy(alpha = 0.72f))
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterViolet.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Bring Your Own AI Credentials (Optional)", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Text(
                                "Alter remains completely playable without AI. Your API key is encrypted with Android KeyStore AES-GCM, kept private to your device, and sent only to your selected provider when you tap Generate.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (state.aiConnectionInfo.isConnected) {
                                    "Connected: ${state.aiConnectionInfo.provider} (${state.aiConnectionInfo.model})"
                                } else {
                                    "Status: No external AI credential stored"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.aiConnectionInfo.isConnected) AlterEmerald else AlterAmber
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("OpenAI", "Anthropic", "Gemini").forEach { p ->
                                    FilterChip(
                                        selected = selectedProvider == p,
                                        onClick = {
                                            selectedProvider = p
                                            modelInput = when (p) {
                                                "Anthropic" -> "claude-3-5-haiku-latest"
                                                "Gemini" -> "gemini-2.0-flash"
                                                else -> "gpt-4o-mini"
                                            }
                                        },
                                        label = { Text(p) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = modelInput,
                                onValueChange = { modelInput = it },
                                label = { Text("Model ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("Your Provider API Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("byo_api_key_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (apiKeyInput.isNotBlank()) {
                                            vm.saveAiCredentials(selectedProvider, modelInput, apiKeyInput)
                                            apiKeyInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("save_ai_key_button")
                                ) { Text("Encrypt & Save Key") }
                                if (state.aiConnectionInfo.isConnected) {
                                    OutlinedButton(onClick = { vm.disconnectAiCredentials() }) {
                                        Text("Disconnect & Wipe", color = AlterCrimson)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Sandboxed Blueprint Generator", style = MaterialTheme.typography.titleMedium, color = AlterViolet)
                            Text(
                                "Outputs are strictly validated against Alter's JSON asset schema — arbitrary generated scripts are never executed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlterTextSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AiCreationKind.entries.take(3).forEach { k ->
                                    FilterChip(selected = selectedKind == k, onClick = { selectedKind = k }, label = { Text(k.name) })
                                }
                            }
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                label = { Text("Describe structure, creature, or quest concept") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (state.aiStatusMessage.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.aiStatusMessage, style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { vm.runByoAiGeneration(selectedKind, prompt) },
                                enabled = !state.aiGenerating,
                                modifier = Modifier.fillMaxWidth().testTag("generate_ai_blueprint_button")
                            ) {
                                if (state.aiGenerating) CircularProgressIndicator()
                                else Text("Generate Validated Asset (Uses Your API Quota)")
                            }
                        }
                    }
                }

                state.latestAiBlueprint?.let { bp ->
                    item {
                        AlterGlassSurface(
                            hazeState = hazeState,
                            cornerRadius = 18.dp,
                            borderColor = AlterEmerald
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(bp.title, style = MaterialTheme.typography.titleMedium, color = AlterEmerald)
                                Text(bp.summary, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Text(
                                    "Shape: ${bp.suggestedShape} • Material: ${bp.suggestedMaterial}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AlterCyan
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { vm.instantiateAiBlueprintInWorld(bp) }) {
                                    Text("Spawn Asset in World")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    val activity = LocalContext.current as? Activity

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Plans & Entitlements") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.MAIN_MENU) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AlterObsidian.copy(alpha = 0.72f))
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 18.dp,
                        borderColor = AlterEmerald.copy(alpha = 0.7f),
                        fallbackColor = AlterEmerald.copy(alpha = 0.14f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${state.activePlan.displayName.uppercase()} TIER ACTIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterEmerald
                            )
                            Text(
                                text = "All standard Reality Cards stay unlocked for everyone. Paid tiers verify through Google Play Billing and unlock only after server confirmation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            OutlinedButton(
                                onClick = { vm.restorePlayPurchases() },
                                modifier = Modifier.testTag("restore_purchases_button")
                            ) {
                                Text("Restore Google Play Purchases")
                            }
                        }
                    }
                }

                items(SubscriptionPlan.entries, key = { it.code }) { plan ->
                    val isCurrent = plan == state.activePlan
                    val billingLabel = plan.playProductId?.let { pid -> state.playBillingState.storeLabelsByProductId[pid] }
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 18.dp,
                        borderColor = if (isCurrent) AlterCyan else Color(plan.accentHex).copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(plan.displayName, style = MaterialTheme.typography.titleLarge, color = Color(plan.accentHex))
                                Text(
                                    text = when {
                                        plan == SubscriptionPlan.EXPLORER -> "FREE"
                                        !billingLabel.isNullOrBlank() -> "Google Play Ready"
                                        else -> plan.tierSummary
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            plan.perks.forEach { perk ->
                                Text("• $perk", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (plan == SubscriptionPlan.EXPLORER) {
                                        vm.switchSubscriptionPlan(plan)
                                    } else {
                                        vm.purchaseSubscriptionPlan(activity, plan)
                                    }
                                },
                                enabled = !isCurrent,
                                modifier = Modifier.testTag("select_plan_${plan.code}")
                            ) {
                                Text(
                                    when {
                                        isCurrent -> "Current Plan"
                                        plan == SubscriptionPlan.EXPLORER -> "Select ${plan.displayName}"
                                        else -> "Subscribe via Google Play"
                                    }
                                )
                            }
                        }
                    }
                }

                if (state.billingHistory.isNotEmpty()) {
                    item { Text("VERIFICATION RECEIPTS", style = MaterialTheme.typography.labelMedium, color = AlterCyan) }
                    items(state.billingHistory, key = { it.id }) { entry ->
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(entry.planName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(entry.modeLabel, style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                                }
                                Text(entry.status, style = MaterialTheme.typography.labelMedium, color = AlterEmerald)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    var targetId by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("Griefing / Protected Region Bypass") }
    var details by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This permanently deletes all locally saved worlds, personal planets, notes, What-If experiments, encrypted API keys, and synced cloud records.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        vm.deleteAllLocalData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlterCrimson)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Moderation, Safety & Privacy") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.MAIN_MENU) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AlterObsidian.copy(alpha = 0.72f))
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Privacy & Age-Appropriate Controls", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("public", "friends", "private").forEach { mode ->
                                    FilterChip(
                                        selected = state.privacyMode == mode,
                                        onClick = { vm.updatePrivacySettings(state.ageTier, mode) },
                                        label = { Text(mode.uppercase()) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("teen", "adult").forEach { tier ->
                                    FilterChip(
                                        selected = state.ageTier == tier,
                                        onClick = { vm.updatePrivacySettings(tier, state.privacyMode) },
                                        label = { Text("Safety Tier: ${tier.uppercase()}") }
                                    )
                                }
                            }
                        }
                    }
                }

                item { PrivacyPolicyAndDataSafetyCard(hazeState = hazeState, onRequestDeleteAll = { showDeleteConfirm = true }) }

                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Submit Moderation Report", style = MaterialTheme.typography.titleMedium, color = AlterCrimson)
                            OutlinedTextField(value = targetId, onValueChange = { targetId = it }, label = { Text("Target Player / Object / Note") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    vm.submitModerationReport("player", targetId.ifBlank { "unknown" }, reason, details)
                                    targetId = ""
                                    details = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AlterCrimson)
                            ) { Text("Log Report") }
                        }
                    }
                }

                item { Text("SUBMITTED REPORTS", style = MaterialTheme.typography.labelMedium, color = AlterAmber) }
                items(state.reports, key = { it.id }) { rep ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("${rep.targetType.uppercase()} • ${rep.targetId}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("${rep.reason} • Status: ${rep.status}", style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPolicyAndDataSafetyCard(
    hazeState: HazeState,
    onRequestDeleteAll: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    AlterGlassSurface(
        hazeState = hazeState,
        cornerRadius = 18.dp,
        borderColor = AlterEmerald.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().testTag("privacy_policy_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Privacy Policy & Data Safety", style = MaterialTheme.typography.titleMedium, color = AlterEmerald)
            Text(
                "Worlds, buildings, notes, and card favorites are saved per account and on your device. No ad trackers, contacts, or background location data are collected.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE2E8F0)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide Data Safety Details" else "Read Data Safety Notes")
            }
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "• Local & Cloud Sync: Worlds, edits, and preferences sync with your authenticated Google account.\n" +
                        "• Encryption: Any personal AI key is encrypted with Android KeyStore AES-GCM and never uploaded.\n" +
                        "• Account & Data Deletion: Use the button below to wipe all saved worlds, notes, and credentials immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlterTextSecondary
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRequestDeleteAll,
                modifier = Modifier.fillMaxWidth().testTag("delete_all_data_button")
            ) {
                Text("Delete All Local Data", color = AlterCrimson)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndSettingsScreen(state: AlterUiState, vm: AlterViewModel, isProfileMode: Boolean) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var supaUrl by remember { mutableStateOf(state.backendConfig.supabaseUrl) }
    var supaAnon by remember { mutableStateOf(state.backendConfig.supabaseAnonKey) }
    var wsUrl by remember { mutableStateOf(state.backendConfig.multiplayerWsUrl) }
    var savedMsg by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This removes all saved worlds, personal planets, buildings, notes, and credentials stored on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        vm.deleteAllLocalData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlterCrimson)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text(if (isProfileMode) "Architect Profile" else "Graphics & Settings") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.MAIN_MENU) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AlterObsidian.copy(alpha = 0.72f))
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isProfileMode) {
                    item {
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(state.username, style = MaterialTheme.typography.headlineMedium, color = AlterCyan)
                                Text(
                                    "Plan: ${state.activePlan.displayName} • Privacy: ${state.privacyMode.replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AlterAmber
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("Reality Cards: All Standard Cards Playable", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                                Text(
                                    if (state.discoveries.any { it.discovered }) "Discoveries: Beacons Explored" else "Discoveries: Ready to Explore",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White
                                )
                                Text(
                                    if (state.experiments.isEmpty()) "What-If Branches: None Saved Yet" else "What-If Branches: Saved Chambers Active",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White
                                )
                                Text(
                                    if (state.snapshots.isEmpty()) "World Checkpoints: Ready" else "World Checkpoints: Recovery Points Ready",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White
                                )
                                if (state.isSignedIn) {
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            signOutFromAlter(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                beforeFirebaseSignOut = { vm.cleanupBeforeSignOut() }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = AlterCrimson)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sign Out", color = AlterCrimson)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Camera, Visual Theme & Performance", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Spacer(Modifier.height(6.dp))
                            Text("Camera Mode", style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                CameraMode.entries.take(3).forEach { mode ->
                                    FilterChip(selected = state.cameraMode == mode, onClick = { vm.setCameraMode(mode) }, label = { Text(mode.displayName) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                CameraMode.entries.drop(3).forEach { mode ->
                                    FilterChip(selected = state.cameraMode == mode, onClick = { vm.setCameraMode(mode) }, label = { Text(mode.displayName) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Visual Theme", style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VisualThemeMode.entries.take(2).forEach { t ->
                                    FilterChip(selected = state.visualTheme == t, onClick = { vm.setVisualTheme(t) }, label = { Text(t.displayName) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VisualThemeMode.entries.drop(2).forEach { t ->
                                    FilterChip(selected = state.visualTheme == t, onClick = { vm.setVisualTheme(t) }, label = { Text(t.displayName) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Mobile Graphics Quality", style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GraphicsQuality.entries.forEach { q ->
                                    FilterChip(selected = state.graphicsQuality == q, onClick = { vm.setGraphicsQuality(q) }, label = { Text(q.name) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val phaseDesc = when {
                                state.timeOfDayHours < 5.5f || state.timeOfDayHours >= 20.0f -> "Night Sky"
                                state.timeOfDayHours < 8.0f -> "Early Dawn"
                                state.timeOfDayHours < 16.5f -> "Bright Day"
                                else -> "Golden Hour"
                            }
                            Text(
                                "Atmosphere Phase: $phaseDesc",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterTextSecondary
                            )
                            Slider(
                                value = state.timeOfDayHours,
                                onValueChange = { vm.setTimeOfDay(it) },
                                valueRange = 0f..24f,
                                modifier = Modifier.testTag("settings_time_slider")
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Auto Day/Night Cycle", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Switch(
                                    checked = state.autoDayNight,
                                    onCheckedChange = { vm.setAutoDayNight(it) },
                                    modifier = Modifier.testTag("settings_auto_daynight_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Synthesized Sound Effects", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Switch(
                                    checked = state.soundEnabled,
                                    onCheckedChange = { vm.setSoundEnabled(it) },
                                    modifier = Modifier.testTag("settings_sound_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Haptic Feedback", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Switch(
                                    checked = state.hapticsEnabled,
                                    onCheckedChange = { vm.setHapticsEnabled(it) },
                                    modifier = Modifier.testTag("settings_haptics_switch")
                                )
                            }
                        }
                    }
                }

                item { PrivacyPolicyAndDataSafetyCard(hazeState = hazeState, onRequestDeleteAll = { showDeleteConfirm = true }) }

                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Advanced Server Settings", style = MaterialTheme.typography.titleMedium, color = AlterEmerald)
                                OutlinedButton(
                                    onClick = { showAdvanced = !showAdvanced },
                                    modifier = Modifier.testTag("toggle_advanced_server_settings")
                                ) {
                                    Text(if (showAdvanced) "Hide" else "Configure")
                                }
                            }
                            Text(
                                "Optional custom host configuration for private community realms.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlterTextSecondary
                            )
                            if (showAdvanced) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = supaUrl, onValueChange = { supaUrl = it }, label = { Text("Cloud Project URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(value = supaAnon, onValueChange = { supaAnon = it }, label = { Text("Public Client Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(value = wsUrl, onValueChange = { wsUrl = it }, label = { Text("Dedicated Host Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                if (savedMsg.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(savedMsg, style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    vm.saveBackendSettings(supaUrl, supaAnon, wsUrl)
                                    savedMsg = "Saved server settings."
                                }) { Text("Save & Connect") }
                            }
                        }
                    }
                }
            }
        }
    }
}
