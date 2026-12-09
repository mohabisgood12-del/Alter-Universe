package com.example.alter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawLine
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.alter.engine.world.CityTrafficSystem
import com.example.alter.engine.world.SeedWorldData
import com.example.alter.ui.theme.AlterAmber
import com.example.alter.ui.theme.AlterAuroraBackdrop
import com.example.alter.ui.theme.AlterBorderSubtle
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
fun WorldSelectionScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    var newPlanetName by remember { mutableStateOf("") }
    var newGravity by remember { mutableFloatStateOf(-6.5f) }
    var statusMsg by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Worlds, Continents & Planets") },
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
                items(state.worlds, key = { it.id }) { world ->
                    val isCurrent = world.id == state.activeWorld.id
                    val gravityLabel = when {
                        world.baseGravityY > -4f -> "Orbital Drift"
                        world.baseGravityY > -8f -> "Lunar Low-G"
                        world.baseGravityY < -12f -> "Heavy World"
                        else -> "Earth-Like"
                    }
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 18.dp,
                        borderColor = if (isCurrent) AlterCyan else AlterBorderSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (world.visibility == "private") Icons.Default.Lock else Icons.Default.Public,
                                        contentDescription = null,
                                        tint = if (world.isPrime) AlterCyan else AlterViolet
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(world.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                }
                                Text(gravityLabel, style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(world.description, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Steward: ${world.ownerName} • ${world.visibility.replaceFirstChar { it.uppercase() }} Realm",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterTextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (!isCurrent) {
                                        vm.switchWorld(world)
                                    }
                                    vm.navigate(AppDestination.PLAY_WORLD)
                                },
                                modifier = Modifier.testTag("enter_world_${world.id}")
                            ) {
                                Text(if (isCurrent) "Resume World" else "Travel via Portal")
                            }
                        }
                    }
                }

                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterViolet.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Create Personal Planet", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            val privateUsed = state.worlds.count { !it.isPrime && !it.isStarterTemplate && it.visibility == "private" }
                            val hasFreeSlot = privateUsed < state.activePlan.maxPrivateWorlds
                            Text(
                                text = if (hasFreeSlot) {
                                    "Planet slot ready on ${state.activePlan.displayName} tier"
                                } else {
                                    "Private planet capacity reached for ${state.activePlan.displayName}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasFreeSlot) AlterEmerald else AlterAmber
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newPlanetName,
                                onValueChange = { newPlanetName = it },
                                label = { Text("Planet Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            val sliderGravityLabel = when {
                                newGravity > -4.0f -> "Orbital Drift"
                                newGravity > -8.2f -> "Lunar Low-G"
                                newGravity < -12.5f -> "Heavy World"
                                else -> "Earth-Like"
                            }
                            Text("Surface Gravity: $sliderGravityLabel", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Slider(value = newGravity, onValueChange = { newGravity = it }, valueRange = -18f..-1.5f)
                            if (statusMsg.isNotBlank()) {
                                Text(statusMsg, style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { statusMsg = vm.createPrivatePlanet(newPlanetName, newGravity) },
                                modifier = Modifier.fillMaxWidth().testTag("create_planet_button")
                            ) {
                                Text("Create & Enter Planet")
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
fun WorldMapScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.PLAY_WORLD) }
    val hazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Universe Map & Continents") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.PLAY_WORLD) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to World")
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
                        borderColor = AlterCyan.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Tactical Radar — ${state.activeWorld.name}", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Spacer(Modifier.height(8.dp))
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .background(AlterObsidian, RoundedCornerShape(14.dp))
                            ) {
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val scale = 0.45f

                                // Downtown road network, drawn at the same world coordinates as the live city.
                                for (avenue in CityTrafficSystem.avenueCoords) {
                                    val x = cx + avenue * scale
                                    val y = cy + avenue * scale
                                    drawLine(Color.White.copy(alpha = 0.16f), Offset(x, cy - 148f * scale), Offset(x, cy + 148f * scale), strokeWidth = 2f)
                                    drawLine(Color.White.copy(alpha = 0.16f), Offset(cx - 148f * scale, y), Offset(cx + 148f * scale, y), strokeWidth = 2f)
                                }
                                drawCircle(AlterAmber, radius = 5f, center = Offset(cx + 126f * scale, cy - 54f * scale))
                                drawCircle(AlterViolet, radius = 5f, center = Offset(cx - 126f * scale, cy + 54f * scale))

                                for (c in SeedWorldData.continents) {
                                    val x = cx + c.centerX * scale
                                    val y = cy + c.centerZ * scale
                                    drawCircle(Color(c.biome.accentHex).copy(alpha = 0.16f), radius = c.radius * scale * 0.55f, center = Offset(x, y))
                                    drawCircle(Color(c.biome.accentHex), radius = c.radius * scale * 0.55f, center = Offset(x, y), style = Stroke(2f))
                                }
                                for (r in state.regions) {
                                    val rx = cx + r.centerX * scale
                                    val ry = cy + r.centerZ * scale
                                    drawCircle(if (r.isProtected) AlterAmber else AlterEmerald, radius = 8f, center = Offset(rx, ry))
                                }
                                val px = cx + state.player.position.x * scale
                                val py = cy + state.player.position.z * scale
                                drawCircle(Color.White, radius = 6f, center = Offset(px, py))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Active Region: ${state.activeRegion.name} • Amber: Protected Sanctuary • Green: Open Frontier",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterTextSecondary
                            )
                        }
                    }
                }

                item { Text("CONNECTED CONTINENTS", style = MaterialTheme.typography.labelMedium, color = AlterCyan) }
                items(SeedWorldData.continents, key = { it.id }) { cont ->
                    val compassSector = buildString {
                        if (cont.centerZ > 15f) append("North") else if (cont.centerZ < -15f) append("South")
                        if (cont.centerX > 15f) append(if (isNotEmpty()) "-East" else "East")
                        else if (cont.centerX < -15f) append(if (isNotEmpty()) "-West" else "West")
                        if (isEmpty()) append("Central Nexus")
                    }
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(cont.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("Biome: ${cont.biome.displayName}", style = MaterialTheme.typography.bodyMedium, color = Color(cont.biome.accentHex))
                            }
                            Text(compassSector, style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                        }
                    }
                }

                item { Text("REGIONS & PROTECTION RULES", style = MaterialTheme.typography.labelMedium, color = AlterAmber) }
                items(state.regions, key = { it.id }) { region ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(region.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    if (region.isProtected) "PROTECTED" else "PUBLIC BUILD",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (region.isProtected) AlterAmber else AlterEmerald
                                )
                            }
                            Text(region.description, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                        }
                    }
                }
            }
        }
    }
}
