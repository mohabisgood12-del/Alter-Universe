package com.example.alter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.ui.theme.AlterAmber
import com.example.alter.ui.theme.AlterAuroraBackdrop
import com.example.alter.ui.theme.AlterCrimson
import com.example.alter.ui.theme.AlterCyan
import com.example.alter.ui.theme.AlterEmerald
import com.example.alter.ui.theme.AlterGlassSurface
import com.example.alter.ui.theme.AlterObsidian
import com.example.alter.ui.theme.AlterSimulationDynamicsChart
import com.example.alter.ui.theme.AlterTextSecondary
import com.example.alter.ui.theme.AlterViolet
import com.example.alter.viewmodel.AlterUiState
import com.example.alter.viewmodel.AlterViewModel
import com.example.alter.viewmodel.AppDestination
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildingEditorScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.PLAY_WORLD) }
    val hazeState = remember { HazeState() }
    var snapshotLabel by remember { mutableStateOf("") }
    var expandTitle by remember { mutableStateOf("") }
    var expandDesc by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("World Expansion & Builder") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.PLAY_WORLD) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.undoBuild() }, modifier = Modifier.testTag("builder_undo_button")) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                        }
                        IconButton(onClick = { vm.redoBuild() }, modifier = Modifier.testTag("builder_redo_button")) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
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
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Structure & Terrain Sculpting", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Text(
                                "Active Region: ${state.activeRegion.name} (${if (state.activeRegion.isProtected) "PROTECTED" else "OPEN"})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.activeRegion.isProtected) AlterAmber else AlterEmerald
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Shape Brush", style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BodyShape.entries, key = { it.name }) { sh ->
                                    FilterChip(
                                        selected = state.selectedBuildShape == sh,
                                        onClick = { vm.selectBuildBrush(shape = sh) },
                                        label = { Text(sh.name.replace("_", " ")) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Material & Physics Properties", style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(MaterialKind.entries, key = { it.name }) { mat ->
                                    FilterChip(
                                        selected = state.selectedBuildMaterial == mat,
                                        onClick = { vm.selectBuildBrush(material = mat) },
                                        label = { Text(mat.name.replace("_", " ")) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Precision Grid Snapping", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Switch(checked = state.editorGridSnap, onCheckedChange = { vm.selectBuildBrush(toggleGrid = it) })
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { vm.placeStructureInWorld(isStatic = true) },
                                    modifier = Modifier.weight(1f).testTag("place_static_structure_button")
                                ) { Text("Build Static") }
                                OutlinedButton(
                                    onClick = { vm.placeStructureInWorld(isStatic = false) },
                                    modifier = Modifier.weight(1f).testTag("place_dynamic_object_button")
                                ) { Text("Spawn Dynamic") }
                                IconButton(onClick = { vm.copyLastBuiltObject() }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Last Object")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { vm.sculptTerrainAtPlayer(1.5f) }, modifier = Modifier.weight(1f)) {
                                    Text("Raise Terrain")
                                }
                                OutlinedButton(onClick = { vm.sculptTerrainAtPlayer(-1.5f) }, modifier = Modifier.weight(1f)) {
                                    Text("Lower Terrain")
                                }
                            }
                        }
                    }
                }

                // World Snapshots & Recovery Rollback
                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterAmber.copy(alpha = 0.4f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Snapshots & Rollback Recovery", style = MaterialTheme.typography.titleMedium, color = AlterAmber)
                            OutlinedTextField(
                                value = snapshotLabel,
                                onValueChange = { snapshotLabel = it },
                                label = { Text("Checkpoint Label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    vm.saveWorldSnapshot(snapshotLabel)
                                    snapshotLabel = ""
                                },
                                modifier = Modifier.testTag("save_snapshot_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save World Snapshot")
                            }
                            Spacer(Modifier.height(8.dp))
                            state.snapshots.forEach { snap ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(
                                            if (snap.activeCardIds.isEmpty()) "Baseline World Checkpoint" else "Checkpoint with Active Laws",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AlterTextSecondary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { vm.rollbackToSnapshot(snap) },
                                        modifier = Modifier.testTag("rollback_${snap.id}")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Recover")
                                    }
                                }
                            }
                        }
                    }
                }

                // Region Expansion Proposal
                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterEmerald.copy(alpha = 0.4f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Publish Region Expansion Proposal", style = MaterialTheme.typography.titleMedium, color = AlterEmerald)
                            OutlinedTextField(
                                value = expandTitle,
                                onValueChange = { expandTitle = it },
                                label = { Text("New Region Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = expandDesc,
                                onValueChange = { expandDesc = it },
                                label = { Text("Biomes, Structures & Rules") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                vm.submitProposal(expandTitle, "region_expansion", expandDesc)
                                expandTitle = ""
                                expandDesc = ""
                            }) { Text("Submit Region for Review") }
                        }
                    }
                }

                item { Text("RECENT WORLD CHANGE EVENTS", style = MaterialTheme.typography.labelMedium, color = AlterCyan) }
                items(state.worldEvents.take(12), key = { it.id }) { ev ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 14.dp) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${ev.eventType} • ${ev.actorName}", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                            Text(ev.summary, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatIfLabScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    var branchTitle by remember { mutableStateOf("") }
    var hypothesis by remember { mutableStateOf("") }
    var labStatus by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("What-If Experimentation Lab") },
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
                    Image(
                        painter = painterResource(id = R.drawable.img_whatif_lab_banner_1796790532109),
                        contentDescription = "What-If Simulation Chamber",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.2.dp, AlterViolet.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    )
                }

                // Vico visual force telemetry comparison (zero numbers!)
                item {
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 20.dp,
                        borderColor = AlterCyan.copy(alpha = 0.45f)
                    ) {
                        AlterSimulationDynamicsChart(
                            title = "Simulation Chamber Field Balance",
                            subtitle = "Baseline Universe vs. Active Reality Field",
                            gravityMagnitude = state.physicsEnv.gravity.y,
                            timeScale = state.physicsEnv.timeScale,
                            bounceFactor = state.physicsEnv.globalBounceMultiplier,
                            entropyIntensity = state.physicsEnv.corruptionIntensity
                        )
                    }
                }

                if (state.activeWhatIfExperiment != null) {
                    val exp = state.activeWhatIfExperiment
                    item {
                        AlterGlassSurface(
                            hazeState = hazeState,
                            cornerRadius = 20.dp,
                            borderColor = AlterViolet,
                            fallbackColor = AlterViolet.copy(alpha = 0.24f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("ACTIVE BRANCH: ${exp.title}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                val shiftSummary = if (kotlin.math.abs(state.physicsEnv.gravity.y - exp.baselineGravityY) > 0.2f) {
                                    "Altered Gravity & Simulation Chamber Diverging"
                                } else {
                                    "Isolated Sandbox Branch Synced"
                                }
                                Text(shiftSummary, style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { vm.saveActiveWhatIfBranch(isPublic = false) }) { Text("Save Private") }
                                    OutlinedButton(onClick = { vm.saveActiveWhatIfBranch(isPublic = true) }) { Text("Share Public") }
                                    Button(
                                        onClick = {
                                            vm.submitProposal("What-If Merge: ${exp.title}", "what_if_merge", exp.hypothesis)
                                            labStatus = "Submitted branch as proposed universe change!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AlterEmerald, contentColor = AlterObsidian)
                                    ) { Text("Propose") }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { vm.exitWhatIfDiscardAndRestoreOfficial() },
                                    modifier = Modifier.fillMaxWidth().testTag("discard_whatif_button")
                                ) {
                                    Text("Discard & Restore Official World", color = AlterCrimson)
                                }
                            }
                        }
                    }
                }

                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Clone Region into Isolated Simulation", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Text(
                                "Experiments never mutate the official shared universe. Active tier: ${state.activePlan.displayName}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = branchTitle,
                                onValueChange = { branchTitle = it },
                                label = { Text("Experiment Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("whatif_title_input")
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = hypothesis,
                                onValueChange = { hypothesis = it },
                                label = { Text("Hypothesis (e.g., Reverse Gravity + Magnetic Storm)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (labStatus.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(labStatus, style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { labStatus = vm.launchWhatIfClone(branchTitle, hypothesis) },
                                colors = ButtonDefaults.buttonColors(containerColor = AlterViolet),
                                modifier = Modifier.fillMaxWidth().testTag("launch_whatif_button")
                            ) {
                                Text("Clone & Enter Isolated Lab")
                            }
                        }
                    }
                }

                item { Text("SAVED EXPERIMENT BRANCHES", style = MaterialTheme.typography.labelMedium, color = AlterViolet) }
                items(state.experiments, key = { it.id }) { exp ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "${exp.visibility.uppercase()} • Isolated Chamber Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AlterCyan
                                )
                            }
                            Button(onClick = { vm.loadExistingWhatIf(exp) }) { Text("Open") }
                        }
                    }
                }
            }
        }
    }
}
