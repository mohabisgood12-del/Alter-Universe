package com.example.alter.engine.cards

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.WeatherMode

internal object CardSeedsPart2 {

    fun load(): List<RealityCard> = buildList {
        addAll(buildCategoryCards(CardCategory.MAGNETISM_AND_FORCES, 251, magnetismSpecs()))
        addAll(buildCategoryCards(CardCategory.SPACE_AND_DIMENSIONS, 301, spaceSpecs()))
        addAll(buildCategoryCards(CardCategory.BIOLOGY_AND_ECOSYSTEMS, 351, biologySpecs()))
        addAll(buildCategoryCards(CardCategory.CORRUPTION_AND_GLITCHES, 401, corruptionSpecs()))
        addAll(buildCategoryCards(CardCategory.CONSTRUCTION_AND_DESTRUCTION, 451, constructionSpecs()))
    }

    private fun magnetismSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Magnetic Storm", "Unleashes a violent electromagnetic vortex attracting all ferro bodies.", CardRarity.EPIC, CardEffectModule.MAGNETIC_FORCE, CardEffectParams(magneticStrength = 6.2f, weatherMode = WeatherMode.MAGNETIC_STORM), preview = "Ferro Pull +6.2"),
            CardSeedSpec("Object Attraction", "Draws charged and metallic structures steadily toward the focal anchor.", CardRarity.RARE, CardEffectModule.MAGNETIC_FORCE, CardEffectParams(magneticStrength = 3.4f), preview = "Attract +3.4"),
            CardSeedSpec("Magnetic Repulsion", "Pushes ferro-metallic structures outward in a defensive force dome.", CardRarity.RARE, CardEffectModule.MAGNETIC_FORCE, CardEffectParams(magneticStrength = -4.5f), preview = "Repel -4.5")
        )
        val names = listOf(
            "Polar Inversion", "Ferro Orbit", "Gauss Ring", "Lorentz Drift", "Lodestone Core",
            "Dipole Snap", "Solenoid Pull", "Compass Spin", "Ferrite Tether", "Maglev Cushion",
            "Flux Barrier", "Eddy Brake", "Iron Halo", "Cobalt Pull", "Repulsor Shield",
            "Attraction Beam", "Tesla Vortex", "Dynamo Tether", "Polarity Flip", "Magnetosphere",
            "Induction Sling", "Neodymium Grip", "Flux Anchor", "Charged Horizon", "Vector Clamp",
            "Orbital Magnet", "Steel Shepherd", "Force Cone", "Radial Push", "Tidal Magnet",
            "Core Alignment", "Pulse Repulsor", "Magnetic Bridge", "Iron Cyclone", "Field Harmonics",
            "Bipolar Drift", "Ferrous Rain", "Gauss Cannon", "Coil Suspension", "Shield Bubble",
            "Force Lattice", "Shock Repulsion", "Lodestone Well", "Mag-Rail Glide", "Flux Wave",
            "Polar Pulse", "Magnet Lock"
        )
        return core + names.mapIndexed { i, title ->
            val str = if (i % 3 == 0) -(1.5f + (i % 5) * 1.1f) else (1.5f + (i % 6) * 0.9f)
            CardSeedSpec(title, "Establishes a regional magnetic force field of ${"%.1f".format(str)} Tesla.", CardRarity.entries[i % 5], CardEffectModule.MAGNETIC_FORCE, CardEffectParams(magneticStrength = str), preview = "Mag ${"%.1f".format(str)}T")
        }
    }

    private fun spaceSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Dimension Fold", "Compresses spatial coordinates, creating surreal parallax distortion.", CardRarity.LEGENDARY, CardEffectModule.DIMENSION_FOLD, CardEffectParams(dimensionFold = 0.85f), preview = "85% Space Fold"),
            CardSeedSpec("Phase Shift", "Allows dynamic objects to pass harmlessly through solid terrain layers.", CardRarity.EPIC, CardEffectModule.PHASE_SHIFT, CardEffectParams(phaseShift = true), preview = "Phase Permeability"),
            CardSeedSpec("Invisible Walls", "Deploys semi-permeable spatial boundary barriers around the region.", CardRarity.RARE, CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = BodyShape.MONOLITH, spawnMaterial = MaterialKind.ICE_GLASS), preview = "Spatial Barrier")
        )
        val names = listOf(
            "Tesseract Mirror", "Hyperplane", "Euclidean Twist", "Void Pocket", "Folded Horizon",
            "Spatial Anchor", "Quantum Corridor", "Parallax Shift", "Rift Seam", "Null Boundary",
            "Planar Bleed", "Pocket Vacuum", "Klein Loop", "Mobius Strip", "Depth Warp",
            "Boundary Blur", "Ghost Geometry", "Spectral Tunnel", "Phase Veil", "Mirror Axis",
            "Space Compression", "Horizon Expansion", "Subspace Bridge", "Astral Grid", "Vector Warp",
            "Folded Sky", "Prism Space", "Void Lens", "Spatial Echo", "Chamber Fold",
            "Metric Drift", "Non-Euclidean Arc", "Rift Aperture", "Null Plane", "Horizon Pinch",
            "Continuum Knot", "Ether Border", "Dimensional Hinge", "Edge Fold", "Ghost Corridor",
            "Pocket Orbit", "Warp Lattice", "Phase Door", "Planar Prism", "Space Tether",
            "Apex Fold", "Singularity Seam"
        )
        return core + names.mapIndexed { i, title ->
            when (i % 3) {
                0 -> CardSeedSpec(title, "Warps spatial projection metrics by ${((i % 5) + 2) * 15}%.", CardRarity.entries[(i + 2) % 6], CardEffectModule.DIMENSION_FOLD, CardEffectParams(dimensionFold = ((i % 5) + 2) * 0.15f), preview = "Space Fold ${((i % 5) + 2) * 15}%")
                1 -> CardSeedSpec(title, "Toggles dimensional phase permeability on moving bodies.", CardRarity.EPIC, CardEffectModule.PHASE_SHIFT, CardEffectParams(phaseShift = i % 2 == 0), preview = "Phase ${if (i % 2 == 0) "ON" else "OFF"}")
                else -> CardSeedSpec(title, "Anchors a spatial boundary prism into the current sector.", CardRarity.RARE, CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = BodyShape.PRISM, spawnMaterial = MaterialKind.AETHER_CRYSTAL), preview = "Spatial Prism")
            }
        }
    }

    private fun biologySpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Ecosystem Mutation", "Accelerates organic flora growth and shifts biome energy balance.", CardRarity.EPIC, CardEffectModule.ECOSYSTEM_GROWTH, CardEffectParams(ecosystemGrowthRate = 2.8f), preview = "2.8x Bio-Growth")
        )
        val names = listOf(
            "Spore Bloom", "Canopy Surge", "Mycelium Web", "Verdant Pulse", "Pollen Drift",
            "Root Anchor", "Symbiosis Aura", "Coral Spire", "Algae Glow", "Photosynthesis Surge",
            "Moss Carpet", "Seedling Burst", "Vine Lattice", "Bioluminescent Tide", "Flora Crown",
            "Habitat Seed", "Trophic Cascade", "Forest Awakening", "Nectar Rain", "Fern Unfurl",
            "Lichen Coat", "Kelp Sway", "Orchid Lattice", "Timber Sprout", "Amber Sap",
            "Bio-Prism", "Biome Bloom", "Wildflower Drift", "Root Bridge", "Canopy Shade",
            "Pollen Vortex", "Spore Lantern", "Grove Pulse", "Evolved Foliage", "Seed Pod",
            "Living Pillar", "Verdant Halo", "Swamp Mist", "Reed Chorus", "Mangrove Arch",
            "Tundra Moss", "Desert Succulent", "Aether Lotus", "Bio-Resonance", "Greenhouse Dome",
            "Nutrient Surge", "Chlorophyll Boost", "Flora Awakening", "Eden Spark"
        )
        return core + names.mapIndexed { i, title ->
            val rate = 1.2f + (i % 7) * 0.35f
            CardSeedSpec(title, "Amplifies biome flora & habitat regeneration by ${"%.2f".format(rate)}x.", CardRarity.entries[i % 5], CardEffectModule.ECOSYSTEM_GROWTH, CardEffectParams(ecosystemGrowthRate = rate), preview = "Bio x${"%.2f".format(rate)}")
        }
    }

    private fun corruptionSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("World Corruption", "Introduces unstable glitch anomalies and corrupted violet terrain haze.", CardRarity.EXPERIMENTAL, CardEffectModule.CORRUPTION_SPREAD, CardEffectParams(corruptionRate = 0.78f, weatherMode = WeatherMode.CORRUPTION_SPORE), preview = "78% Glitch Field")
        )
        val names = listOf(
            "Pixel Fracture", "Data Leak", "Entropy Bloom", "Null Pointer", "Buffer Overflow",
            "Glitch Cascade", "Hex Scrambler", "Static Bleed", "Memory Rot", "Vector Tear",
            "Checksum Drift", "Broken Mesh", "Artifact Swarm", "Bitwise Storm", "Desync Wave",
            "Corruption Seed", "Phantom Vertex", "Void Static", "Packet Jitter", "Signal Decay",
            "Corrupt Lattice", "Parity Error", "Overflow Spire", "Fragmented Sky", "Ghost Frame",
            "Jitter Field", "Z-Fight Flare", "Anomalous Core", "Entropy Tide", "Broken Horizon",
            "Null Bloom", "Glitch Spores", "Shadow Artifacts", "Syntax Storm", "Warp Glitch",
            "Code Bleed", "Inverted Normal", "Corrupt Crystal", "Fault Line", "Binary Fog",
            "Static Rift", "Unstable Seed", "Decay Halo", "Fracture Loop", "Packet Echo",
            "Void Noise", "Glitch Beacon", "Entropy Spike", "Chaos Patch"
        )
        return core + names.mapIndexed { i, title ->
            val rate = (0.18f + (i % 8) * 0.1f).coerceAtMost(0.95f)
            CardSeedSpec(title, "Infuses ${(rate * 100).toInt()}% reality corruption distortion across the sector.", CardRarity.EXPERIMENTAL, CardEffectModule.CORRUPTION_SPREAD, CardEffectParams(corruptionRate = rate, weatherMode = if (i % 3 == 0) WeatherMode.CORRUPTION_SPORE else null), preview = "Glitch ${(rate * 100).toInt()}%")
        }
    }

    private fun constructionSpecs(): List<CardSeedSpec> {
        val names = listOf(
            "Instant Skybridge", "Monolith Pillar", "Launch Ramp", "Obsidian Bastion", "Titanium Tower",
            "Crystal Arch", "Timber Deck", "Solar Beacon", "Portal Pier", "Fortress Wall",
            "Pendulum Frame", "Catapult Cradle", "Watchtower Node", "Observation Pad", "Suspension Span",
            "Docking Platform", "Citadel Buttress", "Glass Walkway", "Ferro Girder", "Aether Altar",
            "Stepped Pyramid", "Kinetic Bumper", "Bunker Block", "Landing Beacon", "Archway Gate",
            "Cantilever Beam", "Scaffold Cube", "Vaulted Roof", "Barrier Slab", "Pylon Array",
            "Bridge Truss", "Shatter Wall", "Fracture Cube", "Detonation Block", "Breakable Glass",
            "Brittle Pillar", "Quake Column", "Demolition Slab", "Crumble Arch", "Stress Beam",
            "Anchor Pedestal", "Modular Pod", "Relay Mast", "Causeway Segment", "Plaza Tile",
            "Obelisk Spike", "Orbital Pad", "Bastion Corner", "Sanctuary Floor", "Skyline Spire"
        )
        return names.mapIndexed { i, title ->
            val shape = BodyShape.entries[i % BodyShape.entries.size]
            val mat = MaterialKind.entries[i % MaterialKind.entries.size]
            CardSeedSpec(title, "Constructs a physical ${mat.name.lowercase().replace('_', ' ')} ${shape.name.lowercase()} structure.", CardRarity.entries[i % 4], CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = shape, spawnMaterial = mat), preview = "Build ${shape.name}")
        }
    }
}
