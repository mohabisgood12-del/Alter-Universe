package com.example.alter.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.alter.ui.theme.AlterAmber
import com.example.alter.ui.theme.AlterAuroraBackdrop
import com.example.alter.ui.theme.AlterCrimson
import com.example.alter.ui.theme.AlterCyan
import com.example.alter.ui.theme.AlterEmerald
import com.example.alter.ui.theme.AlterGlassSurface
import com.example.alter.ui.theme.AlterMagenta
import com.example.alter.ui.theme.AlterObsidian
import com.example.alter.ui.theme.AlterSlateCard
import com.example.alter.ui.theme.AlterTextSecondary
import com.example.alter.ui.theme.AlterViolet
import com.example.alter.viewmodel.AlterUiState
import com.example.alter.viewmodel.AlterViewModel
import com.example.alter.viewmodel.AppDestination
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun MainMenuScreen(
    state: AlterUiState,
    vm: AlterViewModel,
    onRequestSignIn: () -> Unit = {}
) {
    var showAccountPanel by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val hazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
            Image(
                painter = painterResource(id = R.drawable.img_hero_prime_world_1796790532133),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.34f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                AlterObsidian.copy(alpha = 0.42f),
                                AlterObsidian.copy(alpha = 0.78f),
                                AlterObsidian.copy(alpha = 0.96f)
                            )
                        )
                    )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .testTag("main_menu_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand & Google Account Chip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Surface(
                            color = AlterCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(1.dp, AlterCyan.copy(alpha = 0.35f), RoundedCornerShape(50))
                        ) {
                            Text(
                                text = if (state.isSignedIn) "CLOUD PROFILE • SYNC ENABLED" else "LOCAL SESSION • GUEST MODE",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Alter",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                    }

                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 24.dp,
                        borderColor = if (state.isSignedIn) AlterEmerald.copy(alpha = 0.55f) else AlterAmber.copy(alpha = 0.5f),
                        modifier = Modifier
                            .clickable { showAccountPanel = !showAccountPanel }
                            .testTag("toggle_auth_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = "Account",
                                tint = if (state.isSignedIn) AlterEmerald else AlterAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isSignedIn) state.username else "Guest",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Expandable Google Account Summary & Sign-Out Panel
            item {
                AnimatedVisibility(
                    visible = showAccountPanel,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterCyan.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = AlterEmerald, modifier = Modifier.size(18.dp))
                                Text(
                                    if (state.isSignedIn) "Cloud Account" else "Local Guest Profile",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlterCyan
                                )
                            }
                            Text(
                                text = state.username,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            if (state.userEmail.isNotBlank()) {
                                Text(
                                    text = state.userEmail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlterTextSecondary
                                )
                            }
                            Text(
                                text = "Worlds, custom planets, Reality Cards, and multiplayer presence sync automatically with your Google account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AlterTextSecondary
                            )
                            if (!state.isSignedIn) {
                                Text(
                                    "Your worlds and progress stay on this device until you connect an account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AlterTextSecondary
                                )
                                OutlinedButton(
                                    onClick = onRequestSignIn,
                                    modifier = Modifier.fillMaxWidth().testTag("guest_sign_in_button")
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = AlterCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Sign in to enable cloud sync", color = AlterCyan)
                                }
                            }
                            if (state.isSignedIn) {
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
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = AlterCrimson, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Sign Out", color = AlterCrimson)
                                }
                            }
                        }
                    }
                }
            }

            // Expressive Hero World Showcase
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(AlterCyan.copy(alpha = 0.7f), AlterViolet.copy(alpha = 0.7f), AlterMagenta.copy(alpha = 0.5f))),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_prime_world_1796790532133),
                        contentDescription = "Alter Prime Universe",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        AlterObsidian.copy(alpha = 0.45f),
                                        AlterObsidian.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Surface(
                        color = AlterViolet.copy(alpha = 0.30f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .border(1.dp, AlterViolet.copy(alpha = 0.65f), RoundedCornerShape(50))
                    ) {
                        Text(
                            text = state.activePlan.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(state.activeWorld.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Reality Cards • Living City • Shared Physics Universe",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }

            // Clear session and save-state feedback.
            item {
                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 16.dp,
                    borderColor = if (state.isSignedIn) AlterEmerald.copy(alpha = 0.42f) else AlterAmber.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (state.isSignedIn) "CLOUD PROFILE ACTIVE" else "GUEST MODE ACTIVE",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (state.isSignedIn) AlterEmerald else AlterAmber
                            )
                            Text(
                                if (state.isSignedIn) "Your account can sync supported progress." else "Progress is stored on this device. Sign-in is optional.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AlterTextSecondary
                            )
                        }
                        Icon(
                            if (state.isSignedIn) Icons.Rounded.VerifiedUser else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (state.isSignedIn) AlterEmerald else AlterAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Primary Launch + What-If Lab CTA Row
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { vm.navigate(AppDestination.PLAY_WORLD) },
                        colors = ButtonDefaults.buttonColors(containerColor = AlterCyan, contentColor = AlterObsidian),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(58.dp)
                            .testTag("enter_prime_world_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("PLAY WORLD", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = { vm.navigate(AppDestination.WHAT_IF_LAB) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("menu_whatif_tile")
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = AlterViolet)
                        Spacer(Modifier.width(6.dp))
                        Text("What-If", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                }
            }

            if (!state.onboardingDone) {
                item {
                    OnboardingWalkthroughCard(
                        hazeState = hazeState,
                        onFinish = { vm.completeOnboarding() }
                    )
                }
            }

            // Quick World Portals Strip (Qualitative Gravity Profiles, zero numbers)
            item {
                Text("PORTAL DESTINATIONS", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.worlds, key = { it.id }) { w ->
                        val active = w.id == state.activeWorld.id
                        val gravityProfile = when {
                            w.baseGravityY > -4f -> "Orbital Drift"
                            w.baseGravityY > -8f -> "Lunar Low-G"
                            w.baseGravityY < -12f -> "Heavy World"
                            else -> "Earth-Like"
                        }
                        AlterGlassSurface(
                            hazeState = hazeState,
                            cornerRadius = 18.dp,
                            borderColor = if (active) AlterCyan else AlterSlateCard,
                            fallbackColor = if (active) AlterCyan.copy(alpha = 0.16f) else AlterSlateCard.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clickable {
                                    vm.switchWorld(w)
                                    vm.navigate(AppDestination.PLAY_WORLD)
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp).width(168.dp)) {
                                Text(w.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "$gravityProfile • ${w.visibility.replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) AlterCyan else AlterTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Core Sandbox Systems (Expressive Gradient Tiles, Zero Numbers)
            item {
                Text("SANDBOX SYSTEMS", style = MaterialTheme.typography.labelMedium, color = AlterViolet)
            }
            item {
                CompactModuleRow(
                    hazeState = hazeState,
                    left = ModuleBtn(
                        title = "Reality Cards",
                        subtitle = if (state.activeCards.isEmpty()) "Bend physics & time" else "Active laws running",
                        icon = Icons.Rounded.Style,
                        accent = AlterViolet,
                        dest = AppDestination.CARD_INVENTORY,
                        tag = "menu_cards_tile"
                    ),
                    right = ModuleBtn(
                        title = "World Builder",
                        subtitle = "Sculpt & Snapshots",
                        icon = Icons.Rounded.Construction,
                        accent = AlterEmerald,
                        dest = AppDestination.BUILDING_EDITOR,
                        tag = "menu_builder_tile"
                    ),
                    onNavigate = vm::navigate
                )
            }
            item {
                CompactModuleRow(
                    hazeState = hazeState,
                    left = ModuleBtn(
                        title = "Worlds & Map",
                        subtitle = "Portals & Continents",
                        icon = Icons.Rounded.Public,
                        accent = AlterCyan,
                        dest = AppDestination.WORLD_SELECT,
                        tag = "menu_worlds_tile"
                    ),
                    right = ModuleBtn(
                        title = "Notes & Beacons",
                        subtitle = "Explore & Leave Marks",
                        icon = Icons.Rounded.NoteAlt,
                        accent = AlterAmber,
                        dest = AppDestination.NOTES_DISCOVERIES,
                        tag = "menu_notes_tile"
                    ),
                    onNavigate = vm::navigate
                )
            }
            item {
                CompactModuleRow(
                    hazeState = hazeState,
                    left = ModuleBtn(
                        title = "Community",
                        subtitle = "Live Realms & Votes",
                        icon = Icons.Rounded.Groups,
                        accent = AlterEmerald,
                        dest = AppDestination.SOCIAL_HUB,
                        tag = "menu_social_tile"
                    ),
                    right = ModuleBtn(
                        title = "BYO AI Studio",
                        subtitle = if (state.aiConnectionInfo.isConnected) "Provider Connected" else "Optional Studio Key",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = AlterMagenta,
                        dest = AppDestination.CREATOR_STUDIO,
                        tag = "menu_studio_tile"
                    ),
                    onNavigate = vm::navigate
                )
            }
            item {
                CompactModuleRow(
                    hazeState = hazeState,
                    left = ModuleBtn(
                        title = "Plans (${state.activePlan.displayName})",
                        subtitle = "Google Play Upgrades",
                        icon = Icons.Rounded.WorkspacePremium,
                        accent = AlterAmber,
                        dest = AppDestination.SUBSCRIPTIONS,
                        tag = "menu_plans_tile"
                    ),
                    right = ModuleBtn(
                        title = "Safety & Settings",
                        subtitle = "Renderer, Privacy",
                        icon = Icons.Rounded.Settings,
                        accent = AlterTextSecondary,
                        dest = AppDestination.SETTINGS,
                        tag = "menu_settings_tile"
                    ),
                    onNavigate = vm::navigate
                )
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.navigate(AppDestination.WORLD_MAP) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("menu_map_tile")
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Map")
                    }
                    OutlinedButton(
                        onClick = { vm.navigate(AppDestination.MODERATION) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("menu_moderation_tile")
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Safety")
                    }
                    OutlinedButton(
                        onClick = { vm.navigate(AppDestination.PLAYER_PROFILE) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("menu_profile_tile")
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Profile")
                    }
                }
            }
        }
    }
}

private data class ModuleBtn(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val dest: AppDestination,
    val tag: String
)

@Composable
private fun CompactModuleRow(
    hazeState: HazeState,
    left: ModuleBtn,
    right: ModuleBtn,
    onNavigate: (AppDestination) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CompactModuleCard(hazeState, left, onNavigate, Modifier.weight(1f))
        CompactModuleCard(hazeState, right, onNavigate, Modifier.weight(1f))
    }
}

@Composable
private fun CompactModuleCard(
    hazeState: HazeState,
    spec: ModuleBtn,
    onNavigate: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    AlterGlassSurface(
        hazeState = hazeState,
        cornerRadius = 18.dp,
        borderColor = spec.accent.copy(alpha = 0.36f),
        modifier = modifier
            .clickable { onNavigate(spec.dest) }
            .testTag(spec.tag)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(spec.accent.copy(alpha = 0.16f))
            ) {
                Icon(spec.icon, contentDescription = spec.title, tint = spec.accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(spec.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
                Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = AlterTextSecondary, maxLines = 1)
            }
        }
    }
}

private data class OnboardingStep(val title: String, val body: String, val accent: Color)

@Composable
private fun OnboardingWalkthroughCard(
    hazeState: HazeState,
    onFinish: () -> Unit
) {
    val steps = remember {
        listOf(
            OnboardingStep(
                "Welcome to Alter",
                "Explore a living open world with traffic lights, drivable vehicles, reactive citizens, and shared physics.",
                AlterCyan
            ),
            OnboardingStep(
                "Reality Cards",
                "Bend gravity, time, magnetism, weather, and material laws in real time — or fuse cards into new synergies.",
                AlterViolet
            ),
            OnboardingStep(
                "Portals & Personal Worlds",
                "Step through portals to travel between worlds, create your own planet, or test safely inside What-If Lab.",
                AlterEmerald
            ),
            OnboardingStep(
                "Synced Per World",
                "Structures, terrain edits, and player poses save automatically per world and sync securely with your account.",
                AlterAmber
            )
        )
    }
    var page by remember { mutableIntStateOf(0) }
    val current = steps[page]

    AlterGlassSurface(
        hazeState = hazeState,
        cornerRadius = 20.dp,
        borderColor = current.accent.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(current.title, style = MaterialTheme.typography.titleMedium, color = current.accent)
                OutlinedButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(current.body, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == page) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (idx == page) current.accent else Color(0xFF475569))
                        )
                    }
                }
                Button(
                    onClick = {
                        if (page < steps.lastIndex) page += 1 else onFinish()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = current.accent, contentColor = AlterObsidian),
                    modifier = Modifier.testTag("onboarding_next_button")
                ) {
                    Text(if (page < steps.lastIndex) "Next" else "Get Started")
                }
            }
        }
    }
}
