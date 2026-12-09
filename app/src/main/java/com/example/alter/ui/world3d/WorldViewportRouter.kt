package com.example.alter.ui.world3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.alter.engine.render.RenderTier
import com.example.alter.engine.render.WorldRenderCallbacks
import com.example.alter.engine.render.WorldRenderState
import com.example.alter.engine.render.WorldRenderer
import com.example.alter.engine.render.toRenderTier
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.ui.world3d.filament.FilamentNativeSupport
import com.example.alter.ui.world3d.filament.FilamentWorldRenderer

/**
 * Low-tier Jetpack Compose Canvas pseudo-3D fallback renderer.
 */
object CanvasWorldRenderer : WorldRenderer {
    override val tier: RenderTier = RenderTier.LOW_CANVAS
    override val rendererName: String = "Canvas Low-Tier Fallback"

    @Composable
    override fun Viewport(
        state: WorldRenderState,
        callbacks: WorldRenderCallbacks,
        modifier: Modifier
    ) {
        WorldViewport3D(
            worldSeed = state.worldSeed,
            terrainDeltas = state.terrainDeltas,
            bodies = state.bodies,
            constraints = state.constraints,
            trafficLights = state.trafficLights,
            vehicles = state.vehicles,
            citizens = state.citizens,
            env = state.env,
            player = state.player,
            peers = state.peers,
            notes = state.notes,
            discoveries = state.discoveries,
            cameraMode = state.cameraMode,
            visualTheme = state.visualTheme,
            quality = state.quality,
            selectedBodyId = state.selectedBodyId,
            isGrabToolActive = state.isGrabToolActive,
            lastShockwaveTimeMs = state.lastShockwaveTimeMs,
            onCameraDrag = callbacks.onCameraDrag,
            onSelectBody = callbacks.onSelectBody,
            onFlingBody = callbacks.onFlingBody,
            modifier = modifier,
            timeOfDayHours = state.timeOfDayHours
        )
    }
}

object WorldRendererSelector {
    fun resolve(
        quality: GraphicsQuality,
        filamentNativeAvailable: Boolean = FilamentNativeSupport.isAvailable
    ): WorldRenderer {
        val tier = quality.toRenderTier()
        return if (tier == RenderTier.LOW_CANVAS || !filamentNativeAvailable) {
            CanvasWorldRenderer
        } else {
            FilamentWorldRenderer(tier)
        }
    }
}

@Composable
fun WorldViewportRouter(
    state: WorldRenderState,
    callbacks: WorldRenderCallbacks,
    modifier: Modifier = Modifier
) {
    val renderer = remember(state.quality) {
        WorldRendererSelector.resolve(state.quality)
    }
    renderer.Viewport(state = state, callbacks = callbacks, modifier = modifier)
}
