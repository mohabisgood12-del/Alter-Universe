package com.example.alter.engine.cards

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.WeatherMode

internal data class CardSeedSpec(
    val name: String,
    val description: String,
    val rarity: CardRarity,
    val module: CardEffectModule,
    val params: CardEffectParams,
    val scope: CardScope = CardScope.REGION,
    val durationSec: Int = 90,
    val stacking: StackingBehavior = StackingBehavior.REPLACE,
    val conflictGroup: String = module.name,
    val preview: String
)

internal fun buildCategoryCards(
    category: CardCategory,
    startNumber: Int,
    specs: List<CardSeedSpec>
): List<RealityCard> {
    require(specs.size == 50) { "Category ${category.name} must have exactly 50 cards, got ${specs.size}" }
    return specs.mapIndexed { idx, s ->
        val num = startNumber + idx
        RealityCard(
            id = "rc_%03d".format(num),
            number = num,
            name = s.name,
            description = s.description,
            category = category,
            rarity = s.rarity,
            module = s.module,
            params = s.params,
            scope = s.scope,
            durationSeconds = s.durationSec,
            stacking = s.stacking,
            conflictGroup = s.conflictGroup,
            requiresRegionPermission = s.scope == CardScope.WORLD,
            isReversible = true,
            multiplayerValidated = true,
            previewSummary = s.preview
        )
    }
}

internal object CardSeedsPart1 {

    fun load(): List<RealityCard> = buildList {
        addAll(buildCategoryCards(CardCategory.GRAVITY_AND_MOVEMENT, 1, gravitySpecs()))
        addAll(buildCategoryCards(CardCategory.TIME_AND_MOTION, 51, timeSpecs()))
        addAll(buildCategoryCards(CardCategory.MATERIALS_AND_MATTER, 101, materialSpecs()))
        addAll(buildCategoryCards(CardCategory.WEATHER_AND_CLIMATE, 151, weatherSpecs()))
        addAll(buildCategoryCards(CardCategory.ENERGY_AND_ELECTRICITY, 201, energySpecs()))
    }

    private fun gravitySpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Low Gravity", "Reduces vertical gravity to 28% of Earth standard for soaring leaps.", CardRarity.COMMON, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.28f), preview = "Gravity x0.28"),
            CardSeedSpec("Gravity Flip", "Inverts local gravity upward so objects and avatars rise skyward.", CardRarity.RARE, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.72f, gravityDirY = 1f), preview = "Inverted Gravity (+Y)"),
            CardSeedSpec("Zero Gravity", "Suspends downward pull almost completely for orbital drifting.", CardRarity.EPIC, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.02f), preview = "0.02G Suspension"),
            CardSeedSpec("Reverse Gravity", "Applies strong upward acceleration across all dynamic structures.", CardRarity.EPIC, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 1.0f, gravityDirY = 1f), preview = "Full Reverse Gravity"),
            CardSeedSpec("Gravity Well", "Generates an attractive singularity pulling nearby dynamic bodies inward.", CardRarity.LEGENDARY, CardEffectModule.GRAVITY_WELL, CardEffectParams(wellStrength = 4.2f), preview = "Singularity Pull +4.2"),
            CardSeedSpec("Lunar Tread", "Calibrates physics to 0.16G lunar surface conditions.", CardRarity.COMMON, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.16f), preview = "0.16G Lunar Field"),
            CardSeedSpec("High-G Crush", "Doubles downward acceleration, testing structural load limits.", CardRarity.UNCOMMON, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 2.1f), preview = "2.1G Heavy Load"),
            CardSeedSpec("Lateral East Drift", "Tilts the gravity vector sideways toward the eastern horizon.", CardRarity.RARE, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.7f, gravityDirX = 0.6f, gravityDirY = -0.8f), preview = "Angled Pull (+X)"),
            CardSeedSpec("Lateral West Drift", "Tilts the gravity vector sideways toward the obsidian vaults.", CardRarity.RARE, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.7f, gravityDirX = -0.6f, gravityDirY = -0.8f), preview = "Angled Pull (-X)"),
            CardSeedSpec("Northern Shear", "Pulls dynamic bodies diagonally toward the northern spire.", CardRarity.RARE, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.75f, gravityDirY = -0.82f, gravityDirZ = -0.57f), preview = "Diagonal Pull (-Z)")
        )
        val names = listOf(
            "Southern Shear", "Featherfall Veil", "Orbital Sling", "Centrifugal Rim", "Zenith Suspension",
            "Sinkhole Pull", "Anti-Mass Pulse", "Skyward Geyser", "Freefall Glide", "Hyper-Inertia",
            "Ballistic Arc", "Horizon Tilt", "Vortex Spiral", "Compression Plunge", "Weightless Drift",
            "Radial Repulsor", "Parabolic Vault", "Sub-Orbit Hover", "Shock-Drop Slam", "Gyroscopic Lock",
            "Downward Surge", "Kinetic Siphon", "Tethered Fall", "Micro-Orbit Ring", "Apex Stall",
            "Perpetual Rise", "Planetary Feather", "Titan Anchor", "Slipstream Draft", "Aether Float",
            "Canyon Updraft", "Vector Rebound", "Buoyant Lift", "Pendulum Bias", "Kinetic Trampoline",
            "Momentum Lock", "Inertia Dampener", "Tectonic Drag", "Tidal Sway", "Step-Lift Pulse"
        )
        val generated = names.mapIndexed { i, title ->
            val mode = i % 4
            when (mode) {
                0 -> CardSeedSpec(title, "Modulates regional gravitational pull to ${(0.18f + (i % 7) * 0.14f)}G.", CardRarity.entries[i % 5], CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.18f + (i % 7) * 0.14f), preview = "Gravity ${(0.18f + (i % 7) * 0.14f)}G")
                1 -> CardSeedSpec(title, "Creates a localized gravity well or repulsor pulse of strength ${(i % 5) + 1.2f}.", CardRarity.entries[(i + 1) % 5], CardEffectModule.GRAVITY_WELL, CardEffectParams(wellStrength = if (i % 2 == 0) (i % 4) + 1.5f else -((i % 4) + 1.2f)), preview = "Well Force ${(i % 4) + 1.5f}")
                2 -> CardSeedSpec(title, "Tilts gravitational vectors across X/Z axes for oblique movement.", CardRarity.UNCOMMON, CardEffectModule.GRAVITY_VECTOR, CardEffectParams(gravityMultiplier = 0.85f, gravityDirX = ((i % 3) - 1) * 0.35f, gravityDirY = -0.9f, gravityDirZ = (((i + 1) % 3) - 1) * 0.35f), preview = "Oblique Vector")
                else -> CardSeedSpec(title, "Applies upward buoyancy lift and gentle drift currents.", CardRarity.RARE, CardEffectModule.WIND_FLOW, CardEffectParams(windX = ((i % 5) - 2) * 1.4f, windZ = (((i + 2) % 5) - 2) * 1.3f), preview = "Drift Wind")
            }
        }
        return core + generated
    }

    private fun timeSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Time Freeze", "Halts dynamic physics bodies mid-air while letting architects walk freely.", CardRarity.LEGENDARY, CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = 0f, freezeTime = true), preview = "Freeze Dynamic Time"),
            CardSeedSpec("Slow Motion", "Dilates physical simulation speed to 25% for cinematic precision.", CardRarity.RARE, CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = 0.25f), preview = "0.25x Bullet Time"),
            CardSeedSpec("Hyper-Chrono", "Accelerates physics time to 2.2x normal rate for rapid contraption testing.", CardRarity.EPIC, CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = 2.2f), preview = "2.2x Fast Forward"),
            CardSeedSpec("Bullet Stasis", "Slows rigid-body collisions to 12% speed for careful mid-air inspection.", CardRarity.RARE, CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = 0.12f), preview = "0.12x Ultra-Slow"),
            CardSeedSpec("Elastic Time", "Applies alternating rhythmic velocity bursts via 1.6x simulation speed.", CardRarity.UNCOMMON, CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = 1.6f), preview = "1.6x Time Surge")
        )
        val names = listOf(
            "Chrono Drift", "Temporal Whisper", "Epoch Lag", "Momentary Pause", "Swift Cadence",
            "Pendulum Tempo", "Clockwork Surge", "Second Windup", "Hourglass Tilt", "Quartz Tick",
            "Aeon Drag", "Split-Second", "Dilation Bubble", "Pulse Step", "Lag Field",
            "Overclocked World", "Strobe Motion", "Viscous Seconds", "Frame Skip", "Relativistic Jog",
            "Phase Cadence", "Steady Metronome", "Syncopated Drop", "Fast-Track Build", "Sub-Second Echo",
            "Frozen Ripple", "Chronos Amber", "Time Shear", "Accelerated Decay", "Kinetic Snap",
            "Dawn Slowness", "Dusk Tempo", "Zero-Tick Lock", "Turbo Simulation", "Half-Beat",
            "Triple Cadence", "Quiet Interval", "Shattered Clock", "Chrono Anchor", "Instant Settle",
            "Drifting Minute", "Horizon Clock", "Quantum Delay", "Rapid Trajectory", "Static Moment"
        )
        return core + names.mapIndexed { i, title ->
            val scale = when {
                i % 9 == 0 -> 0.15f + (i % 3) * 0.1f
                i % 2 == 0 -> 0.4f + (i % 5) * 0.12f
                else -> 1.25f + (i % 6) * 0.25f
            }
            CardSeedSpec(title, "Modulates simulation time cadence to ${"%.2f".format(scale)}x speed.", CardRarity.entries[i % 5], CardEffectModule.TIME_DILATION, CardEffectParams(timeScale = scale), preview = "${"%.2f".format(scale)}x Time Scale")
        }
    }

    private fun materialSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Infinite Bounce", "Maximizes surface restitution so dynamic objects rebound continuously.", CardRarity.EPIC, CardEffectModule.RESTITUTION_BOUNCE, CardEffectParams(bounceMultiplier = 1.95f), preview = "1.95x Restitution"),
            CardSeedSpec("Anti-Friction", "Reduces surface friction to 4%, turning terrain into a glacial slide.", CardRarity.RARE, CardEffectModule.FRICTION_SURFACE, CardEffectParams(frictionMultiplier = 0.04f), preview = "0.04x Ice Friction"),
            CardSeedSpec("Elastic Structures", "Converts terrain and block impacts into springy elastomeric rebounds.", CardRarity.RARE, CardEffectModule.RESTITUTION_BOUNCE, CardEffectParams(bounceMultiplier = 1.65f), preview = "1.65x Elasticity"),
            CardSeedSpec("Liquid Ground", "Fluidizes surface terrain so buoyant objects float and bob across ground.", CardRarity.EPIC, CardEffectModule.BUOYANCY_FLUID, CardEffectParams(liquidGround = 1f, waterLevelDelta = 0.5f), preview = "Fluidized Terrain"),
            CardSeedSpec("Material Mutation", "Transmutes active dynamic bodies into magnetized ferro-alloy.", CardRarity.RARE, CardEffectModule.MATERIAL_MUTATION, CardEffectParams(mutateMaterial = MaterialKind.FERRO_METAL), preview = "Transmute -> Ferro"),
            CardSeedSpec("Crystal Growth", "Spawns resonant Aether Crystal spires directly into the region.", CardRarity.UNCOMMON, CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = BodyShape.CRYSTAL, spawnMaterial = MaterialKind.AETHER_CRYSTAL), preview = "Spawn Crystal Spire")
        )
        val names = listOf(
            "Obsidian Forge", "Titanium Plating", "Elastomer Coat", "Timber Float", "Glacial Sheath",
            "Ferro Saturation", "Solar Gilding", "Sponge Impact", "High-Grip Tread", "Velvet Dampening",
            "Super-Slide Oil", "Rubberized Core", "Quartz Lattice", "Basalt Slab", "Buoyancy Surge",
            "Deep Tide Rise", "Submerged Lift", "Dead-Stop Clay", "Bouncy Castle", "Friction Lock",
            "Ceramic Shell", "Graphite Slick", "Pumice Lightness", "Mercury Weight", "Amber Resin",
            "Glass Fracture", "Crystalline Sheen", "Alloy Temper", "Foam Cushion", "Teflon Aura",
            "Magnetic Dust", "Cobalt Coating", "Prism Hardening", "Silt Sink", "Coral Reefing",
            "Granite Mass", "Spring Turf", "Mirrored Ice", "Sticky Tar", "Aerogel Density",
            "Tungsten Core", "Nickel Plate", "Silica Surge", "Basalt Pillars"
        )
        return core + names.mapIndexed { i, title ->
            when (i % 5) {
                0 -> CardSeedSpec(title, "Modifies global restitution to ${(0.35f + (i % 7) * 0.22f)}x.", CardRarity.entries[i % 5], CardEffectModule.RESTITUTION_BOUNCE, CardEffectParams(bounceMultiplier = 0.35f + (i % 7) * 0.22f), preview = "Bounce x${"%.2f".format(0.35f + (i % 7) * 0.22f)}")
                1 -> CardSeedSpec(title, "Adjusts contact friction coefficient to ${(0.08f + (i % 6) * 0.3f)}x.", CardRarity.entries[i % 5], CardEffectModule.FRICTION_SURFACE, CardEffectParams(frictionMultiplier = 0.08f + (i % 6) * 0.3f), preview = "Friction x${"%.2f".format(0.08f + (i % 6) * 0.3f)}")
                2 -> CardSeedSpec(title, "Transmutes dynamic bodies into ${MaterialKind.entries[i % MaterialKind.entries.size].name}.", CardRarity.RARE, CardEffectModule.MATERIAL_MUTATION, CardEffectParams(mutateMaterial = MaterialKind.entries[i % MaterialKind.entries.size]), preview = "Mutate Material")
                3 -> CardSeedSpec(title, "Raises fluid buoyancy plane by ${(0.6f + (i % 5) * 0.7f)}m.", CardRarity.UNCOMMON, CardEffectModule.BUOYANCY_FLUID, CardEffectParams(waterLevelDelta = 0.6f + (i % 5) * 0.7f), preview = "Tide +${0.6f + (i % 5) * 0.7f}m")
                else -> CardSeedSpec(title, "Materializes a physical ${BodyShape.entries[i % BodyShape.entries.size].name.lowercase()} node.", CardRarity.COMMON, CardEffectModule.OBJECT_SPAWN, CardEffectParams(spawnShape = BodyShape.entries[i % BodyShape.entries.size], spawnMaterial = MaterialKind.entries[i % MaterialKind.entries.size]), preview = "Spawn Body")
            }
        }
    }

    private fun weatherSpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Endless Rain", "Triggers continuous atmospheric rainfall and raises ambient water levels.", CardRarity.UNCOMMON, CardEffectModule.WEATHER_CLIMATE, CardEffectParams(weatherMode = WeatherMode.ENDLESS_RAIN, waterLevelDelta = 1.2f), preview = "Endless Rain + Tide"),
            CardSeedSpec("Eternal Night", "Dims sky illumination into deep cosmic twilight.", CardRarity.RARE, CardEffectModule.LIGHT_MODULATION, CardEffectParams(lightAbsorption = 0.62f, weatherMode = WeatherMode.ETERNAL_NIGHT), preview = "62% Night Veil"),
            CardSeedSpec("Toxic Fog", "Blankets the horizon in dense emerald haze with swirling wind currents.", CardRarity.RARE, CardEffectModule.WEATHER_CLIMATE, CardEffectParams(weatherMode = WeatherMode.TOXIC_FOG, windX = 2.4f), preview = "Toxic Fog + Gale"),
            CardSeedSpec("Solar Aurora", "Ignites golden atmospheric aurora ribbons across the upper skybox.", CardRarity.EPIC, CardEffectModule.WEATHER_CLIMATE, CardEffectParams(weatherMode = WeatherMode.SOLAR_AURORA), preview = "Solar Aurora Sky"),
            CardSeedSpec("Tradewind Gale", "Drives powerful directional crosswinds across lightweight bodies.", CardRarity.COMMON, CardEffectModule.WIND_FLOW, CardEffectParams(windX = 7.5f, windZ = -2.2f), preview = "7.5 m/s Gale")
        )
        val names = listOf(
            "Monsoon Front", "Zephyr Breeze", "Cyclone Draft", "Mist Curtain", "Twilight Squall",
            "Dry Chinook", "Polar Gust", "Sirocco Surge", "Thunderhead Veil", "Cloudburst Tide",
            "Crosswind Shear", "Calm Doldrums", "Jetstream Dip", "Barometric Drop", "Stratosphere Chill",
            "Gale Force Nine", "Vortex Gust", "Rain-Slick Basin", "Drizzle Canopy", "Tempest Ring",
            "Thermal Updraft", "Katabatic Wind", "Sea Breeze", "Canyon Draft", "Dust Devil",
            "Amber Haze", "Frost Mist", "Ionized Front", "Twilight Drizzle", "Maelstrom Edge",
            "Cloud Floor", "Dew Saturation", "Gusting Squall", "Whirlwind Core", "Horizon Mist",
            "Atmospheric Ebb", "Steady Tailwind", "Headwind Wall", "Storm Surge", "Aurora Drift",
            "Starlight Clear", "Humid Canopy", "Boreal Chill", "Tropic Monsoon", "Void Breeze"
        )
        return core + names.mapIndexed { i, title ->
            if (i % 3 == 0) {
                val wm = WeatherMode.entries[i % WeatherMode.entries.size]
                CardSeedSpec(title, "Shifts climate engine into ${wm.name.lowercase().replace('_', ' ')} state.", CardRarity.entries[i % 5], CardEffectModule.WEATHER_CLIMATE, CardEffectParams(weatherMode = wm), preview = wm.name)
            } else {
                val wx = (((i % 7) - 3) * 2.1f)
                val wz = ((((i + 2) % 7) - 3) * 1.9f)
                CardSeedSpec(title, "Generates sustained directional airflow ($wx, $wz) m/s.", CardRarity.entries[i % 4], CardEffectModule.WIND_FLOW, CardEffectParams(windX = wx, windZ = wz), preview = "Wind (${wx.toInt()}, ${wz.toInt()})")
            }
        }
    }

    private fun energySpecs(): List<CardSeedSpec> {
        val core = listOf(
            CardSeedSpec("Energy Conversion", "Converts kinetic potential into radial electromagnetic discharge pulses.", CardRarity.EPIC, CardEffectModule.ENERGY_CONVERSION, CardEffectParams(energyPulse = 3.2f), preview = "Radial Energy Pulse"),
            CardSeedSpec("Arc Capacitor", "Releases a high-voltage upward shockwave beneath dynamic objects.", CardRarity.RARE, CardEffectModule.ENERGY_CONVERSION, CardEffectParams(energyPulse = 2.4f), preview = "2.4x Arc Pulse"),
            CardSeedSpec("Solar Flare Surge", "Supercharges world nodes with golden photonic momentum.", CardRarity.LEGENDARY, CardEffectModule.ENERGY_CONVERSION, CardEffectParams(energyPulse = 4.5f), preview = "4.5x Solar Surge")
        )
        val names = listOf(
            "Plasma Spark", "Volt Cascade", "Dynamo Spin", "Static Discharge", "Tesla Coil",
            "Ion Thruster", "Fusion Tap", "Photon Boost", "Ampere Surge", "Wattage Spike",
            "Capacitor Pop", "Lightning Rod", "Corona Arc", "Dielectric Snap", "Current Loop",
            "Flux Conduit", "Overload Wave", "Kinetic Battery", "Power Relay", "Spark Gap",
            "Pulse Transformer", "Reactor Hum", "Surge Protector", "Circuit Burst", "Electron Tide",
            "Charge Transfer", "Ball Lightning", "Aether Dynamo", "Solar Battery", "Spark Cascade",
            "Inductor Kick", "Grid Spike", "High-Tension Arc", "Plasma Halo", "Voltage Rail",
            "Ion Wind", "Thermal Spark", "Beacon Pulse", "Core Ignition", "Zero-Point Tap",
            "Resonance Charge", "Static Halo", "Flux Burst", "Quantum Volt", "Dynamo Pulse",
            "Aether Surge", "Capacitive Lift"
        )
        return core + names.mapIndexed { i, title ->
            val pulse = 1.2f + (i % 8) * 0.45f
            CardSeedSpec(title, "Injects ${"%.1f".format(pulse)} GW kinetic energy impulse into nearby objects.", CardRarity.entries[i % 5], CardEffectModule.ENERGY_CONVERSION, CardEffectParams(energyPulse = pulse), preview = "Pulse +${"%.1f".format(pulse)}")
        }
    }
}
