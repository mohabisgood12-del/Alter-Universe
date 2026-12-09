package com.example.alter.engine.cards

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.WeatherMode

internal object CardSeedsPart3 {

    fun load(): List<RealityCard> = buildList {
        addAll(buildCategoryCards(CardCategory.OBJECT_TRANSFORMATION, 501, transformSpecs()))
        addAll(buildCategoryCards(CardCategory.PORTALS_AND_TRANSPORTATION, 551, portalSpecs()))
        addAll(buildCategoryCards(CardCategory.SOUND_AND_LIGHT, 601, soundLightSpecs()))
        addAll(buildCategoryCards(CardCategory.LOGIC_AND_AUTOMATION, 651, logicSpecs()))
        addAll(buildCategoryCards(CardCategory.EXPERIMENTAL_IMPOSSIBLE, 701, experimentalSpecs()))
    }

    private fun transformSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Object Duplication", "Clones the most recent dynamic body into adjacent physics slots.", CardRarity.EPIC, CardEffectModule.OBJECT_DUPLICATION, CardEffectParams(duplicateCount = 2), preview = "Clone Body x2"),
            CardSeedSpec("Object Shrinking", "Compresses dynamic objects to 52% scale while keeping momentum.", CardRarity.RARE, CardEffectModule.OBJECT_SCALE, CardEffectParams(scaleMultiplier = 0.52f), preview = "Scale 0.52x"),
            CardSeedSpec("Object Growth", "Expands dynamic objects to 185% scale for towering architectural scale.", CardRarity.RARE, CardEffectModule.OBJECT_SCALE, CardEffectParams(scaleMultiplier = 1.85f), preview = "Scale 1.85x")
        )
        val names = listOf(
            "Micro-Miniaturize", "Colossus Swell", "Twin Echo", "Triple Mitosis", "Mirror Clone",
            "Gilded Alchemist", "Crystal Transmute", "Rubberize All", "Timber Carve", "Obsidian Harden",
            "Compact Cube", "Titan Expand", "Phantom Copy", "Mass Shift", "Atomize Scale",
            "Prism Reshape", "Hollow Shell", "Dense Core", "Giant Stride", "Pinpoint Shrink",
            "Alloy Shift", "Ice Temper", "Solar Polish", "Corrupt Morph", "Elastic Morph",
            "Duplicate Surge", "Scale Pulse", "Nano Compress", "Macro Inflate", "Fractal Split",
            "Matter Rewrite", "Density Flip", "Buoyant Morph", "Ferro Transmute", "Chromatic Shift",
            "Heavy Forge", "Feather Morph", "Volume Double", "Half-Size", "Triple Echo",
            "Lattice Morph", "Glass Alchemize", "Core Stretch", "Prism Clone", "Titan Mitosis",
            "Micro Copy", "Scale Harmonizer"
        )
        return core + names.mapIndexed { i, title ->
            when (i % 3) {
                0 -> CardSeedSpec(title, "Duplicates active dynamic objects (${(i % 3) + 1} copies).", CardRarity.entries[(i + 1) % 5], CardEffectModule.OBJECT_DUPLICATION, CardEffectParams(duplicateCount = (i % 3) + 1), preview = "Clone x${(i % 3) + 1}")
                1 -> {
                    val s = if (i % 2 == 0) 0.45f + (i % 4) * 0.1f else 1.35f + (i % 5) * 0.2f
                    CardSeedSpec(title, "Rescales dynamic objects to ${"%.2f".format(s)}x size.", CardRarity.RARE, CardEffectModule.OBJECT_SCALE, CardEffectParams(scaleMultiplier = s), preview = "Scale ${"%.2f".format(s)}x")
                }
                else -> CardSeedSpec(title, "Transforms object composition into ${MaterialKind.entries[i % MaterialKind.entries.size].name}.", CardRarity.UNCOMMON, CardEffectModule.MATERIAL_MUTATION, CardEffectParams(mutateMaterial = MaterialKind.entries[i % MaterialKind.entries.size]), preview = "Mutate Matter")
            }
        }
    }

    private fun portalSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Portal Creation", "Opens a shimmering inter-world gateway connecting directly to neighboring planets.", CardRarity.LEGENDARY, CardEffectModule.PORTAL_CREATION, CardEffectParams(spawnShape = BodyShape.PORTAL, spawnMaterial = MaterialKind.AETHER_CRYSTAL), preview = "Open World Gate")
        )
        val names = listOf(
            "Solaris Beacon", "Nexus Archway", "Warp Threshold", "Transit Pylon", "Starlight Gate",
            "Skyway Link", "Orbital Tether", "Slipstream Gate", "Anchor Portal", "Crossroad Ring",
            "Quantum Ferry", "Hyperloop Arch", "Aether Waypoint", "Horizon Door", "Wormhole Frame",
            "Transit Spire", "Drift Gate", "Void Corridor", "Continent Bridge", "Planet Relay",
            "Blink Pad", "Vector Shuttle", "Astral Arch", "Echo Waygate", "Pulse Tunnel",
            "Dimensional Ferry", "Jump Ring", "Starport Pylon", "Flux Doorway", "Subspace Arch",
            "Tidal Gate", "Obsidian Portal", "Verdant Gate", "Solaris Relay", "Sanctum Link",
            "Waypoint Pillar", "Cross-World Conduit", "Beacon Threshold", "Gravity Lift Gate", "Rift Passage",
            "Orbital Elevator", "Hyper-Transit", "Shimmer Gate", "Nexus Conduit", "Voyager Ring",
            "Expedition Arch", "Warp Beacon", "Horizon Link", "Starbound Gate"
        )
        return core + names.mapIndexed { i, title ->
            CardSeedSpec(title, "Materializes a traversable dimensional portal node linking across regions.", CardRarity.entries[(i + 2) % 6], CardEffectModule.PORTAL_CREATION, CardEffectParams(spawnShape = BodyShape.PORTAL, spawnMaterial = MaterialKind.AETHER_CRYSTAL), preview = "Portal Gateway")
        }
    }

    private fun soundLightSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Sound Explosion", "Triggers a concussive acoustic shockwave that launches nearby physics bodies.", CardRarity.EPIC, CardEffectModule.ACOUSTIC_IMPULSE, CardEffectParams(acousticImpulse = 3.8f), preview = "Acoustic Blast 3.8"),
            CardSeedSpec("Light Absorption", "Absorbs ambient photons, plunging the region into dramatic shadow contrast.", CardRarity.RARE, CardEffectModule.LIGHT_MODULATION, CardEffectParams(lightAbsorption = 0.72f), preview = "72% Shadow Absorb")
        )
        val names = listOf(
            "Sonic Boom", "Resonant Choir", "Bass Tremor", "Harmonic Ripple", "Echo Chamber",
            "Sub-Bass Pulse", "Chime Wave", "Thunder Clap", "Doppler Burst", "Acoustic Ring",
            "Reverb Shock", "Shatter Pitch", "Ultrasound Push", "Crescendo Wave", "Bell Strike",
            "Twilight Dimmer", "Prism Flare", "Neon Bloom", "Eclipse Veil", "Lumen Drain",
            "Dawn Radiance", "Starlight Amplify", "Shadow Curtain", "Umbra Wash", "Laser Glint",
            "Spectral Shift", "Glow Saturation", "Nocturne Filter", "Halo Flash", "Refraction Mist",
            "Vesper Shade", "Solar Glare", "Biolume Tint", "Dusk Wash", "Obsidian Darkness",
            "Photon Flood", "Flashbang Pop", "Chromatic Pulse", "Strobe Flare", "Aurora Tint",
            "Cymbal Shock", "Tuning Fork", "Wavefront Boom", "Siren Impulse", "Clarion Blast",
            "Twilight Glow", "Midnight Shroud", "Prism Radiance"
        )
        return core + names.mapIndexed { i, title ->
            if (i % 2 == 0) {
                val imp = 1.4f + (i % 7) * 0.45f
                CardSeedSpec(title, "Emits a kinetic sound wave of ${"%.1f".format(imp)}x impulse.", CardRarity.entries[i % 5], CardEffectModule.ACOUSTIC_IMPULSE, CardEffectParams(acousticImpulse = imp), preview = "Sonic +${"%.1f".format(imp)}")
            } else {
                val abs = (-0.35f + (i % 7) * 0.18f).coerceIn(-0.4f, 0.88f)
                CardSeedSpec(title, "Alters ambient light absorption by ${(abs * 100).toInt()}%.", CardRarity.entries[i % 5], CardEffectModule.LIGHT_MODULATION, CardEffectParams(lightAbsorption = abs), preview = "Light ${(abs * 100).toInt()}%")
            }
        }
    }

    private fun logicSpecs(): List<CardSeedSpec> {
        val names = listOf(
            "Clock Oscillator", "AND Gate Relay", "OR Gate Bridge", "XOR Inverter", "Flip-Flop Latch",
            "Timer Sequencer", "Piston Actuator", "Kinetic Trigger", "Sensor Beacon", "Proximity Switch",
            "Auto-Launcher", "Conveyor Pulse", "Turntable Drive", "Spring Repeater", "Pendulum Clock",
            "Counter Node", "Signal Amplifier", "Delay Buffer", "State Machine", "Servo Pivot",
            "Magnetic Latch", "Pressure Plate", "Optical Tripwire", "Gravity Switch", "Momentum Gate",
            "Loop Controller", "Pulse Divider", "Feedback Ring", "Auto-Stabilizer", "Rhythm Engine",
            "Hydraulic Lift", "Gearbox Step", "Flywheel Store", "Ratchet Lock", "Detent Trigger",
            "Logic Bus", "Node Multiplexer", "Threshold Trigger", "Safety Cutoff", "Harmonic Driver",
            "Sequence Matrix", "Beacon Synchronizer", "Auto-Assembler", "Switchboard Core", "Relay Array",
            "Stepper Pulse", "Circuit Sequencer", "Automation Kernel", "Servo Array", "Kinetic Clock"
        )
        return names.mapIndexed { i, title ->
            CardSeedSpec(title, "Drives automated mechanical pulses across connected physics bodies.", CardRarity.entries[i % 5], CardEffectModule.LOGIC_AUTOMATION, CardEffectParams(energyPulse = 1.2f + (i % 5) * 0.4f), preview = "Automation Pulse")
        }
    }

    private fun experimentalSpecs(): List<CardSeedSpec> {
        val names = listOf(
            "Paradox Pendulum", "Schrodinger Crate", "Impossible Stairs", "Negative Mass", "Tachyon Slip",
            "Quantum Bounce", "Inverted Friction", "Hyperbolic Wind", "Dream Logic", "Entropy Reversal",
            "Surreal Horizon", "Zero-Sum Collision", "Mirror Gravity", "Phase Paradox", "Phantom Mass",
            "Recursive Echo", "Chaos Attractor", "Non-Local Pull", "Infinite Spring", "Time Mirror",
            "Void Float", "Prism Fracture", "Liquid Sky", "Crystal Resonance", "Gravity Mosaic",
            "Warp Turbulence", "Meta-Material", "Cosmic Drift", "Quantum Tunnel", "Spectral Mass",
            "Unbound Velocity", "Null Inertia", "Singularity Dance", "Astral Tide", "Reality Shear",
            "Fractal Gravity", "Superposition", "Event Horizon", "Hyper-Elasticity", "Strange Attractor",
            "Aether Paradox", "Luminous Void", "Dimensional Soup", "Chrono-Magnet", "Entropy Surge",
            "Impossible Cube", "Zenith Drift", "Cosmic Glitch", "Omega Resonance", "ALTER Singularity"
        )
        return names.mapIndexed { i, title ->
            when (i % 5) {
                0 -> CardSeedSpec(title, "Combines inverted gravity with experimental space folding.", CardRarity.EXPERIMENTAL, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.45f, gravityDirY = if (i % 2 == 0) 1f else -1f, gravityDirX = 0.35f), preview = "Paradox Gravity")
                1 -> CardSeedSpec(title, "Folds local spatial dimensions and alters visual projection.", CardRarity.EXPERIMENTAL, CardEffectModule.DIMENSION_FOLD, CardEffectParams(dimensionFold = 0.65f + (i % 3) * 0.1f), preview = "Dimension Fold")
                2 -> CardSeedSpec(title, "Injects super-elastic bounce beyond standard restitution bounds.", CardRarity.EXPERIMENTAL, CardEffectModule.RESTITUTION_BOUNCE, CardEffectParams(bounceMultiplier = 2.05f), preview = "Hyper Bounce")
                3 -> CardSeedSpec(title, "Spawns an experimental Aether Monolith anomaly.", CardRarity.EXPERIMENTAL, CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = BodyShape.MONOLITH, spawnMaterial = MaterialKind.CORRUPT_MATTER), preview = "Anomaly Monolith")
                else -> CardSeedSpec(title, "Triggers chaotic magnetic-corruption storm harmonics.", CardRarity.EXPERIMENTAL, CardEffectModule.CORRUPTION_SPREAD, CardEffectParams(corruptionRate = 0.65f, weatherMode = WeatherMode.SOLAR_AURORA), preview = "Cosmic Anomaly")
            }
        }
    }
}
