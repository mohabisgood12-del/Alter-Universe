package com.example.alter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alter.engine.cards.CardCategory
import com.example.alter.engine.cards.CardCombinationEngine
import com.example.alter.engine.cards.CardRarity
import com.example.alter.engine.cards.RealityCard
import com.example.alter.engine.cards.RealityCardCatalog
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
fun CardsInventoryScreen(state: AlterUiState, vm: AlterViewModel) {
    BackHandler { vm.navigate(AppDestination.PLAY_WORLD) }

    val hazeState = remember { HazeState() }
    var showCombinerPanel by remember { mutableStateOf(false) }
    val selectedForCombo = remember { mutableStateListOf<RealityCard>() }
    var comboName by remember { mutableStateOf("") }
    var comboStatus by remember { mutableStateOf("") }
    var proposalName by remember { mutableStateOf("") }
    var proposalDesc by remember { mutableStateOf("") }
    var proposalStatus by remember { mutableStateOf("") }

    val filteredCards = remember(
        state.cardSearchQuery,
        state.selectedCardFilterCategory,
        state.selectedCardFilterRarity
    ) {
        RealityCardCatalog.search(
            query = state.cardSearchQuery,
            category = state.selectedCardFilterCategory,
            rarity = state.selectedCardFilterRarity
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
                    title = { Text("Reality Cards") },
                    navigationIcon = {
                        IconButton(onClick = { vm.navigate(AppDestination.PLAY_WORLD) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to World")
                        }
                    },
                    actions = {
                        OutlinedButton(
                            onClick = { showCombinerPanel = !showCombinerPanel },
                            modifier = Modifier.padding(end = 8.dp).testTag("toggle_combiner_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedForCombo.isEmpty()) "Combine" else "Fuse Ready")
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
                        borderColor = AlterCyan.copy(alpha = 0.42f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_card_reality_nexus_1796790531786),
                                contentDescription = "Reality Card Artifact",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(88.dp).height(66.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reality Cards Codex", style = MaterialTheme.typography.titleMedium, color = AlterCyan)
                                Text(
                                    if (state.activeCards.isEmpty()) {
                                        "Zero pay-to-win • Combine physics laws freely"
                                    } else {
                                        "Active laws engaged • Combine laws anytime"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }

                if (showCombinerPanel) {
                    item {
                        AlterGlassSurface(
                            hazeState = hazeState,
                            cornerRadius = 18.dp,
                            borderColor = AlterViolet
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Card Combination Engine", style = MaterialTheme.typography.titleMedium, color = AlterViolet)
                                Text(
                                    "Pick compatible cards below using '+ Combo' to inspect resonance and save new synergies.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFCBD5E1)
                                )
                                Spacer(Modifier.height(8.dp))
                                if (selectedForCombo.isNotEmpty()) {
                                    Text(
                                        selectedForCombo.joinToString(" + ") { it.name },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AlterCyan
                                    )
                                    val preview = CardCombinationEngine.combineCards(selectedForCombo, comboName)
                                    if (preview != null) {
                                        Text("Preview: ${preview.summary}", style = MaterialTheme.typography.bodyMedium, color = AlterEmerald)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = comboName,
                                    onValueChange = { comboName = it },
                                    label = { Text("Combination Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { comboStatus = vm.combineAndSaveCards(selectedForCombo.toList(), comboName) },
                                        modifier = Modifier.testTag("save_combination_button")
                                    ) { Text("Save Synergy") }
                                    OutlinedButton(onClick = { selectedForCombo.clear() }) { Text("Clear") }
                                }
                                if (comboStatus.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(comboStatus, style = MaterialTheme.typography.labelMedium, color = AlterAmber)
                                }
                                if (state.savedCombinations.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("Saved Combinations", style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                                    state.savedCombinations.forEach { combo ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(combo.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                                Text(combo.summary, style = MaterialTheme.typography.bodyMedium, color = AlterTextSecondary)
                                            }
                                            Button(onClick = {
                                                vm.activateSavedCombination(combo)
                                                vm.navigate(AppDestination.PLAY_WORLD)
                                            }) { Text("Run") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        AlterGlassSurface(
                            hazeState = hazeState,
                            cornerRadius = 18.dp,
                            borderColor = AlterAmber.copy(alpha = 0.45f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Submit Community Card Proposal", style = MaterialTheme.typography.titleMedium, color = AlterAmber)
                                OutlinedTextField(
                                    value = proposalName,
                                    onValueChange = { proposalName = it },
                                    label = { Text("Proposed Card Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = proposalDesc,
                                    onValueChange = { proposalDesc = it },
                                    label = { Text("Mechanical Physics Behavior") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (proposalStatus.isNotBlank()) {
                                    Text(proposalStatus, style = MaterialTheme.typography.labelMedium, color = AlterCyan)
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    val check = CardCombinationEngine.validateCustomCardProposal(proposalName, proposalDesc, 0.5f, 1.2f)
                                    proposalStatus = if (check.isSuccess) {
                                        vm.submitProposal("Card Proposal: $proposalName", "card_submission", proposalDesc)
                                        "Submitted for community validation & moderation review!"
                                    } else {
                                        check.exceptionOrNull()?.message ?: "Invalid proposal"
                                    }
                                }) { Text("Submit Card Proposal") }
                            }
                        }
                    }
                }

                // Search & Filters (zero numeric counts)
                item {
                    OutlinedTextField(
                        value = state.cardSearchQuery,
                        onValueChange = { vm.updateCardFilters(query = it) },
                        label = { Text("Search cards (e.g. Low Gravity, Time Freeze, Portal...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("card_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedCardFilterCategory == null,
                                onClick = { vm.updateCardFilters(clearCategory = true) },
                                label = { Text("All Domains") }
                            )
                        }
                        items(CardCategory.entries, key = { it.name }) { cat ->
                            FilterChip(
                                selected = state.selectedCardFilterCategory == cat,
                                onClick = { vm.updateCardFilters(category = cat) },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedCardFilterRarity == null,
                                onClick = { vm.updateCardFilters(clearRarity = true) },
                                label = { Text("All Tiers") }
                            )
                        }
                        items(CardRarity.entries, key = { it.name }) { rar ->
                            FilterChip(
                                selected = state.selectedCardFilterRarity == rar,
                                onClick = { vm.updateCardFilters(rarity = rar) },
                                label = { Text(rar.displayName) }
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (filteredCards.isEmpty()) "No matching Reality Cards" else "Reality Cards Archive",
                            style = MaterialTheme.typography.labelMedium,
                            color = AlterTextSecondary
                        )
                        if (state.activeCards.isNotEmpty()) {
                            OutlinedButton(onClick = { vm.clearAllActiveCards() }) { Text("Reset Physics") }
                        }
                    }
                }

                items(filteredCards, key = { it.id }) { card ->
                    val isActive = state.activeCards.any { it.id == card.id }
                    val isFav = card.id in state.favoriteCardIds
                    val inCombo = selectedForCombo.any { it.id == card.id }

                    AlterGlassSurface(
                        hazeState = hazeState,
                        cornerRadius = 18.dp,
                        borderColor = if (isActive) AlterCyan else Color(card.rarity.badgeHex).copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    RealityCardSigil(card = card)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(card.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(
                                            "${card.category.displayName} • ${card.rarity.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(card.rarity.badgeHex)
                                        )
                                    }
                                }
                                IconButton(onClick = { vm.toggleFavoriteCard(card.id) }) {
                                    Icon(
                                        if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite Card",
                                        tint = if (isFav) AlterCrimson else AlterTextSecondary
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(card.description, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${card.previewSummary} • ${card.scope.displayName} • ${card.stacking.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlterCyan
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (isActive) vm.deactivateRealityCard(card.id)
                                        else vm.activateRealityCard(card)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isActive) AlterCrimson else AlterCyan,
                                        contentColor = if (isActive) Color.White else AlterObsidian
                                    ),
                                    modifier = Modifier.testTag("activate_card_${card.id}")
                                ) {
                                    Text(if (isActive) "Deactivate" else "Activate")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (!isActive) vm.activateRealityCard(card)
                                        vm.navigate(AppDestination.PLAY_WORLD)
                                    }
                                ) {
                                    Text("Inspect")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (inCombo) selectedForCombo.removeAll { it.id == card.id }
                                        else if (selectedForCombo.size < 4) {
                                            selectedForCombo.add(card)
                                            showCombinerPanel = true
                                        }
                                    },
                                    modifier = Modifier.testTag("combo_card_${card.id}")
                                ) {
                                    Text(if (inCombo) "Selected" else "+ Combo")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RealityCardSigil(card: RealityCard) {
    val catColor = Color(card.category.accentHex)
    val rarColor = Color(card.rarity.badgeHex)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(catColor.copy(alpha = 0.25f), rarColor.copy(alpha = 0.14f))))
            .border(1.dp, rarColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.42f
            drawCircle(catColor.copy(alpha = 0.35f), radius = r, center = Offset(cx, cy), style = Stroke(1.6f))
            val sides = (card.category.index % 4) + 3
            val poly = Path()
            for (i in 0 until sides) {
                val angle = (i * 2.0 * Math.PI / sides) - Math.PI / 2.0 + (card.number % 7) * 0.15
                val px = cx + (kotlin.math.cos(angle) * r * 0.85f).toFloat()
                val py = cy + (kotlin.math.sin(angle) * r * 0.85f).toFloat()
                if (i == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
            }
            poly.close()
            drawPath(poly, catColor.copy(alpha = 0.45f))
            drawPath(poly, Color.White.copy(alpha = 0.85f), style = Stroke(1.4f))
        }
    }
}
