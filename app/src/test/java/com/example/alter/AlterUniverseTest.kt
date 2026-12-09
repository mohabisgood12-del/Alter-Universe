package com.example.alter

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.AlterAuthGateApp
import com.example.AlterRootApp
import com.example.alter.data.remote.AiCreationKind
import com.example.alter.data.remote.ByoAiStudioClient
import com.example.alter.data.subscriptions.EntitlementEnforcer
import com.example.alter.data.subscriptions.SubscriptionPlan
import com.example.alter.engine.cards.CardCategory
import com.example.alter.engine.cards.CardCombinationEngine
import com.example.alter.engine.cards.CardEffectExecutor
import com.example.alter.engine.cards.RealityCardCatalog
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.ConstraintType
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsConstraint
import com.example.alter.engine.physics.PhysicsEngine
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.physics.WeatherMode
import com.example.alter.engine.render.AtmosphereLightingCalculator
import com.example.alter.engine.render.RenderTier
import com.example.alter.engine.render.toRenderTier
import com.example.alter.engine.world.CityTrafficSystem
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.RoadAxis
import com.example.alter.engine.world.SavedWorldState
import com.example.alter.engine.world.SeedWorldData
import com.example.alter.engine.world.SignalPhase
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.TrafficLightNode
import com.example.alter.engine.world.TrafficVehicle
import com.example.alter.engine.world.VehicleKind
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WorldGenerator
import com.example.alter.ui.theme.AlterTheme
import com.example.alter.ui.world3d.WorldRendererSelector
import com.example.alter.viewmodel.AlterViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AlterUniverseTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all 750 reality cards have unique ids, unique names, 50 per category, and execute cleanly`() {
        val cards = RealityCardCatalog.allCards
        assertEquals(750, cards.size)
        assertEquals(750, cards.map { it.id }.toSet().size)
        assertEquals(750, cards.map { it.name }.toSet().size)

        for (cat in CardCategory.entries) {
            val count = cards.count { it.category == cat }
            assertEquals("Category ${cat.displayName} must have 50 cards", 50, count)
        }

        val seedBodies = SeedWorldData.initialBodies()
        for (card in cards) {
            val out = CardEffectExecutor.applyImmediateCardAction(card, seedBodies, Vec3(), "test_runner")
            assertTrue("Card ${card.name} should emit log", out.logs.isNotEmpty())
            val env = CardEffectExecutor.compileEnvironment(listOf(card), -9.81f, Vec3())
            assertTrue(env.activeCardEffects.contains(card.name))
        }
    }

    @Test
    fun `reality cards and advanced physics modules alter real simulation trajectories`() {
        val cube = PhysicsBody(
            id = "test_cube",
            label = "Cube",
            shape = BodyShape.CUBE,
            material = MaterialKind.RUBBER_ELASTOMER,
            position = Vec3(0f, 10f, 0f)
        )
        val player = PlayerAvatarPhysics()

        val standardEnv = CardEffectExecutor.compileEnvironment(emptyList(), -9.81f, player.position)
        val flippedCard = RealityCardCatalog.getById("rc_002")!! // Gravity Flip
        val flippedEnv = CardEffectExecutor.compileEnvironment(listOf(flippedCard), -9.81f, player.position)

        val resStd = PhysicsEngine.step(listOf(cube), emptyList(), standardEnv, player, 0f, 0f, false, 0f, { _, _ -> 0f }, 0.03f)
        val resFlip = PhysicsEngine.step(listOf(cube), emptyList(), flippedEnv, player, 0f, 0f, false, 0f, { _, _ -> 0f }, 0.03f)

        assertTrue("Standard gravity pulls downward", resStd.bodies.first().position.y < 10f)
        assertTrue("Gravity Flip accelerates upward", resFlip.bodies.first().position.y > 10f)

        val freezeCard = RealityCardCatalog.getById("rc_051")!! // Time Freeze
        val frozenEnv = CardEffectExecutor.compileEnvironment(listOf(freezeCard), -9.81f, player.position)
        val resFrozen = PhysicsEngine.step(listOf(cube), emptyList(), frozenEnv, player, 0f, 0f, false, 0f, { _, _ -> 0f }, 0.03f)
        assertEquals(10f, resFrozen.bodies.first().position.y, 0.0001f)

        // Verify ecosystemGrowthRate, energyConversionRate, corruptionIntensity & dimensionFold
        val timberBody = PhysicsBody(
            id = "timber_seed",
            label = "Seedling Crate",
            shape = BodyShape.CUBE,
            material = MaterialKind.TIMBER,
            position = Vec3(73.5f, 3f, 0f),
            integrity = 0.6f,
            scaleMultiplier = 1.0f
        )
        val ecoFoldEnv = PhysicsEnvironment(
            ecosystemGrowthRate = 2.0f,
            energyConversionRate = 1.5f,
            corruptionIntensity = 0.8f,
            dimensionFold = 1.0f
        )
        val ecoOut = PhysicsEngine.step(listOf(timberBody), emptyList(), ecoFoldEnv, player, 0f, 0f, false, 0.5f, { _, _ -> 0f }, 0.04f)
        val outBody = ecoOut.bodies.first()
        assertTrue("Dimension fold wraps x beyond 72m", outBody.position.x < 0f)
        assertTrue("Energy conversion lifts energized crystal/solar or timber grows", outBody.scaleMultiplier > 1.0f)
    }

    @Test
    fun `card combination engine detects conflicts and creates valid synergies`() {
        val lowGrav = RealityCardCatalog.getById("rc_001")!!
        val infBounce = RealityCardCatalog.getById("rc_101")!!
        val timeFreeze = RealityCardCatalog.getById("rc_051")!!
        val hyperChrono = RealityCardCatalog.getById("rc_053")!!

        val compat = CardCombinationEngine.checkCompatibility(infBounce, listOf(lowGrav))
        assertTrue(compat.isCompatible)
        assertTrue(compat.synergyPreview.contains("Orbital Trampoline"))

        val conflict = CardCombinationEngine.checkCompatibility(hyperChrono, listOf(timeFreeze))
        assertFalse(conflict.isCompatible)
        assertTrue(conflict.blockingConflicts.isNotEmpty())

        val combo = CardCombinationEngine.combineCards(listOf(lowGrav, infBounce), "Zero-Loss Bounce")
        assertNotNull(combo)
        assertEquals(2, combo!!.cardIds.size)
    }

    @Test
    fun `procedural chunk streamer loads only local radius`() {
        val chunks = WorldGenerator.streamVisibleChunks(42019L, Vec3(0f, 0f, 0f), emptyList(), radiusChunks = 2)
        assertEquals(25, chunks.size)
    }

    @Test
    fun `entitlement enforcer and BYO AI blueprint validation enforce safety boundaries`() {
        assertTrue(EntitlementEnforcer.canCreatePrivateWorld(SubscriptionPlan.EXPLORER, 0))
        assertFalse(EntitlementEnforcer.canCreatePrivateWorld(SubscriptionPlan.EXPLORER, 1))
        assertTrue(EntitlementEnforcer.canCreatePrivateWorld(SubscriptionPlan.INFINITY, 10))

        val bp = ByoAiStudioClient.parseAndValidateJson(
            """{"title":"Orbital Spire","summary":"Floating tower","shape":"MONOLITH","material":"AETHER_CRYSTAL","gravity":99.0,"bounce":1.2}""",
            AiCreationKind.STRUCTURE
        )
        assertEquals("Orbital Spire", bp.title)
        assertEquals(2.0f, bp.gravityHint, 0.001f)
    }

    @Test
    fun `living city traffic lights, vehicles, driving, and NPCs react to reality cards`() {
        val baseLights = CityTrafficSystem.initialTrafficLights()
        val t0Lights = CityTrafficSystem.stepTrafficLights(baseLights, 1.0f)
        val t9Lights = CityTrafficSystem.stepTrafficLights(baseLights, 9.5f)
        assertEquals(SignalPhase.NS_GREEN, t0Lights.first().phase)
        assertEquals(SignalPhase.EW_GREEN, t9Lights.first().phase)

        val redNsLight = TrafficLightNode("tl_0_0", 0f, 0f, phase = SignalPhase.EW_GREEN)
        val approachingCar = TrafficVehicle(
            id = "car_test",
            kind = VehicleKind.SEDAN,
            axis = RoadAxis.NORTH_SOUTH,
            laneCoord = 2.0f,
            direction = 1f,
            position = Vec3(2.0f, 0.7f, -9.0f),
            speed = 10.0f
        )
        val envNormal = CardEffectExecutor.compileEnvironment(emptyList(), -9.81f, Vec3())
        val steppedCar = CityTrafficSystem.stepVehicles(
            vehicles = listOf(approachingCar),
            lights = listOf(redNsLight),
            env = envNormal,
            playerPos = Vec3(50f, 0f, 50f),
            playerYawDeg = 0f,
            moveStickX = 0f,
            moveStickZ = 0f,
            terrainHeightAt = { _, _ -> 0f },
            dt = 0.033f
        ).first()
        assertTrue("Car must brake before red light", steppedCar.speed < approachingCar.speed)

        val drivenCar = approachingCar.copy(isDrivenByPlayer = true, speed = 0f)
        val drivenAfter = CityTrafficSystem.stepVehicles(
            vehicles = listOf(drivenCar),
            lights = listOf(redNsLight),
            env = envNormal,
            playerPos = drivenCar.position,
            playerYawDeg = 0f,
            moveStickX = 0f,
            moveStickZ = 1f,
            terrainHeightAt = { _, _ -> 0f },
            dt = 0.033f
        ).first()
        assertTrue("Player-driven car accelerates forward", drivenAfter.position.z > drivenCar.position.z)

        val npc = CityTrafficSystem.initialCitizens().first()
        val flippedEnv = CardEffectExecutor.compileEnvironment(
            listOf(RealityCardCatalog.getById("rc_002")!!),
            -9.81f,
            Vec3()
        )
        assertTrue(npc.contextualDialogue(flippedEnv).contains("Gravity just flipped", ignoreCase = true))
    }

    @Test
    fun `unauthenticated auth gate displays Google Sign-In UI`() {
        composeRule.setContent {
            AlterTheme {
                AlterAuthGateApp()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Alter").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun `main menu and playable 3D world HUD work with radial quick-menu and zero numbers`() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val vm = AlterViewModel(ctx)
        composeRule.setContent {
            AlterTheme {
                AlterRootApp(vm = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Alter").assertIsDisplayed()
        assertTrue("Player-facing UI copy should not contain 750", composeRule.onAllNodesWithText("750", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("main_menu_list").performScrollToNode(hasTestTag("onboarding_card"))
        composeRule.onNodeWithTag("onboarding_card").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_skip_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_card").assertDoesNotExist()

        composeRule.onNodeWithTag("main_menu_list").performScrollToNode(hasTestTag("menu_cards_tile"))
        composeRule.onNodeWithTag("menu_cards_tile").assertIsDisplayed()
        composeRule.onNodeWithText("Reality Cards").assertIsDisplayed()
        composeRule.onNodeWithTag("main_menu_list").performScrollToNode(hasTestTag("enter_prime_world_button"))
        composeRule.onNodeWithTag("enter_prime_world_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_jump_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_cards_drawer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_multiplayer_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_radial_menu_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_radial_cards_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_radial_builder_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_grab_tool_button").performClick()
        composeRule.onNodeWithTag("hud_pulse_button").performClick()
        composeRule.onNodeWithTag("hud_time_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("hud_sound_button").assertIsDisplayed().performClick()
    }

    @Test
    fun `player collision stands on tops, steps up low ledges, blocks at walls, and rides moving platforms`() {
        val env = CardEffectExecutor.compileEnvironment(emptyList(), -9.81f, Vec3())
        val wall = PhysicsBody("wall", "Wall", BodyShape.CUBE, MaterialKind.OBSIDIAN, Vec3(0f, 2f, 4f), size = Vec3(4f, 4f, 1.5f), isStatic = true)
        val player = PlayerAvatarPhysics(position = Vec3(0f, 1.15f, 2.5f), yawDegrees = 0f, isGrounded = true)
        val wallStep = PhysicsEngine.step(listOf(wall), emptyList(), env, player, 0f, 1f, false, 0f, { _, _ -> 0f }, 0.033f)
        assertTrue("Wall blocks player Z <= 4 - 0.75 - 0.45", wallStep.player.position.z <= 2.81f)

        val ledge = PhysicsBody("ledge", "Step", BodyShape.CUBE, MaterialKind.TITANIUM, Vec3(0f, 0.225f, 1.0f), size = Vec3(3f, 0.45f, 1.2f), isStatic = true)
        val pStep = PlayerAvatarPhysics(position = Vec3(0f, 1.15f, 0.35f), yawDegrees = 0f, isGrounded = true)
        val ledgeRes = PhysicsEngine.step(listOf(ledge), emptyList(), env, pStep, 0f, 1f, false, 0f, { _, _ -> 0f }, 0.033f)
        assertTrue("Player steps onto 0.45m ledge", ledgeRes.player.position.y >= 1.59f)

        val platform = PhysicsBody("plat", "Ferry", BodyShape.BRIDGE, MaterialKind.TITANIUM, Vec3(0f, 1.0f, 0f), size = Vec3(4f, 0.6f, 4f), isStatic = true)
        val constraint = PhysicsConstraint(
            id = "c_move",
            type = ConstraintType.MOVING_PLATFORM,
            bodyAId = "plat",
            bodyBId = "plat",
            platformAmplitude = Vec3(6f, 0f, 0f),
            platformFrequency = 1.0f
        )
        val rider = PlayerAvatarPhysics(position = Vec3(0f, 1.3f + 1.15f, 0f), yawDegrees = 0f, isGrounded = true)
        val rideRes = PhysicsEngine.step(listOf(platform), listOf(constraint), env, rider, 0f, 0f, false, 1.0f, { _, _ -> 0f }, 0.033f)
        assertTrue("Player rides moving platform in X", rideRes.player.position.x > 0.05f)
        assertTrue("Player stays grounded on platform top", rideRes.player.isGrounded)
    }

    @Test
    fun `portal contact detection and 160 body cap preserve static world integrity`() {
        val bodies = mutableListOf<PhysicsBody>()
        val portal = PhysicsBody("p1", "Portal", BodyShape.PORTAL, MaterialKind.AETHER_CRYSTAL, Vec3(-10f, 2f, -14f), isStatic = true, portalTargetWorldId = "planet_solaris")
        bodies.add(portal)
        repeat(175) { idx ->
            bodies.add(PhysicsBody("dyn_$idx", "Cube $idx", BodyShape.CUBE, MaterialKind.TIMBER, Vec3(idx.toFloat(), 2f, 0f), isStatic = false))
        }
        val capped = PhysicsEngine.enforceBodyCap(bodies, emptyList(), maxBodies = 160)
        assertEquals(160, capped.size)
        assertTrue("Portal is preserved", capped.any { it.id == "p1" })
        assertFalse("Oldest loose body dyn_0 trimmed", capped.any { it.id == "dyn_0" })
        assertTrue("Newest loose body dyn_174 kept", capped.any { it.id == "dyn_174" })

        assertNotNull(PhysicsEngine.detectPortalContact(Vec3(-9.5f, 1.5f, -13.5f), capped))
    }

    @Test
    fun `per-world repository persistence handles NaN rejection and starter planet free slot fix`() = kotlinx.coroutines.runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val repo = com.example.alter.data.AlterRepository(ctx)
        val validBody = PhysicsBody("b_ok", "Valid", BodyShape.CUBE, MaterialKind.SOLAR_GOLD, Vec3(3f, 4f, 5f))
        val nanBody = PhysicsBody("b_nan", "Corrupt", BodyShape.CUBE, MaterialKind.SOLAR_GOLD, Vec3(Float.NaN, 1f, 0f))
        val worldMeta = SeedWorldData.worlds.first()

        val savedOk = repo.saveWorldState(
            SavedWorldState(
                worldMeta = worldMeta,
                bodies = listOf(validBody, nanBody),
                terrainDeltas = listOf(TerrainDelta(1, 2, 1.5f)),
                activeCardIds = listOf("rc_001"),
                player = PlayerAvatarPhysics(position = Vec3(12f, 2f, -4f)),
                discoveries = SeedWorldData.initialDiscoveries
            )
        )
        assertTrue("Valid save strips NaN bodies and succeeds", savedOk)

        val rejectedNanPlayer = repo.saveWorldState(
            SavedWorldState(
                worldMeta = worldMeta,
                bodies = listOf(validBody),
                terrainDeltas = emptyList(),
                activeCardIds = emptyList(),
                player = PlayerAvatarPhysics(position = Vec3(Float.NaN, 0f, 0f)),
                discoveries = emptyList()
            )
        )
        assertFalse("NaN player pose is rejected", rejectedNanPlayer)

        val loaded = repo.loadAllWorldStates()[worldMeta.id]
        assertNotNull(loaded)
        assertEquals(1, loaded!!.bodies.size)
        assertEquals("b_ok", loaded.bodies.first().id)
        assertEquals(12f, loaded.player.position.x, 0.01f)

        val vm = AlterViewModel(ctx)
        val msg1 = vm.createPrivatePlanet("My Free Orbit", -5.0f)
        assertTrue("Free plan allows 1st personal planet: $msg1", msg1.startsWith("Created"))
        val msg2 = vm.createPrivatePlanet("Second Locked Orbit", -5.0f)
        assertTrue("Free plan blocks 2nd personal planet: $msg2", msg2.contains("slot", ignoreCase = true) || msg2.contains("Upgrade", ignoreCase = true))
    }

    @Test
    fun `billing blocks unpaid unlocks, social starts honest, and deleteAllLocalData wipes local state`() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val vm = AlterViewModel(ctx)
        val st0 = vm.uiState.value
        assertEquals(SubscriptionPlan.EXPLORER, st0.activePlan)
        assertTrue("Billing history starts empty", st0.billingHistory.isEmpty())
        assertTrue("No fake friends seeded", st0.socialProfiles.isEmpty())
        assertTrue("No fake chat seeded", st0.chatMessages.isEmpty())

        vm.switchSubscriptionPlan(SubscriptionPlan.INFINITY)
        assertEquals("Paid tier cannot be unlocked for free", SubscriptionPlan.EXPLORER, vm.uiState.value.activePlan)
        assertTrue(vm.uiState.value.hudBannerMessage.contains("Google Play", ignoreCase = true))

        vm.sendChatMessage("Hello real session")
        assertEquals(1, vm.uiState.value.chatMessages.size)

        vm.completeOnboarding()
        assertTrue(vm.uiState.value.onboardingDone)

        vm.deleteAllLocalData()
        assertFalse(vm.uiState.value.onboardingDone)
        assertEquals("prime_alpha", vm.uiState.value.activeWorld.id)
    }

    @Test
    fun `world renderer selector maps tiers and atmosphere models sun arc, night lights, and wet roads`() {
        assertEquals(
            RenderTier.LOW_CANVAS,
            GraphicsQuality.LOW.toRenderTier()
        )
        assertEquals(
            RenderTier.FILAMENT_ULTRA,
            WorldRendererSelector.resolve(
                GraphicsQuality.ULTRA,
                filamentNativeAvailable = true
            ).tier
        )
        assertEquals(
            RenderTier.LOW_CANVAS,
            WorldRendererSelector.resolve(
                GraphicsQuality.ULTRA,
                filamentNativeAvailable = false
            ).tier
        )

        val clearEnv = CardEffectExecutor.compileEnvironment(emptyList(), -9.81f, Vec3())
        val noon = AtmosphereLightingCalculator.compute(
            12.0f, clearEnv, VisualThemeMode.REALISTIC, GraphicsQuality.ULTRA
        )
        assertTrue("Noon sun high", noon.sunElevationDeg > 45f)
        assertFalse("Streetlights off at noon", noon.streetLightsEnabled)
        assertTrue("Ultra enables SSAO", noon.aoEnabled)
        assertEquals(3, noon.shadowCascades)
        assertEquals(2048, noon.shadowMapSize)

        val golden = AtmosphereLightingCalculator.compute(
            18.0f, clearEnv, VisualThemeMode.REALISTIC, GraphicsQuality.HIGH
        )
        assertTrue("Golden hour factor active", golden.goldenHourFactor > 0.7f)
        assertTrue("Light shafts active at golden hour", golden.lightShaftIntensity > 0.5f)

        val night = AtmosphereLightingCalculator.compute(
            22.5f, clearEnv, VisualThemeMode.REALISTIC, GraphicsQuality.HIGH
        )
        assertEquals(1.0f, night.nightFactor, 0.01f)
        assertTrue("Street lights active at night", night.streetLightsEnabled)
        assertTrue("Headlights active at night", night.headlightsEnabled)
        assertTrue("Stars visible at night", night.starVisibility > 0.9f)

        val rainEnv = PhysicsEnvironment(weatherMode = WeatherMode.ENDLESS_RAIN)
        val rainAtmo = AtmosphereLightingCalculator.compute(
            13.0f, rainEnv, VisualThemeMode.REALISTIC, GraphicsQuality.HIGH
        )
        assertTrue("Rain makes roads wet", rainAtmo.roadWetness > 0.85f)
        assertTrue("Rain drives fog", rainAtmo.fogDensity > 0.01f)
        assertTrue("Headlights turn on in heavy rain", rainAtmo.headlightsEnabled)
    }

    @Test
    fun `driven car steers smoothly with joystick and selected object inspector controls work`() {
        val env = CardEffectExecutor.compileEnvironment(emptyList(), -9.81f, Vec3())
        val car = TrafficVehicle(
            id = "car_steer_test",
            kind = VehicleKind.SPORTS_COUPE,
            axis = RoadAxis.NORTH_SOUTH,
            laneCoord = 2.0f,
            direction = 1f,
            position = Vec3(0f, 0.7f, 0f),
            yawDegrees = 0f,
            isDrivenByPlayer = true
        )
        val steered = CityTrafficSystem.stepVehicles(
            vehicles = listOf(car),
            lights = emptyList(),
            env = env,
            playerPos = car.position,
            playerYawDeg = 0f,
            moveStickX = 1.0f,
            moveStickZ = 1.0f,
            terrainHeightAt = { _, _ -> 0f },
            dt = 0.05f
        ).first()
        assertTrue("Driven car steers right when moveStickX > 0", steered.yawDegrees > 0.5f)
        assertTrue("Driven car advances along steered heading", steered.position.x > 0f && steered.position.z > 0f)

        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val vm = AlterViewModel(ctx)
        vm.setSoundEnabled(false)
        assertFalse(vm.uiState.value.soundEnabled)
        vm.setHapticsEnabled(false)
        assertFalse(vm.uiState.value.hapticsEnabled)
        vm.setAutoDayNight(false)
        assertFalse(vm.uiState.value.autoDayNight)

        vm.placeStructureInWorld(isStatic = false)
        val built = vm.uiState.value.bodies.last()
        vm.selectBody(built.id)
        assertEquals(built.id, vm.uiState.value.selectedBodyId)

        vm.impulseSelectedBodyUp()
        val launched = vm.uiState.value.bodies.first { it.id == built.id }
        assertTrue("Selected body launched upward", launched.velocity.y > 5f)

        vm.toggleSelectedBodyStatic()
        val frozen = vm.uiState.value.bodies.first { it.id == built.id }
        assertTrue("Selected body frozen", frozen.isStatic)

        vm.deleteSelectedBody()
        assertFalse("Deleted body removed", vm.uiState.value.bodies.any { it.id == built.id })
        assertEquals(null, vm.uiState.value.selectedBodyId)

        val sfx = com.example.alter.engine.audio.SoundAndHapticsEngine(ctx)
        sfx.playJump()
        sfx.playPulseShockwave()
        sfx.playCardActivate(isSynergy = true)
        sfx.release()
    }
}
