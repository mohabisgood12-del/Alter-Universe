package com.example

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotFragment
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/**
 * Hosts the Godot 4.7 3D world inside the existing Alter Universe Android app.
 * The native Compose app remains responsible for accounts, cards, and social systems.
 */
class AlterGodotActivity : FragmentActivity(), GodotHost {
    companion object {
        const val EXTRA_WORLD_ID = "alter.world_id"
        const val EXTRA_PLAYER_NAME = "alter.player_name"
        const val EXTRA_ACTIVE_CARD_IDS = "alter.active_card_ids"
    }

    private var godotFragment: GodotFragment? = null
    private var bridgePlugin: AlterGodotBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val container = FrameLayout(this).apply {
            id = View.generateViewId()
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(container)

        val existing = supportFragmentManager.findFragmentById(container.id)
        if (existing is GodotFragment) {
            godotFragment = existing
        } else {
            godotFragment = GodotFragment()
            supportFragmentManager.beginTransaction()
                .replace(container.id, godotFragment!!)
                .commitNowAllowingStateLoss()
        }
    }

    override fun getActivity(): Activity = this

    override fun getGodot(): Godot? = godotFragment?.godot

    override fun getHostPlugins(godot: Godot): Set<GodotPlugin> {
        val bridge = bridgePlugin ?: AlterGodotBridge(godot, intent).also {
            bridgePlugin = it
        }
        return setOf(bridge)
    }
}
