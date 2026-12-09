package com.example.alter.ui.screens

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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
fun NotesAndDiscoveriesScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.PLAY_WORLD) }
    val hazeState = remember { HazeState() }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var targetType by remember { mutableStateOf("region") }
    var isChallenge by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    val filteredNotes = remember(state.notes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.notes
        else state.notes.filter {
            it.title.lowercase().contains(q) ||
                it.body.lowercase().contains(q) ||
                it.authorName.lowercase().contains(q)
        }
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
                    title = { Text("Notes & Discoveries") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.PLAY_WORLD) }) {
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
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Leave a Message for Future Visitors", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Text(
                                "Anchored in ${state.activeRegion.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterTextSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("region", "building", "portal", "card").forEach { t ->
                                    FilterChip(selected = targetType == t, onClick = { targetType = t }, label = { Text(t.replaceFirstChar { it.uppercase() }) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = noteTitle,
                                onValueChange = { noteTitle = it },
                                label = { Text("Note Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = noteBody,
                                onValueChange = { noteBody = it },
                                label = { Text("Discovery, Construction Tip, or Challenge") },
                                modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Mark as Community Challenge", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Switch(checked = isChallenge, onCheckedChange = { isChallenge = it })
                            }
                            if (statusMsg.isNotBlank()) {
                                Text(statusMsg, style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    statusMsg = vm.leaveWorldNote(noteTitle, noteBody, targetType, isChallenge)
                                    if (statusMsg.startsWith("Published")) {
                                        noteTitle = ""
                                        noteBody = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("publish_note_button")
                            ) { Text("Drop Note in World") }
                        }
                    }
                }

                item {
                    val allDone = state.discoveries.isNotEmpty() && state.discoveries.all { it.discovered }
                    Text(
                        text = if (allDone) "DISCOVERY BEACONS • ALL UNLOCKED" else "DISCOVERY BEACONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AlterEmerald
                    )
                }
                items(state.discoveries, key = { it.key }) { disc ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(disc.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(disc.regionName, style = MaterialTheme.typography.labelMedium, color = AlterTextSecondary)
                            }
                            Text(
                                if (disc.discovered) "DISCOVERED" else "UNDISCOVERED",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (disc.discovered) AlterEmerald else AlterAmber
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search World Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(filteredNotes, key = { it.id }) { note ->
                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 16.dp,
                        borderColor = if (note.isChallenge) AlterCrimson.copy(alpha = 0.55f) else AlterCyan.copy(alpha = 0.28f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(note.title, style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                                Row {
                                    IconButton(onClick = { vm.toggleNoteBookmark(note.id) }) {
                                        Icon(
                                            if (note.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            contentDescription = "Bookmark",
                                            tint = AlterAmber
                                        )
                                    }
                                    IconButton(onClick = { vm.submitModerationReport("note", note.id, "Inappropriate or spam", note.title) }) {
                                        Icon(Icons.Default.Flag, contentDescription = "Report Note", tint = AlterCrimson)
                                    }
                                }
                            }
                            Text("By ${note.authorName} • ${note.targetType}", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                            Spacer(Modifier.height(4.dp))
                            Text(note.body, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialAndProposalsScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.MAIN_MENU) }
    val hazeState = remember { HazeState() }
    var chatInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(AlterObsidian)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AlterAuroraBackdrop()
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Community & Proposals") },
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
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Active Party & Realm Presence", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                            Text(
                                "Party Code: ${state.partyCode} • Realm Status: ${state.multiplayerState.name.replace('_', ' ')}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterEmerald
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(state.multiplayerLog, style = MaterialTheme.typography.bodyMedium, color = AlterTextSecondary)
                        }
                    }
                }

                item {
                    Text("COMMUNITY PROPOSALS", style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                }
                items(state.proposals, key = { it.id }) { prop ->
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(prop.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("${prop.proposalType} • by ${prop.authorName} • ${prop.regionName}", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                            Spacer(Modifier.height(4.dp))
                            Text(prop.description, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { vm.voteOnProposal(prop.id, true) }) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = "Support Proposal")
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (prop.votesUp > prop.votesDown) "Favored" else "Support")
                                }
                                OutlinedButton(onClick = { vm.voteOnProposal(prop.id, false) }) {
                                    Icon(Icons.Default.ThumbDown, contentDescription = "Oppose Proposal")
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pass")
                                }
                                Text(prop.status.uppercase(), style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                            }
                        }
                    }
                }

                item { Text("LIVE SESSION PLAYERS", style = MaterialTheme.typography.labelMedium, color = AlterViolet) }
                if (state.peerPlayers.isEmpty()) {
                    item {
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("No other players connected right now.", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "Signed-in explorers who join this world appear here in real time. Share party code ${state.partyCode} or configure custom servers in Settings.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlterTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(state.peerPlayers, key = { it.id }) { peer ->
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(peer.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text("Exploring ${state.activeWorld.name}", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                                }
                                Text("LIVE", style = MaterialTheme.typography.labelMedium, color = AlterEmerald)
                            }
                        }
                    }
                }

                item { Text("ARCHITECTS ONLINE DIRECTORY", style = MaterialTheme.typography.labelMedium, color = AlterEmerald) }
                if (state.socialProfiles.isEmpty()) {
                    item {
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("No public architects discovered yet.", style = MaterialTheme.typography.bodyMedium, color = AlterTextSecondary)
                            }
                        }
                    }
                } else {
                    items(state.socialProfiles, key = { it.id }) { profile ->
                        AlterGlassSurface(hazeState = hazeState, cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.username, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text("${profile.roleLabel} • ${profile.bio}", style = MaterialTheme.typography.bodySmall, color = AlterTextSecondary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { vm.toggleFriend(profile.id) }) {
                                        Text(if (profile.isFriend) "Friend" else "Add")
                                    }
                                    OutlinedButton(onClick = { vm.toggleFollow(profile.id) }) {
                                        Text(if (profile.isFollowing) "Following" else "Follow")
                                    }
                                }
                            }
                        }
                    }
                }

                item { Text("SESSION CHAT", style = MaterialTheme.typography.labelMedium, color = AlterCyan) }
                item {
                    AlterGlassSurface(hazeState = hazeState, cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (state.chatMessages.isEmpty()) {
                                Text(
                                    "No session messages yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlterTextSecondary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            } else {
                                state.chatMessages.takeLast(8).forEach { msg ->
                                    Text(
                                        "${msg.sender}: ${msg.message}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = chatInput,
                                    onValueChange = { chatInput = it },
                                    label = { Text("Send session message") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    vm.sendChatMessage(chatInput)
                                    chatInput = ""
                                }) { Text("Send") }
                            }
                        }
                    }
                }
            }
        }
    }
}
