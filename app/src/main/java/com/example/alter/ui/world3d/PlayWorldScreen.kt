package com.example.alter.ui.world3d

import android.content.Intent

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.AlterGodotActivity
import com.example.alter.data.remote.MultiplayerConnectionState
import com.example.alter.engine.cards.RealityCardCatalog
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.render.WorldRenderCallbacks
import com.example.alter.engine.render.WorldRenderState
import com.example.alter.engine.world.SignalPhase
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.ui.theme.AlterAmber
import com.example.alter.ui.theme.AlterCrimson
import com.example.alter.ui.theme.AlterCyan
import com.example.alter.ui.theme.AlterEmerald
import com.example.alter.ui.theme.AlterGlassSurface
import com.example.alter.ui.theme.AlterObsidian
import com.example.alter.ui.theme.AlterSlateCard
import com.example.alter.ui.theme.AlterViolet
import com.example.alter.viewmodel.AlterUiState
import com.example.alter.viewmodel.AlterViewModel
import com.example.alter.viewmodel.AppDestination
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun PlayWorldScreen(
    state: AlterUiState,
    vm: AlterViewModel
) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val context = LocalContext.current

    val hazeState = remember { HazeState() }
    val hotbarCards = remember {
        listOf("rc_001", "rc_002", "rc_101", "rc_051", "rc_251", "rc_601")
            .mapNotNull { RealityCardCatalog.getById(it) }
    }

    val pPos = state.player.position
    val nearestCar = state.vehicles
        .map { it to (it.position - pPos).length() }
        .minByOrNull { it.second }
    val nearestCitizen = state.citizens
        .map { it to (it.position - pPos).length() }
        .minByOrNull { it.second }
    val nearestLight = state.trafficLights
        .minByOrNull { tl ->
            val dx = tl.x - pPos.x
            val dz = tl.z - pPos.z
            dx * dx + dz * dz
        }
    val drivenCar = state.drivenVehicleId?.let { vid -> state.vehicles.firstOrNull { it.id == vid } }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        // Fullscreen PBR Filament 3D Viewport (with Low-Tier Canvas fallback via WorldRenderer)
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            WorldViewportRouter(
                state = WorldRenderState(
                    worldSeed = state.activeWorld.seed,
                    terrainDeltas = state.terrainDeltas,
                    bodies = state.bodies,
                    constraints = state.constraints,
                    trafficLights = state.trafficLights,
                    vehicles = state.vehicles,
                    citizens = state.citizens,
                    env = state.physicsEnv,
                    player = state.player,
                    peers = state.peerPlayers,
                    notes = state.notes,
                    discoveries = state.discoveries,
                    cameraMode = state.cameraMode,
                    visualTheme = state.visualTheme,
                    quality = state.graphicsQuality,
                    timeOfDayHours = state.timeOfDayHours,
                    selectedBodyId = state.selectedBodyId,
                    isGrabToolActive = state.isGrabToolActive,
                    lastShockwaveTimeMs = state.lastShockwaveTimeMs
                ),
                callbacks = WorldRenderCallbacks(
                    onCameraDrag = { dx, dy -> vm.rotateCamera(dx, dy) },
                    onSelectBody = { id -> vm.selectBody(id) },
                    onFlingBody = { id, impulse -> vm.applyImpulseToBody(id, impulse) }
                )
            )
        }

        // Top Frosted Telemetry, Traffic Signal, Multiplayer Presence & Mini-Radar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { vm.navigate(AppDestination.MAIN_MENU) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.62f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("hud_back_menu_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Main Menu")
                    }
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(context, AlterGodotActivity::class.java).apply {
                                    putExtra(AlterGodotActivity.EXTRA_WORLD_ID, state.activeWorld.id)
                                    putExtra(AlterGodotActivity.EXTRA_PLAYER_NAME, state.username)
                                    putExtra(AlterGodotActivity.EXTRA_ACTIVE_CARD_IDS, state.activeCards.joinToString(",") { it.id })
                                }
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AlterViolet.copy(alpha = 0.9f)),
                        modifier = Modifier.testTag("hud_open_godot_button")
                    ) {
                        Text("GODOT 3D", maxLines = 1)
                    }

                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 16.dp,
                        borderColor = AlterCyan.copy(alpha = 0.42f),
                        fallbackColor = Color.Black.copy(alpha = 0.64f),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val timePhaseLabel = when {
                                    state.timeOfDayHours < 5.5f || state.timeOfDayHours >= 20.0f -> "Night"
                                    state.timeOfDayHours < 8.0f -> "Dawn"
                                    state.timeOfDayHours < 16.5f -> "Day"
                                    else -> "Golden Hr"
                                }
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.multiplayerState == MultiplayerConnectionState.CONNECTED) AlterEmerald else AlterCyan
                                        )
                                )
                                Text(
                                    text = "Alter • ${state.activeRegion.name} • $timePhaseLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AlterCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val gravityQual = when {
                                state.physicsEnv.gravity.y > 0.2f -> "Inverted Field"
                                state.physicsEnv.gravity.y > -4.5f -> "Low Gravity"
                                state.physicsEnv.gravity.y < -13.5f -> "Heavy Field"
                                else -> "Balanced"
                            }
                            val subLine = if (drivenCar != null) {
                                val pace = when {
                                    drivenCar.speed > 14f -> "Cruising Fast"
                                    drivenCar.speed > 2f -> "Rolling"
                                    else -> "Parked"
                                }
                                "${drivenCar.kind.displayName} • $pace • $gravityQual"
                            } else {
                                "${state.activeRegion.biome.displayName} • Living City • $gravityQual"
                            }
                            Text(
                                text = subLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right cluster: Mini-Radar + Camera/Theme/Time/Sound Quick Controls
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniCompassRadar(state = state, onClick = { vm.navigate(AppDestination.WORLD_MAP) })
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(
                                onClick = { vm.cycleCameraMode() },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    contentColor = AlterCyan
                                ),
                                modifier = Modifier.testTag("hud_camera_button")
                            ) {
                                Icon(Icons.Default.Cameraswitch, contentDescription = "Switch Camera Mode", modifier = Modifier.size(20.dp))
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    val themes = VisualThemeMode.entries
                                    vm.setVisualTheme(themes[(state.visualTheme.ordinal + 1) % themes.size])
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    contentColor = AlterViolet
                                ),
                                modifier = Modifier.testTag("hud_theme_button")
                            ) {
                                Icon(Icons.Default.Layers, contentDescription = "Cycle Visual Theme", modifier = Modifier.size(20.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    val nextHour = when {
                                        state.timeOfDayHours < 9.0f -> 12.0f
                                        state.timeOfDayHours < 16.0f -> 18.1f
                                        state.timeOfDayHours < 20.5f -> 22.5f
                                        else -> 6.6f
                                    }
                                    vm.setTimeOfDay(nextHour)
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    contentColor = AlterAmber
                                ),
                                modifier = Modifier.testTag("hud_time_button")
                            ) {
                                Icon(Icons.Default.WbTwilight, contentDescription = "Cycle Time of Day", modifier = Modifier.size(20.dp))
                            }
                            FilledTonalIconButton(
                                onClick = { vm.setSoundEnabled(!state.soundEnabled) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    contentColor = if (state.soundEnabled) AlterEmerald else Color(0xFF94A3B8)
                                ),
                                modifier = Modifier.testTag("hud_sound_button")
                            ) {
                                Icon(
                                    imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = if (state.soundEnabled) "Mute Sound Effects" else "Enable Sound Effects",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Secondary Status Pills Row: Traffic Signal + Multiplayer Realm
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { vm.startCityDeliveryJob() },
                    enabled = state.activeCityJob == null,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("hud_start_city_job")
                ) {
                    Text(if (state.activeCityJob == null) "Start Job" else "Job Active")
                }
                Text("Cash ${state.cashBalance}", color = AlterAmber, style = MaterialTheme.typography.labelMedium)
                if (state.wantedLevel > 0) {
                    Text("WANTED ${"★".repeat(state.wantedLevel)}", color = AlterCrimson, style = MaterialTheme.typography.labelMedium)
                }
                val panickingCitizens = state.citizens.count { it.fearLevel > 0.22f }
                if (panickingCitizens > 0) {
                    Text("CIVILIANS ALERT: $panickingCitizens", color = AlterAmber, style = MaterialTheme.typography.labelMedium)
                }
                nearestLight?.let { tl ->
                    val sigLabel = when (tl.phase) {
                        SignalPhase.NS_GREEN -> "NS GREEN"
                        SignalPhase.NS_YELLOW -> "NS AMBER"
                        SignalPhase.EW_GREEN -> "EW GREEN"
                        SignalPhase.EW_YELLOW -> "EW AMBER"
                    }
                    val sigCol = when (tl.phase) {
                        SignalPhase.NS_GREEN, SignalPhase.EW_GREEN -> AlterEmerald
                        SignalPhase.NS_YELLOW, SignalPhase.EW_YELLOW -> AlterAmber
                    }
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 10.dp,
                        borderColor = sigCol.copy(alpha = 0.55f),
                        fallbackColor = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Traffic, contentDescription = "Traffic Signal", tint = sigCol, modifier = Modifier.size(14.dp))
                            Text(sigLabel, style = MaterialTheme.typography.labelMedium, color = sigCol)
                        }
                    }
                }

                val mpColor = when (state.multiplayerState) {
                    MultiplayerConnectionState.CONNECTED -> AlterEmerald
                    MultiplayerConnectionState.CONNECTING -> AlterAmber
                    else -> Color(0xFF94A3B8)
                }
                val mpText = when (state.multiplayerState) {
                    MultiplayerConnectionState.CONNECTED -> if (state.peerPlayers.isEmpty()) "Realm Live" else "Players Synced"
                    MultiplayerConnectionState.CONNECTING -> "Syncing..."
                    else -> "Solo Realm"
                }
                state.activeCityJob?.let { job ->
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 10.dp,
                        borderColor = AlterAmber.copy(alpha = 0.55f),
                        fallbackColor = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Text(
                            "JOB: ${job.title} → ${job.destinationName}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = AlterAmber,
                            maxLines = 1
                        )
                    }
                }

                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 10.dp,
                    borderColor = mpColor.copy(alpha = 0.55f),
                    fallbackColor = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .clickable {
                            val dest = if (state.multiplayerState == MultiplayerConnectionState.CONNECTED) {
                                AppDestination.SOCIAL_HUB
                            } else {
                                AppDestination.SETTINGS
                            }
                            vm.navigate(dest)
                        }
                        .testTag("hud_multiplayer_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = "Multiplayer Realm", tint = mpColor, modifier = Modifier.size(14.dp))
                        Text(mpText, style = MaterialTheme.typography.labelMedium, color = mpColor)
                    }
                }
            }

            if (drivenCar != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val condition = ((1f - drivenCar.damage.coerceIn(0f, 1f)) * 100f).roundToInt()
                    Text(
                        "VEHICLE CONDITION  $condition%",
                        color = if (condition < 35) AlterCrimson else if (condition < 70) AlterAmber else AlterEmerald,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (drivenCar.damage > 0.01f) {
                        OutlinedButton(
                            onClick = { vm.repairDrivenVehicle() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("hud_repair_vehicle")
                        ) {
                            Text("Repair $250")
                        }
                    }
                }
            }

            // What-If Isolation Pill Banner
            if (state.activeWhatIfExperiment != null) {
                Spacer(Modifier.height(6.dp))
                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 14.dp,
                    borderColor = AlterViolet,
                    fallbackColor = AlterViolet.copy(alpha = 0.34f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "WHAT-IF LAB: ${state.activeWhatIfExperiment.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { vm.saveActiveWhatIfBranch(isPublic = false) }) { Text("Save") }
                            Button(
                                onClick = { vm.exitWhatIfDiscardAndRestoreOfficial() },
                                colors = ButtonDefaults.buttonColors(containerColor = AlterCrimson)
                            ) { Text("Exit") }
                        }
                    }
                }
            }

            // Proximity Note Discovery Popup
            state.nearbyNotes.firstOrNull()?.let { note ->
                Spacer(Modifier.height(6.dp))
                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 12.dp,
                    borderColor = AlterAmber.copy(alpha = 0.6f),
                    fallbackColor = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.navigate(AppDestination.NOTES_DISCOVERIES) }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = AlterAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${note.authorName}: ${note.title} — ${note.body}", style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1)
                    }
                }
            }
        }

        // Bottom Controls, Floating Radial Quick-Menu Dock & Touch Sandbox Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // NPC Contextual Dialogue Overlay
            state.activeNpcDialogue?.let { dlg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlterSlateCard.copy(alpha = 0.95f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .border(1.2.dp, AlterAmber.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                        .testTag("npc_dialogue_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${dlg.npcName} • ${dlg.roleLabel}", style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            Spacer(Modifier.height(2.dp))
                            Text(dlg.line, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                        IconButton(onClick = { vm.dismissNpcDialogue() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close dialogue", tint = Color.White)
                        }
                    }
                }
            }

            // Selected Physics Object Quick Inspector Bar (Zero numbers!)
            val selectedBody = state.selectedBodyId?.let { id -> state.bodies.firstOrNull { it.id == id } }
            if (selectedBody != null && state.activeNpcDialogue == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlterSlateCard.copy(alpha = 0.94f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .border(1.dp, AlterCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .testTag("hud_selected_object_bar")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedBody.label, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                            val weightClass = when {
                                selectedBody.isStatic -> "Frozen"
                                selectedBody.mass >= 5f -> "Heavy Body"
                                selectedBody.mass <= 1.2f -> "Featherlight"
                                else -> "Dynamic Body"
                            }
                            Text(
                                "${selectedBody.material.name.replace('_', ' ')} • $weightClass",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlterCyan,
                                maxLines = 1
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!selectedBody.isStatic) {
                                IconButton(
                                    onClick = { vm.impulseSelectedBodyUp() },
                                    modifier = Modifier.testTag("hud_obj_launch_btn")
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Launch Object Up", tint = AlterAmber)
                                }
                            }
                            if (selectedBody.creatorId != "system" && selectedBody.shape != BodyShape.PORTAL) {
                                IconButton(
                                    onClick = { vm.toggleSelectedBodyStatic() },
                                    modifier = Modifier.testTag("hud_obj_freeze_btn")
                                ) {
                                    Icon(
                                        imageVector = if (selectedBody.isStatic) Icons.Default.LockOpen else Icons.Default.AcUnit,
                                        contentDescription = if (selectedBody.isStatic) "Unfreeze Object" else "Freeze Object",
                                        tint = AlterCyan
                                    )
                                }
                                IconButton(
                                    onClick = { vm.deleteSelectedBody() },
                                    modifier = Modifier.testTag("hud_obj_delete_btn")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Object", tint = AlterCrimson)
                                }
                            }
                            IconButton(onClick = { vm.deselectBody() }) {
                                Icon(Icons.Default.Close, contentDescription = "Deselect Object", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Floating Radial Quick-Menu Overlay fanning directly over the 3D viewport
            AnimatedVisibility(
                visible = state.showRadialQuickMenu,
                enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 22.dp,
                    borderColor = AlterViolet.copy(alpha = 0.6f),
                    fallbackColor = AlterSlateCard.copy(alpha = 0.90f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("UNIVERSE RADIAL DOCK", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                            IconButton(onClick = { vm.toggleRadialQuickMenu(false) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close Radial Menu", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RadialPetalButton("Cards", Icons.Default.Style, AlterViolet, "hud_radial_cards_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.CARD_INVENTORY)
                            }
                            RadialPetalButton("Builder", Icons.Default.Construction, AlterEmerald, "hud_radial_builder_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.BUILDING_EDITOR)
                            }
                            RadialPetalButton("What-If", Icons.Default.Science, AlterAmber, "hud_radial_whatif_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.WHAT_IF_LAB)
                            }
                            RadialPetalButton("Map", Icons.Default.Explore, AlterCyan, "hud_radial_map_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.WORLD_MAP)
                            }
                            RadialPetalButton("Worlds", Icons.Default.Public, Color(0xFFF472B6), "hud_radial_worlds_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.WORLD_SELECT)
                            }
                            RadialPetalButton("Social", Icons.Default.Groups, AlterEmerald, "hud_radial_social_btn", Modifier.weight(1f)) {
                                vm.navigate(AppDestination.SOCIAL_HUB)
                            }
                        }
                    }
                }
            }

            // Quick Reality Card Drawer (Zero numbers!)
            AnimatedVisibility(visible = state.showCardQuickDrawer) {
                AlterGlassSurface(
                    hazeState = hazeState,
                    cornerRadius = 18.dp,
                    borderColor = AlterViolet.copy(alpha = 0.55f),
                    fallbackColor = AlterSlateCard.copy(alpha = 0.94f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.activeCards.isEmpty()) "Reality Deck • Ready" else "Reality Deck • Active",
                                style = MaterialTheme.typography.titleMedium,
                                color = AlterCyan
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { vm.navigate(AppDestination.CARD_INVENTORY) }) { Text("All Cards") }
                                IconButton(onClick = { vm.toggleCardQuickDrawer(false) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close drawer")
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                            items(hotbarCards, key = { it.id }) { card ->
                                val isActive = state.activeCards.any { it.id == card.id }
                                Surface(
                                    color = if (isActive) Color(card.category.accentHex).copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(1.dp, if (isActive) Color(card.category.accentHex) else Color(0xFF334155), RoundedCornerShape(10.dp))
                                        .clickable { if (isActive) vm.deactivateRealityCard(card.id) else vm.activateRealityCard(card) }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(card.name, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        Text(card.previewSummary, style = MaterialTheme.typography.labelMedium, color = Color(card.category.accentHex))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Drive Car / Talk to NPC Prompts
            val showDriveBtn = drivenCar != null || (nearestCar != null && nearestCar.second <= 12f)
            val showTalkBtn = drivenCar == null && (nearestCitizen != null && nearestCitizen.second <= 12f)
            if (showDriveBtn || showTalkBtn) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    if (showDriveBtn) {
                        Button(
                            onClick = { vm.toggleDriveNearbyVehicle() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (drivenCar != null) AlterCrimson else AlterEmerald,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("hud_drive_button")
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (drivenCar != null) "Exit ${drivenCar.kind.displayName}" else "Drive ${nearestCar!!.first.kind.displayName}")
                        }
                    }
                    if (nearestCitizen != null && drivenCar == null && nearestCitizen.second <= 12f) {
                        Button(
                            onClick = { vm.talkToNearbyNpc(nearestCitizen.first.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = AlterAmber, contentColor = AlterObsidian),
                            modifier = Modifier.testTag("hud_talk_npc_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Talk: ${nearestCitizen.first.name}")
                        }
                    }
                }
            }

            // Always-accessible Quick-Law Reality Hotbar (collapses when Radial Dock / Card Drawer is expanded)
            if (!state.showRadialQuickMenu && !state.showCardQuickDrawer) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    items(hotbarCards, key = { it.id }) { card ->
                        val isActive = state.activeCards.any { it.id == card.id }
                        Surface(
                            color = if (isActive) Color(card.category.accentHex).copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.56f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .border(1.dp, if (isActive) Color(card.category.accentHex) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                                .clickable { if (isActive) vm.deactivateRealityCard(card.id) else vm.activateRealityCard(card) }
                        ) {
                            Text(
                                text = if (isActive) "${card.name} ●" else card.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isActive) Color.White else Color(0xFFCBD5E1),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Compact Status Whisper
            Text(
                text = state.hudBannerMessage,
                style = MaterialTheme.typography.labelMedium,
                color = AlterCyan,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.54f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                VirtualJoystick(onStickMove = { x, z -> vm.setMovementStick(x, z) })

                Spacer(Modifier.width(8.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Utility shortcuts row
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = { vm.navigate(AppDestination.WORLD_MAP) },
                            modifier = Modifier.size(44.dp).testTag("hud_map_button")
                        ) { Icon(Icons.Default.Explore, contentDescription = "World Map", modifier = Modifier.size(20.dp)) }
                        FilledTonalIconButton(
                            onClick = { vm.navigate(AppDestination.NOTES_DISCOVERIES) },
                            modifier = Modifier.size(44.dp).testTag("hud_notes_button")
                        ) { Icon(Icons.Default.NoteAlt, contentDescription = "Notes & Discoveries", modifier = Modifier.size(20.dp)) }
                        FilledTonalIconButton(
                            onClick = { vm.navigate(AppDestination.WHAT_IF_LAB) },
                            modifier = Modifier.size(44.dp).testTag("hud_whatif_button")
                        ) { Icon(Icons.Default.Science, contentDescription = "What-If Lab", modifier = Modifier.size(20.dp)) }
                        FilledTonalIconButton(
                            onClick = { vm.navigate(AppDestination.BUILDING_EDITOR) },
                            modifier = Modifier.size(44.dp).testTag("hud_editor_button")
                        ) { Icon(Icons.Default.Construction, contentDescription = "Building Editor", modifier = Modifier.size(20.dp)) }
                    }

                    // Tool & Radial Quick-Menu Dock Row
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = { vm.toggleRadialQuickMenu() },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (state.showRadialQuickMenu) AlterViolet else Color.Black.copy(alpha = 0.65f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(44.dp).testTag("hud_radial_menu_toggle")
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = "Radial Universe Menu", modifier = Modifier.size(20.dp))
                        }
                        FilledTonalIconButton(
                            onClick = { vm.toggleGrabTool() },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (state.isGrabToolActive) AlterCyan else Color.Black.copy(alpha = 0.62f),
                                contentColor = if (state.isGrabToolActive) AlterObsidian else Color.White
                            ),
                            modifier = Modifier.size(44.dp).testTag("hud_grab_tool_button")
                        ) {
                            Icon(Icons.Default.PanTool, contentDescription = "Gravity Beam Grab", modifier = Modifier.size(20.dp))
                        }
                        FilledTonalIconButton(
                            onClick = { vm.triggerRadialPulseBlast() },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = AlterAmber.copy(alpha = 0.25f),
                                contentColor = AlterAmber
                            ),
                            modifier = Modifier.size(44.dp).testTag("hud_pulse_button")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = "Kinetic Pulse Blast", modifier = Modifier.size(20.dp))
                        }
                    }

                    // Primary Sandbox Action Row (Zero numbers!)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Button(
                            onClick = { vm.placeStructureInWorld(isStatic = false) },
                            colors = ButtonDefaults.buttonColors(containerColor = AlterSlateCard.copy(alpha = 0.92f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hud_quick_build_button")
                        ) {
                            Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Spawn")
                        }
                        Button(
                            onClick = { vm.toggleCardQuickDrawer() },
                            colors = ButtonDefaults.buttonColors(containerColor = AlterViolet),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hud_cards_drawer_button")
                        ) {
                            Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cards")
                        }
                        Button(
                            onClick = { vm.triggerJump() },
                            colors = ButtonDefaults.buttonColors(containerColor = AlterCyan, contentColor = AlterObsidian),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hud_jump_button")
                        ) {
                            Icon(Icons.Default.VerticalAlignTop, contentDescription = "Jump", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Jump")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadialPetalButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f))
                .border(1.2.dp, accent.copy(alpha = 0.7f), CircleShape)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniCompassRadar(
    state: AlterUiState,
    onClick: () -> Unit
) {
    Canvas(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.2.dp, AlterCyan.copy(alpha = 0.5f), CircleShape)
            .clickable { onClick() }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawCircle(AlterCyan.copy(alpha = 0.16f), radius = size.width * 0.35f, center = Offset(cx, cy), style = Stroke(1f))
        val yawRad = Math.toRadians(state.player.yawDegrees.toDouble())
        val cosY = cos(yawRad).toFloat()
        val sinY = sin(yawRad).toFloat()
        val compassRadius = size.width * 0.41f
        val northX = cx - sinY * compassRadius
        val northY = cy - cosY * compassRadius
        drawCircle(AlterCyan, radius = 3.2f, center = Offset(northX, northY))

        fun plotDot(wx: Float, wz: Float, color: Color, radius: Float) {
            val dx = wx - state.player.position.x
            val dz = wz - state.player.position.z
            val rx = dx * cosY - dz * sinY
            val rz = dx * sinY + dz * cosY
            val px = (cx + rx * 0.72f).coerceIn(5f, size.width - 5f)
            val py = (cy - rz * 0.72f).coerceIn(5f, size.height - 5f)
            drawCircle(color, radius = radius, center = Offset(px, py))
        }

        for (b in state.bodies.take(24)) plotDot(b.position.x, b.position.z, Color(b.glowColorHex).copy(alpha = 0.6f), 2.0f)
        for (v in state.vehicles) plotDot(v.position.x, v.position.z, Color(0xFFFFB800), 2.4f)
        for (c in state.citizens) plotDot(c.position.x, c.position.z, Color(0xFF38BDF8), 1.9f)
        for (p in state.peerPlayers) plotDot(p.position.x, p.position.z, Color(0xFF10B981), 3.0f)
        drawCircle(Color.White, radius = 3.2f, center = Offset(cx, cy))
    }
}

@Composable
private fun VirtualJoystick(
    onStickMove: (Float, Float) -> Unit
) {
    val maxRadiusPx = 92f
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(AlterCyan.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.58f))
                )
            )
            .border(1.5.dp, AlterCyan.copy(alpha = 0.55f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f; knobY = 0f; onStickMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f; knobY = 0f; onStickMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val nx = knobX + dragAmount.x
                    val ny = knobY + dragAmount.y
                    val dist = sqrt(nx * nx + ny * ny)
                    if (dist > maxRadiusPx) {
                        knobX = (nx / dist) * maxRadiusPx
                        knobY = (ny / dist) * maxRadiusPx
                    } else {
                        knobX = nx
                        knobY = ny
                    }
                    onStickMove(knobX / maxRadiusPx, -knobY / maxRadiusPx)
                }
            }
            .testTag("virtual_joystick")
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(42.dp)
                .clip(CircleShape)
                .background(AlterCyan.copy(alpha = 0.88f))
                .border(2.dp, Color.White, CircleShape)
        )
    }
}
