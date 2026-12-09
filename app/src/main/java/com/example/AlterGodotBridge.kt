package com.example

import android.content.Intent
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot

/** Read-only bridge for passing the selected native realm into the Godot scene. */
class AlterGodotBridge(godot: Godot, intent: Intent) : GodotPlugin(godot) {
    private val worldId = intent.getStringExtra(AlterGodotActivity.EXTRA_WORLD_ID) ?: "prime_alpha"
    private val playerName = intent.getStringExtra(AlterGodotActivity.EXTRA_PLAYER_NAME) ?: "Architect"
    private val activeCardIds = intent.getStringExtra(AlterGodotActivity.EXTRA_ACTIVE_CARD_IDS) ?: ""

    override fun getPluginName(): String = "AlterBridge"

    @UsedByGodot
    fun getWorldId(): String = worldId

    @UsedByGodot
    fun getPlayerName(): String = playerName

    @UsedByGodot
    fun getActiveCardIds(): String = activeCardIds
}
