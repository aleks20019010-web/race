package com.example.data

import androidx.compose.ui.graphics.Color

enum class ChassisType(
    val id: String,
    val displayName: String,
    val categoryLabel: String,
    val tagline: String,
    val unlockCost: Long,
    val mass: Float,
    val wheelBase: Float,
    val chassisWidth: Float,
    val chassisHeight: Float,
    val basePower: Float,
    val maxSpeedKmh: Float,
    val baseFuelSeconds: Float,
    val defaultPaintHex: String,
    val isSingleTrack: Boolean = false,
    val airLiftMaxRatio: Float = 0f,
    val maxLiftAltitudeMeters: Float = 0f
) {
    BUGGY(
        id = "buggy",
        displayName = "Dune Buggy",
        categoryLabel = "CAR",
        tagline = "Lightweight tubular frame for snappy air flips",
        unlockCost = 0L,
        mass = 0.88f,
        wheelBase = 1.95f,
        chassisWidth = 2.40f,
        chassisHeight = 0.85f,
        basePower = 18.4f,
        maxSpeedKmh = 94f,
        baseFuelSeconds = 38f,
        defaultPaintHex = "#FF6B1A"
    ),
    MOTO(
        id = "moto",
        displayName = "Dirt Bike",
        categoryLabel = "MOTO",
        tagline = "Nimble single-track motocross bike built for rapid flips",
        unlockCost = 1800L,
        mass = 0.64f,
        wheelBase = 1.64f,
        chassisWidth = 2.05f,
        chassisHeight = 0.72f,
        basePower = 20.5f,
        maxSpeedKmh = 112f,
        baseFuelSeconds = 36f,
        defaultPaintHex = "#00E5FF",
        isSingleTrack = true
    ),
    QUAD(
        id = "quad",
        displayName = "Trail ATV Quad",
        categoryLabel = "QUAD",
        tagline = "Wide 4-wheel ATV with punchy torque for steep hills",
        unlockCost = 3200L,
        mass = 0.78f,
        wheelBase = 1.72f,
        chassisWidth = 2.24f,
        chassisHeight = 0.80f,
        basePower = 22.0f,
        maxSpeedKmh = 102f,
        baseFuelSeconds = 40f,
        defaultPaintHex = "#1FE074"
    ),
    BAJA(
        id = "baja",
        displayName = "Baja Trophy",
        categoryLabel = "CAR",
        tagline = "Long-wheelbase desert racer built for rough jumps",
        unlockCost = 4500L,
        mass = 1.04f,
        wheelBase = 2.30f,
        chassisWidth = 2.70f,
        chassisHeight = 0.90f,
        basePower = 21.0f,
        maxSpeedKmh = 104f,
        baseFuelSeconds = 41f,
        defaultPaintHex = "#1FE074"
    ),
    BUS(
        id = "bus",
        displayName = "Expedition Bus",
        categoryLabel = "BUS",
        tagline = "Heavy long-body passenger bus with massive fuel tank",
        unlockCost = 6500L,
        mass = 1.82f,
        wheelBase = 3.05f,
        chassisWidth = 4.10f,
        chassisHeight = 1.38f,
        basePower = 27.6f,
        maxSpeedKmh = 92f,
        baseFuelSeconds = 54f,
        defaultPaintHex = "#FFC82C"
    ),
    MONSTER(
        id = "monster",
        displayName = "Monster Frame",
        categoryLabel = "CAR",
        tagline = "Heavy armored chassis with massive ground clearance",
        unlockCost = 10000L,
        mass = 1.26f,
        wheelBase = 2.18f,
        chassisWidth = 2.78f,
        chassisHeight = 1.06f,
        basePower = 24.8f,
        maxSpeedKmh = 98f,
        baseFuelSeconds = 37f,
        defaultPaintHex = "#FF3B5C"
    ),
    SUPERCAR(
        id = "supercar",
        displayName = "Hyper GT",
        categoryLabel = "CAR",
        tagline = "Low-slung twin-intake supercar with blistering top speed",
        unlockCost = 14000L,
        mass = 0.92f,
        wheelBase = 2.24f,
        chassisWidth = 2.84f,
        chassisHeight = 0.68f,
        basePower = 26.8f,
        maxSpeedKmh = 134f,
        baseFuelSeconds = 39f,
        defaultPaintHex = "#FF3B5C"
    ),
    RALLY(
        id = "rally",
        displayName = "Apex Rally",
        categoryLabel = "CAR",
        tagline = "Low-drag aero coupe engineered for blistering speed",
        unlockCost = 18000L,
        mass = 0.96f,
        wheelBase = 2.12f,
        chassisWidth = 2.68f,
        chassisHeight = 0.76f,
        basePower = 24.4f,
        maxSpeedKmh = 118f,
        baseFuelSeconds = 40f,
        defaultPaintHex = "#00E5FF"
    ),
    PLANE(
        id = "plane",
        displayName = "Stunt Biplane",
        categoryLabel = "PLANE",
        tagline = "Ground-bound racing biplane with soft jump glide",
        unlockCost = 20000L,
        mass = 1.06f,
        wheelBase = 2.22f,
        chassisWidth = 3.15f,
        chassisHeight = 0.96f,
        basePower = 24.5f,
        maxSpeedKmh = 122f,
        baseFuelSeconds = 45f,
        defaultPaintHex = "#FF6B1A",
        airLiftMaxRatio = 0.28f,
        maxLiftAltitudeMeters = 3.4f
    ),
    HELI(
        id = "heli",
        displayName = "Rescue Rotor",
        categoryLabel = "HELI",
        tagline = "Wheeled terrain helicopter with low-altitude rotor cushion",
        unlockCost = 24000L,
        mass = 1.16f,
        wheelBase = 2.26f,
        chassisWidth = 3.20f,
        chassisHeight = 1.24f,
        basePower = 25.4f,
        maxSpeedKmh = 114f,
        baseFuelSeconds = 48f,
        defaultPaintHex = "#A855F7",
        airLiftMaxRatio = 0.34f,
        maxLiftAltitudeMeters = 3.0f
    ),
    LUNAR(
        id = "lunar",
        displayName = "Lunar Crawler",
        categoryLabel = "ROVER",
        tagline = "Wide gyro-balanced space hull for mega airtime",
        unlockCost = 28000L,
        mass = 1.02f,
        wheelBase = 2.38f,
        chassisWidth = 2.75f,
        chassisHeight = 0.92f,
        basePower = 23.6f,
        maxSpeedKmh = 108f,
        baseFuelSeconds = 44f,
        defaultPaintHex = "#FFC82C"
    );

    companion object {
        fun fromId(id: String): ChassisType =
            entries.firstOrNull { it.id == id } ?: BUGGY
    }
}

enum class WheelType(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long,
    val radiusMeters: Float,
    val gripMultiplier: Float,
    val speedMultiplier: Float,
    val airAgilityMultiplier: Float
) {
    ALL_TERRAIN(
        id = "all_terrain",
        displayName = "All-Terrain",
        tagline = "Balanced grip and roll speed on any hill",
        unlockCost = 0L,
        radiusMeters = 0.43f,
        gripMultiplier = 1.04f,
        speedMultiplier = 1.00f,
        airAgilityMultiplier = 1.00f
    ),
    SLICK(
        id = "slick",
        displayName = "Sport Slicks",
        tagline = "+14% top speed on smooth runs, lighter grip",
        unlockCost = 1500L,
        radiusMeters = 0.37f,
        gripMultiplier = 0.90f,
        speedMultiplier = 1.14f,
        airAgilityMultiplier = 1.10f
    ),
    MONSTER_KNOBBY(
        id = "monster_knobby",
        displayName = "Monster Knobby",
        tagline = "Huge 0.62m treads crush bumps & steep climbs",
        unlockCost = 3600L,
        radiusMeters = 0.62f,
        gripMultiplier = 1.32f,
        speedMultiplier = 0.94f,
        airAgilityMultiplier = 0.88f
    ),
    ARCTIC_SPIKED(
        id = "arctic_spiked",
        displayName = "Arctic Spiked",
        tagline = "Steel studs deliver +42% traction on ice & dirt",
        unlockCost = 5200L,
        radiusMeters = 0.46f,
        gripMultiplier = 1.42f,
        speedMultiplier = 0.98f,
        airAgilityMultiplier = 0.96f
    ),
    GYRO_NEON(
        id = "gyro_neon",
        displayName = "Gyro Neon",
        tagline = "+18% grip and +15% faster mid-air flip spin",
        unlockCost = 7500L,
        radiusMeters = 0.50f,
        gripMultiplier = 1.18f,
        speedMultiplier = 1.07f,
        airAgilityMultiplier = 1.15f
    );

    companion object {
        fun fromId(id: String): WheelType =
            entries.firstOrNull { it.id == id } ?: ALL_TERRAIN
    }
}

enum class DriveMode(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long,
    val isAllWheelDrive: Boolean,
    val climbTorqueMultiplier: Float
) {
    RWD(
        id = "rwd",
        displayName = "RWD",
        tagline = "Rear-wheel drive: lively wheelies & lighter setup",
        unlockCost = 0L,
        isAllWheelDrive = false,
        climbTorqueMultiplier = 1.00f
    ),
    AWD(
        id = "awd",
        displayName = "4x4 AWD",
        tagline = "All-wheel drive: +26% steep hill climbing power",
        unlockCost = 2800L,
        isAllWheelDrive = true,
        climbTorqueMultiplier = 1.26f
    );

    companion object {
        fun fromId(id: String): DriveMode =
            entries.firstOrNull { it.id == id } ?: RWD
    }
}

enum class AeroModule(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long,
    val downforceScale: Float,
    val airControlBoost: Float,
    val rollProtection: Boolean
) {
    NONE(
        id = "none",
        displayName = "Clean Deck",
        tagline = "No extra aero drag or frame weight",
        unlockCost = 0L,
        downforceScale = 0f,
        airControlBoost = 1.0f,
        rollProtection = false
    ),
    REAR_WING(
        id = "rear_wing",
        displayName = "Aero Wing",
        tagline = "Adds high-speed downforce & crisp air flips",
        unlockCost = 1600L,
        downforceScale = 1.0f,
        airControlBoost = 1.16f,
        rollProtection = false
    ),
    ROLL_SHIELD(
        id = "roll_shield",
        displayName = "Roll Shield",
        tagline = "Reinforced roof cage resists light flip crashes",
        unlockCost = 2400L,
        downforceScale = 0.35f,
        airControlBoost = 1.04f,
        rollProtection = true
    );

    companion object {
        fun fromId(id: String): AeroModule =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class SuspensionKit(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long,
    val springScale: Float,
    val dampingScale: Float,
    val travelMeters: Float
) {
    STANDARD(
        id = "standard",
        displayName = "Stock Coil",
        tagline = "Balanced everyday spring travel",
        unlockCost = 0L,
        springScale = 1.0f,
        dampingScale = 1.0f,
        travelMeters = 0.44f
    ),
    LONG_TRAVEL(
        id = "long_travel",
        displayName = "Baja Long-Travel",
        tagline = "+28% travel & plush shock absorption on big drops",
        unlockCost = 2000L,
        springScale = 0.92f,
        dampingScale = 1.25f,
        travelMeters = 0.56f
    ),
    TRACK_STIFF(
        id = "track_stiff",
        displayName = "Track Sport",
        tagline = "+24% spring stiffness for crisp speed transfer",
        unlockCost = 2500L,
        springScale = 1.24f,
        dampingScale = 1.18f,
        travelMeters = 0.39f
    );

    companion object {
        fun fromId(id: String): SuspensionKit =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class BoostModule(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long,
    val torqueMultiplier: Float,
    val nitroMultiplier: Float
) {
    STOCK(
        id = "stock",
        displayName = "Stock Pipe",
        tagline = "Standard exhaust & fuel-efficient tuning",
        unlockCost = 0L,
        torqueMultiplier = 1.00f,
        nitroMultiplier = 1.00f
    ),
    TWIN_TURBO(
        id = "twin_turbo",
        displayName = "Twin Turbo",
        tagline = "+16% engine pull for steep hill climbs",
        unlockCost = 3000L,
        torqueMultiplier = 1.16f,
        nitroMultiplier = 1.08f
    ),
    NITRO_JET(
        id = "nitro_jet",
        displayName = "Nitro Jet",
        tagline = "+32% nitro thrust & faster boost recharge",
        unlockCost = 4000L,
        torqueMultiplier = 1.06f,
        nitroMultiplier = 1.32f
    );

    companion object {
        fun fromId(id: String): BoostModule =
            entries.firstOrNull { it.id == id } ?: STOCK
    }
}

enum class GadgetModule(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockCost: Long
) {
    NONE(
        id = "none",
        displayName = "Без гаджета",
        tagline = "Лёгкий кузов без дополнительного оборудования",
        unlockCost = 0L
    ),
    HEAVY_RAM(
        id = "heavy_ram",
        displayName = "Усиленный таран",
        tagline = "Ломает преграды без потери скорости и даёт +60 монет",
        unlockCost = 3400L
    ),
    THRUSTER_JUMP(
        id = "thruster_jump",
        displayName = "Реактивный прыжок",
        tagline = "Кнопка прыжка перелетает ямы, лужи и камни (кд 2.4с)",
        unlockCost = 4200L
    ),
    MAGNET_COIL(
        id = "magnet_coil",
        displayName = "Магнитная катушка",
        tagline = "Постоянно притягивает ближайшие монеты в радиусе 6м",
        unlockCost = 3800L
    ),
    REPAIR_DRONE(
        id = "repair_drone",
        displayName = "Дрон-ремонтник",
        tagline = "Автоматически чинит машину и даёт защиту от переворота",
        unlockCost = 5000L
    ),
    LOOT_DRONE(
        id = "loot_drone",
        displayName = "Дрон-сборщик",
        tagline = "Собирает монеты и канистры топлива в радиусе 12м",
        unlockCost = 4600L
    ),
    BOOST_DRONE(
        id = "boost_drone",
        displayName = "Дрон-форсаж",
        tagline = "Дает автоматический нитро-ускоритель при идеальном прыжке",
        unlockCost = 5400L
    );

    companion object {
        fun fromId(id: String): GadgetModule =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class BossSpec(
    val id: String,
    val name: String,
    val title: String,
    val trackType: TrackType,
    val targetMeters: Long,
    val rewardCoins: Long,
    val rewardXp: Long,
    val bossChassisId: String,
    val tauntText: String
)

object BossCampaignData {
    val bosses = listOf(
        BossSpec(
            id = "boss_1",
            name = "Генерал Ржавчина",
            title = "Властелин холмов",
            trackType = TrackType.COUNTRYSIDE,
            targetMeters = 2000L,
            rewardCoins = 3500L,
            rewardXp = 500L,
            bossChassisId = "bus",
            tauntText = "Мой броневик задавит тебя на первом же холме!"
        ),
        BossSpec(
            id = "boss_2",
            name = "Лесной Брат Вольф",
            title = "Призрак Трейла",
            trackType = TrackType.FOREST,
            targetMeters = 2500L,
            rewardCoins = 4200L,
            rewardXp = 700L,
            bossChassisId = "quad",
            tauntText = "В лесу без полного привода делать нечего!"
        ),
        BossSpec(
            id = "boss_3",
            name = "Барон Каньона",
            title = "Король Прыжков",
            trackType = TrackType.CANYON,
            targetMeters = 3000L,
            rewardCoins = 5500L,
            rewardXp = 950L,
            bossChassisId = "supercar",
            tauntText = "Попробуй перелети эту бездну на своей тачке!"
        ),
        BossSpec(
            id = "boss_4",
            name = "Титан Ледника",
            title = "Ледяной Шторм",
            trackType = TrackType.ARCTIC,
            targetMeters = 3500L,
            rewardCoins = 6800L,
            rewardXp = 1200L,
            bossChassisId = "monster",
            tauntText = "Здесь все скользят, а я хозяин холода!"
        ),
        BossSpec(
            id = "boss_5",
            name = "Магма Оверлорд",
            title = "Повелитель Кратера",
            trackType = TrackType.VOLCANO,
            targetMeters = 4000L,
            rewardCoins = 9000L,
            rewardXp = 1600L,
            bossChassisId = "lunar",
            tauntText = "В жерле вулкана ты сгоришь за секунду!"
        )
    )
}

enum class TrackType(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val unlockCost: Long,
    val summitDistanceMeters: Long,
    val gravity: Float,
    val gripMultiplier: Float,
    val skyTop: Color,
    val skyBottom: Color,
    val hillBack: Color,
    val hillFront: Color,
    val groundFill: Color,
    val groundCap: Color
) {
    COUNTRYSIDE(
        id = "countryside",
        displayName = "Countryside",
        subtitle = "10 km Marathon • Rolling emerald hills & sunny ramps",
        unlockCost = 0L,
        summitDistanceMeters = 10_000L,
        gravity = 9.8f,
        gripMultiplier = 1.0f,
        skyTop = Color(0xFF1A6DFF),
        skyBottom = Color(0xFF7FD8FF),
        hillBack = Color(0xFF3E8E7E),
        hillFront = Color(0xFF2D6A4F),
        groundFill = Color(0xFF5C3D2E),
        groundCap = Color(0xFF38B000)
    ),
    FOREST(
        id = "forest",
        displayName = "Alpine Forest",
        subtitle = "12 km Timber Trail • Steep pine ridges & log drops",
        unlockCost = 2500L,
        summitDistanceMeters = 12_000L,
        gravity = 9.8f,
        gripMultiplier = 0.96f,
        skyTop = Color(0xFF0E3B43),
        skyBottom = Color(0xFF4CA1AF),
        hillBack = Color(0xFF1E5128),
        hillFront = Color(0xFF14361C),
        groundFill = Color(0xFF4A3122),
        groundCap = Color(0xFF4E9F3D)
    ),
    CANYON(
        id = "canyon",
        displayName = "Red Canyon",
        subtitle = "15 km Desert Gorge • Sunset mesas & sky jumps",
        unlockCost = 5500L,
        summitDistanceMeters = 15_000L,
        gravity = 10.2f,
        gripMultiplier = 0.93f,
        skyTop = Color(0xFF4A1942),
        skyBottom = Color(0xFFFF8C42),
        hillBack = Color(0xFFA23E48),
        hillFront = Color(0xFF7A2E35),
        groundFill = Color(0xFF6B2D26),
        groundCap = Color(0xFFE06D3B)
    ),
    ARCTIC(
        id = "arctic",
        displayName = "Arctic Glacier",
        subtitle = "15 km Ice Ridge • Frozen climbs under aurora skies",
        unlockCost = 10500L,
        summitDistanceMeters = 15_000L,
        gravity = 9.8f,
        gripMultiplier = 0.78f,
        skyTop = Color(0xFF0A1428),
        skyBottom = Color(0xFF1B4965),
        hillBack = Color(0xFF2C6E91),
        hillFront = Color(0xFF1E4F6E),
        groundFill = Color(0xFF2B4C6F),
        groundCap = Color(0xFFD8F3FF)
    ),
    VOLCANO(
        id = "volcano",
        displayName = "Volcano Ridge",
        subtitle = "18 km Magma Peaks • Obsidian climbs & glowing craters",
        unlockCost = 16000L,
        summitDistanceMeters = 18_000L,
        gravity = 10.4f,
        gripMultiplier = 0.90f,
        skyTop = Color(0xFF1B090C),
        skyBottom = Color(0xFFB22222),
        hillBack = Color(0xFF3E1818),
        hillFront = Color(0xFF2A1010),
        groundFill = Color(0xFF241B1E),
        groundCap = Color(0xFFFF5400)
    ),
    NEON_CITY(
        id = "neon_city",
        displayName = "Neo Cyber City",
        subtitle = "16 km Synthwave Skyline • Neon ramps & holographic towers",
        unlockCost = 25000L,
        summitDistanceMeters = 16_000L,
        gravity = 9.8f,
        gripMultiplier = 1.05f,
        skyTop = Color(0xFF0F0524),
        skyBottom = Color(0xFF7000FF),
        hillBack = Color(0xFF240046),
        hillFront = Color(0xFF3C096C),
        groundFill = Color(0xFF10002B),
        groundCap = Color(0xFF00FFFF)
    ),
    MOON(
        id = "moon",
        displayName = "Lunar Crater",
        subtitle = "20 km Orbit Run • Low-gravity flips & mega air",
        unlockCost = 22000L,
        summitDistanceMeters = 20_000L,
        gravity = 3.6f,
        gripMultiplier = 0.92f,
        skyTop = Color(0xFF05070E),
        skyBottom = Color(0xFF141B33),
        hillBack = Color(0xFF262E48),
        hillFront = Color(0xFF1C2236),
        groundFill = Color(0xFF2A2F42),
        groundCap = Color(0xFF8C97B8)
    );

    companion object {
        fun fromId(id: String): TrackType =
            entries.firstOrNull { it.id == id } ?: COUNTRYSIDE
    }
}

enum class UpgradePart(
    val label: String,
    val benefitSummary: String,
    val baseCost: Long
) {
    ENGINE("Engine", "+Power & Top Speed", 350L),
    TIRES("Tires", "+Hill Grip & Traction", 300L),
    SUSPENSION("Suspension", "+Damping & Landing Control", 300L),
    FUEL_TANK("Fuel Tank", "+Tank Capacity & Range", 280L),
    NITRO("Turbo Nitro", "+Boost Thrust & Recharge", 400L);

    fun costForNextLevel(currentLevel: Int): Long {
        val lvl = currentLevel.coerceIn(1, 9)
        return baseCost * lvl * lvl
    }
}

object PaintPalette {
    val swatches = listOf(
        "#FF6B1A" to "Sunset",
        "#00E5FF" to "Cyan",
        "#1FE074" to "Viper",
        "#FF3B5C" to "Crimson",
        "#FFC82C" to "Gold",
        "#A855F7" to "Violet"
    )
}

object EffectColorPalette {
    val swatches = listOf(
        "#00E5FF" to "Cyber",
        "#FF6B1A" to "Magma",
        "#A855F7" to "Plasma",
        "#1FE074" to "Venom",
        "#FF3B5C" to "Crimson",
        "#FFC82C" to "Solar"
    )
}

data class VehicleStatsSummary(
    val topSpeedKmh: Int,
    val climbRating: Float,
    val gripRating: Float,
    val stabilityRating: Float,
    val fuelSeconds: Int
)

fun computeVehicleStats(build: CustomBuild): VehicleStatsSummary {
    val chassis = ChassisType.fromId(build.chassisId)
    val wheel = WheelType.fromId(build.wheelId)
    val drive = DriveMode.fromId(build.driveModeId)
    val aero = AeroModule.fromId(build.aeroId)
    val susp = SuspensionKit.fromId(build.suspensionKitId)
    val boost = BoostModule.fromId(build.boostModId)

    val topSpeed = (chassis.maxSpeedKmh * wheel.speedMultiplier * (1f + (build.engineLevel - 1) * 0.052f)).toInt()
    val climbRaw = (chassis.basePower / 25f) * drive.climbTorqueMultiplier * boost.torqueMultiplier * (1f + (build.engineLevel - 1) * 0.07f)
    val gripRaw = (wheel.gripMultiplier * (if (drive.isAllWheelDrive) 1.12f else 0.95f) * (1f + (build.tiresLevel - 1) * 0.07f)) / 2.2f
    val stabRaw = ((chassis.wheelBase / 2.4f) * susp.dampingScale * (1f + aero.downforceScale * 0.12f) * (1f + (build.suspensionLevel - 1) * 0.06f)) / 1.85f
    val fuelSec = (chassis.baseFuelSeconds * (1f + (build.fuelTankLevel - 1) * 0.12f)).toInt()

    return VehicleStatsSummary(
        topSpeedKmh = topSpeed,
        climbRating = (climbRaw / 1.85f).coerceIn(0.18f, 1f),
        gripRating = gripRaw.coerceIn(0.18f, 1f),
        stabilityRating = stabRaw.coerceIn(0.18f, 1f),
        fuelSeconds = fuelSec
    )
}

data class CustomBuild(
    val id: Long = 0L,
    val name: String = "Trail Buggy",
    val chassisId: String = ChassisType.BUGGY.id,
    val wheelId: String = WheelType.ALL_TERRAIN.id,
    val driveModeId: String = DriveMode.RWD.id,
    val aeroId: String = AeroModule.NONE.id,
    val suspensionKitId: String = SuspensionKit.STANDARD.id,
    val boostModId: String = BoostModule.STOCK.id,
    val gadgetId: String = GadgetModule.NONE.id,
    val paintHex: String = ChassisType.BUGGY.defaultPaintHex,
    val engineLevel: Int = 1,
    val suspensionLevel: Int = 1,
    val tiresLevel: Int = 1,
    val fuelTankLevel: Int = 1,
    val nitroLevel: Int = 1,
    val exhaustFlameHex: String = "#00E5FF",
    val neonGlowHex: String = "#A855F7",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun levelOf(part: UpgradePart): Int = when (part) {
        UpgradePart.ENGINE -> engineLevel
        UpgradePart.TIRES -> tiresLevel
        UpgradePart.SUSPENSION -> suspensionLevel
        UpgradePart.FUEL_TANK -> fuelTankLevel
        UpgradePart.NITRO -> nitroLevel
    }.coerceIn(1, 10)
}

data class WeeklyTournamentSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val trackType: TrackType,
    val targetMeters: Long,
    val rewardCoins: Long,
    val rewardXp: Long
)

data class WeeklyLeagueEntry(
    val rank: Int,
    val driverName: String,
    val leagueTier: String,
    val distanceMeters: Long,
    val isPlayer: Boolean = false
)

object WeeklyTournamentData {
    val currentTournament = WeeklyTournamentSpec(
        id = "tourney_synthwave_2026",
        title = "Кибернетический Гран-При",
        subtitle = "Преодолейте 3500м по неоновому городу без аварий",
        trackType = TrackType.NEON_CITY,
        targetMeters = 3500L,
        rewardCoins = 10_000L,
        rewardXp = 2000L
    )

    private val leagueRivals = listOf(
        Triple("CyberMax", "Алмаз", 3850L),
        Triple("NeonValkyrie", "Золото", 3420L),
        Triple("TurboDrifter", "Серебро", 2680L),
        Triple("PixelRacer", "Серебро", 1750L),
        Triple("RookieBot", "Бронза", 920L)
    )

    fun leagueTierFor(distanceMeters: Long): String = when {
        distanceMeters >= 3500L -> "Алмаз"
        distanceMeters >= 2500L -> "Золото"
        distanceMeters >= 1500L -> "Серебро"
        else -> "Бронза"
    }

    fun buildLeaderboard(
        playerBestMeters: Long,
        playerName: String = "Вы"
    ): List<WeeklyLeagueEntry> {
        val raw = leagueRivals.map { (name, tier, dist) ->
            WeeklyLeagueEntry(
                rank = 0,
                driverName = name,
                leagueTier = tier,
                distanceMeters = dist,
                isPlayer = false
            )
        } + WeeklyLeagueEntry(
            rank = 0,
            driverName = playerName,
            leagueTier = leagueTierFor(playerBestMeters),
            distanceMeters = playerBestMeters.coerceAtLeast(0L),
            isPlayer = true
        )
        return raw
            .sortedWith(compareByDescending<WeeklyLeagueEntry> { it.distanceMeters }.thenByDescending { it.isPlayer })
            .mapIndexed { index, entry -> entry.copy(rank = index + 1) }
    }
}

enum class MissionType(
    val id: String,
    val title: String,
    val unitLabelRu: String,
    val baseTarget: Long,
    val targetStep: Long,
    val baseRewardCoins: Long
) {
    DISTANCE("distance", "Покоритель холмов", "м рекорд", 1_500L, 1_500L, 1_200L),
    FLIPS("flips", "Воздушный акробат", "сальто", 5L, 5L, 1_400L),
    CRATES("crates", "Крушитель", "ящиков и бочек", 8L, 8L, 1_300L),
    WHEELIES("wheelies", "Король вилли", "сек на заднем", 6L, 6L, 1_500L),
    BOOSTS("boosts", "Форсаж", "ускорителей", 6L, 6L, 1_600L),
    COINS("coins", "Золотая лихорадка", "монет собрано", 6_000L, 6_000L, 2_200L);

    fun targetForTier(tier: Int): Long {
        val t = tier.coerceAtLeast(1)
        return baseTarget + (t - 1) * targetStep
    }

    fun rewardForTier(tier: Int): Long {
        val t = tier.coerceAtLeast(1)
        return baseRewardCoins + (t - 1) * 750L
    }

    fun descriptionForTier(tier: Int): String = when (this) {
        DISTANCE -> "Преодолейте ${targetForTier(tier)}м за один заезд"
        FLIPS -> "Совершите ${targetForTier(tier)} сальто в воздухе"
        CRATES -> "Разбейте ${targetForTier(tier)} ящиков или бочек"
        WHEELIES -> "Удерживайте вилли ${targetForTier(tier)} сек"
        BOOSTS -> "Используйте ${targetForTier(tier)} ускорителей или бонусов"
        COINS -> "Заработайте ${targetForTier(tier)} монет за заезды"
    }
}

data class RunSummaryStats(
    val distanceMeters: Long,
    val coinsEarned: Long,
    val airTimeBonus: Long,
    val flipsCount: Int,
    val cratesSmashed: Int = 0,
    val wheelieSeconds: Int = 0,
    val boostsHit: Int = 0,
    val maxCombo: Int = 1,
    val chestsEarned: Int = 0,
    val dailyChallengeCompletedKey: String? = null,
    val dailyChallengeRewardCoins: Long = 0L,
    val duelWon: Boolean = false,
    val duelBonusCoins: Long = 0L,
    val tournamentCompletedId: String? = null,
    val tournamentRewardCoins: Long = 0L,
    val endReason: String
)

data class PlayerProfile(
    val coins: Long = 3500L,
    val totalDistanceMeters: Long = 0L,
    val totalCoinsEarned: Long = 0L,
    val driverXp: Long = 0L,
    val winStreak: Int = 0,
    val chestsOpened: Int = 0,
    val dailyCompletedKey: String = "",
    val bestDistances: Map<String, Long> = emptyMap(),
    val selectedBuildId: Long = 1L,
    val selectedTrackId: String = TrackType.COUNTRYSIDE.id,
    val unlockedChassis: Set<String> = setOf(ChassisType.BUGGY.id),
    val unlockedWheels: Set<String> = setOf(WheelType.ALL_TERRAIN.id),
    val unlockedModules: Set<String> = setOf(
        "drive:${DriveMode.RWD.id}",
        "aero:${AeroModule.NONE.id}",
        "susp:${SuspensionKit.STANDARD.id}",
        "boost:${BoostModule.STOCK.id}",
        "gadget:${GadgetModule.NONE.id}"
    ),
    val unlockedTracks: Set<String> = setOf(TrackType.COUNTRYSIDE.id),
    val missionTiers: Map<String, Int> = emptyMap(),
    val missionProgress: Map<String, Long> = emptyMap(),
    val defeatedBosses: Set<String> = emptySet()
) {
    fun bestDistanceFor(track: TrackType): Long = bestDistances[track.id] ?: 0L
    fun missionTier(mission: MissionType): Int = (missionTiers[mission.id] ?: 1).coerceAtLeast(1)
    fun missionValue(mission: MissionType): Long = (missionProgress[mission.id] ?: 0L).coerceAtLeast(0L)
}

data class RaceRun(
    val id: Long = 0L,
    val buildName: String = "Trail Buggy",
    val chassisId: String = ChassisType.BUGGY.id,
    val trackId: String = TrackType.COUNTRYSIDE.id,
    val distanceMeters: Long = 0L,
    val coinsCollected: Long = 0L,
    val airTimeBonus: Long = 0L,
    val flipsCount: Int = 0,
    val endReason: String = "out_of_fuel",
    val createdAtMillis: Long = 0L
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
