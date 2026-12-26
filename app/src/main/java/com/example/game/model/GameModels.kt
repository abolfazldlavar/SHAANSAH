package com.example.game.model

enum class HistoricalEra(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val capitalFa: String,
    val specialtyFa: String
) {
    ACHAEMENID(
        id = "achaemenid",
        titleFa = "هخامنشیان",
        subtitleFa = "تخت جمشید و جاویدان",
        capitalFa = "پارسه",
        specialtyFa = "سربازان جاویدان، ارابه‌های جنگی و اقتصاد شکوفا"
    ),
    SASSANID(
        id = "sassanid",
        titleFa = "ساسانیان",
        subtitleFa = "سواران زره‌پوش و فیل جنگی",
        capitalFa = "تیسفون",
        specialtyFa = "قلعه‌های سنگی استوار، سواران سنگین و فیل‌های جنگی"
    );

    companion object {
        fun fromId(id: String): HistoricalEra =
            entries.firstOrNull { it.id == id } ?: ACHAEMENID
    }
}

enum class GameMode(val titleFa: String, val descriptionFa: String) {
    SANDBOX("آزاد و بقا", "بدون دشمن؛ ساخت و گسترش امپراتوری"),
    CONQUEST("جنگ و فتح", "رقابت با لردها و فتح قلمروها"),
    CAMPAIGN("کارزار داستانی", "مأموریت‌های مرحله‌ای با دشواری افزایشی")
}

enum class CharacterStyle(val titleFa: String) {
    PERSIAN_RED("پارسی سرخ"),
    ROYAL_BLUE("شاهزاده آبی"),
    EMERALD("زمردین"),
    PURPLE("ارغوانی"),
    GOLD("زرین")
}

enum class Faction {
    PLAYER,
    ENEMY,
    NEUTRAL
}

enum class Biome(val labelFa: String) {
    PLAINS("دشت ایران"),
    FOREST("جنگل"),
    MOUNTAIN("کوهستان"),
    DESERT("بیابان"),
    OASIS("واحه"),
    WATER("رودخانه و دریاچه"),
    ANCIENT_ROAD("جاده شاهی")
}

enum class TileType(val walkable: Boolean, val buildable: Boolean) {
    GRASS(true, true),
    PLAINS(true, true),
    DESERT(true, true),
    OASIS_GRASS(true, true),
    ROAD(true, false),
    FOREST_GROUND(true, true),
    WATER(false, false),
    DEEP_WATER(false, false),
    MOUNTAIN(false, false),
    SAND_DUNE(true, true),
    RUINS(true, false)
}

enum class ResourceType(val labelFa: String) {
    WOOD("چوب"),
    STONE("سنگ"),
    IRON("آهن"),
    FOOD("غذا")
}

data class ResourceCost(
    val wood: Int = 0,
    val stone: Int = 0,
    val iron: Int = 0,
    val food: Int = 0
) {
    fun canAfford(pool: ResourcePool): Boolean =
        pool.wood >= wood && pool.stone >= stone && pool.iron >= iron && pool.food >= food
}

data class ResourcePool(
    val wood: Int = 0,
    val stone: Int = 0,
    val iron: Int = 0,
    val food: Int = 0
) {
    operator fun minus(cost: ResourceCost): ResourcePool = ResourcePool(
        wood = (wood - cost.wood).coerceAtLeast(0),
        stone = (stone - cost.stone).coerceAtLeast(0),
        iron = (iron - cost.iron).coerceAtLeast(0),
        food = (food - cost.food).coerceAtLeast(0)
    )

    operator fun plus(other: ResourcePool): ResourcePool = ResourcePool(
        wood = wood + other.wood,
        stone = stone + other.stone,
        iron = iron + other.iron,
        food = food + other.food
    )

    fun addResource(type: ResourceType, amount: Int): ResourcePool = when (type) {
        ResourceType.WOOD -> copy(wood = wood + amount)
        ResourceType.STONE -> copy(stone = stone + amount)
        ResourceType.IRON -> copy(iron = iron + amount)
        ResourceType.FOOD -> copy(food = food + amount)
    }

    fun formatCompactFa(): String = "چوب:$wood سنگ:$stone آهن:$iron غذا:$food"
}

enum class BuildingCategory(val labelFa: String) {
    ECONOMY("اقتصاد"),
    MILITARY("نظامی"),
    DEFENSE("دفاع"),
    CIVIC("حکومت")
}

enum class BuildingType(
    val id: String,
    val labelFa: String,
    val descFa: String,
    val category: BuildingCategory,
    val cost: ResourceCost,
    val buildTimeSec: Float,
    val maxHp: Int,
    val footprint: Int = 2, // in tiles (1x1 or 2x2)
    val visionRange: Float = 8f,
    val popBonus: Int = 0,
    val isDropOff: Boolean = false,
    val requiredCastleLevel: Int = 1
) {
    HOUSE(
        id = "house",
        labelFa = "خانه روستایی",
        descFa = "افزایش سقف جمعیت (+۶ نفر) و استراحت کارگران",
        category = BuildingCategory.CIVIC,
        cost = ResourceCost(wood = 35, stone = 10),
        buildTimeSec = 6f,
        maxHp = 220,
        footprint = 1,
        visionRange = 6f,
        popBonus = 6
    ),
    WAREHOUSE(
        id = "warehouse",
        labelFa = "انبار",
        descFa = "محل تحویل منابع توسط کارگران و افزایش ذخیره",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 55, stone = 25),
        buildTimeSec = 8f,
        maxHp = 340,
        footprint = 2,
        visionRange = 7f,
        isDropOff = true
    ),
    FARM(
        id = "farm",
        labelFa = "مزرعه",
        descFa = "تولید مداوم گندم و غذای شهر",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 40, stone = 0),
        buildTimeSec = 7f,
        maxHp = 180,
        footprint = 2,
        visionRange = 6f
    ),
    MILL(
        id = "mill",
        labelFa = "آسیاب",
        descFa = "افزایش تولید غذای مزارع اطراف (+۴۰٪)",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 65, stone = 35),
        buildTimeSec = 9f,
        maxHp = 260,
        footprint = 2,
        visionRange = 7f,
        requiredCastleLevel = 2
    ),
    BAKERY(
        id = "bakery",
        labelFa = "نانوایی",
        descFa = "پخت نان تازه و تأمین غذای پایدار ارتش",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 50, stone = 45),
        buildTimeSec = 8f,
        maxHp = 260,
        footprint = 1,
        visionRange = 6f,
        requiredCastleLevel = 2
    ),
    WOODCUTTER(
        id = "woodcutter",
        labelFa = "چوب‌بری",
        descFa = "سرعت بیشتر برداشت چوب از جنگل‌های نزدیک",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 30, stone = 15),
        buildTimeSec = 6f,
        maxHp = 210,
        footprint = 1,
        visionRange = 6f
    ),
    STONE_MINE(
        id = "stone_mine",
        labelFa = "معدن سنگ",
        descFa = "استخراج مداوم سنگ برای دیوارها و کاخ‌ها",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 60, stone = 10),
        buildTimeSec = 10f,
        maxHp = 350,
        footprint = 2,
        visionRange = 6f,
        requiredCastleLevel = 4
    ),
    IRON_MINE(
        id = "iron_mine",
        labelFa = "معدن آهن",
        descFa = "استخراج آهن برای زره‌ها و سلاح‌های سنگین",
        category = BuildingCategory.ECONOMY,
        cost = ResourceCost(wood = 75, stone = 40),
        buildTimeSec = 11f,
        maxHp = 360,
        footprint = 2,
        visionRange = 6f,
        requiredCastleLevel = 4
    ),
    BLACKSMITH(
        id = "blacksmith",
        labelFa = "آهنگری",
        descFa = "افزایش قدرت حمله ارتش (+۲۰٪) و ساخت زره‌پوش",
        category = BuildingCategory.MILITARY,
        cost = ResourceCost(wood = 70, stone = 55, iron = 25),
        buildTimeSec = 10f,
        maxHp = 320,
        footprint = 2,
        visionRange = 7f,
        requiredCastleLevel = 8
    ),
    BARRACKS(
        id = "barracks",
        labelFa = "سربازخانه",
        descFa = "آموزش شمشیرزن، نیزه‌دار، کماندار و جاویدان",
        category = BuildingCategory.MILITARY,
        cost = ResourceCost(wood = 90, stone = 60),
        buildTimeSec = 11f,
        maxHp = 480,
        footprint = 2,
        visionRange = 8f,
        requiredCastleLevel = 1
    ),
    STABLE(
        id = "stable",
        labelFa = "اصطبل",
        descFa = "پرورش سواره‌نظام، ارابه جنگی و فیل جنگی",
        category = BuildingCategory.MILITARY,
        cost = ResourceCost(wood = 110, stone = 65, iron = 20),
        buildTimeSec = 12f,
        maxHp = 440,
        footprint = 2,
        visionRange = 8f,
        requiredCastleLevel = 5
    ),
    WATCHTOWER(
        id = "watchtower",
        labelFa = "برج نگهبانی",
        descFa = "پرتاب خودکار تیر به دشمنان و دید وسیع",
        category = BuildingCategory.DEFENSE,
        cost = ResourceCost(wood = 45, stone = 70),
        buildTimeSec = 9f,
        maxHp = 460,
        footprint = 1,
        visionRange = 13f,
        requiredCastleLevel = 7
    ),
    WALL(
        id = "wall",
        labelFa = "دیوار دفاعی",
        descFa = "مانع ورود دشمنان و محافظت از قلمرو",
        category = BuildingCategory.DEFENSE,
        cost = ResourceCost(stone = 20),
        buildTimeSec = 3f,
        maxHp = 520,
        footprint = 1,
        visionRange = 5f,
        requiredCastleLevel = 1
    ),
    GATE(
        id = "gate",
        labelFa = "دروازه قلعه",
        descFa = "عبور نیروهای خودی و مسدودکردن دشمنان",
        category = BuildingCategory.DEFENSE,
        cost = ResourceCost(wood = 35, stone = 55),
        buildTimeSec = 6f,
        maxHp = 600,
        footprint = 1,
        visionRange = 7f,
        requiredCastleLevel = 20
    ),
    PALACE(
        id = "palace",
        labelFa = "کاخ شاهنشاهی",
        descFa = "مرکز حکومت، انبار اصلی و آموزش کارگر",
        category = BuildingCategory.CIVIC,
        cost = ResourceCost(wood = 220, stone = 240, iron = 80),
        buildTimeSec = 18f,
        maxHp = 1500,
        footprint = 3,
        visionRange = 13f,
        popBonus = 10,
        isDropOff = true
    );

    fun eraDisplayLabel(era: HistoricalEra): String = when (this) {
        PALACE -> if (era == HistoricalEra.ACHAEMENID) "تخت جمشید" else "کاخ ساسانی"
        WATCHTOWER -> if (era == HistoricalEra.ACHAEMENID) "برج نگهبانی" else "برج دیده‌بانی"
        else -> labelFa
    }

    fun goldUpgradeCost(currentLevel: Int): Int {
        val level = currentLevel.coerceIn(1, 19)
        val buildingMultiplier = if (this == PALACE) 2.4 else 1.0
        return ((35 + level * 24 + level * level * 4) * buildingMultiplier).toInt()
    }

    fun upgradeCost(currentLevel: Int): ResourceCost {
        val m = currentLevel.coerceIn(1, 19)
        val scale = 0.65f + (m - 1) * 0.28f
        return ResourceCost(
            wood = (cost.wood * scale).toInt().coerceAtLeast(20),
            stone = (cost.stone * scale).toInt().coerceAtLeast(15),
            iron = (cost.iron * (0.8f + m * 0.22f)).toInt() + if (m >= 2) 10 * m else 0,
            food = 25 * m + if (m >= 5) 15 * m else 0
        )
    }

    companion object {
        fun fromId(id: String): BuildingType =
            entries.firstOrNull { it.id == id } ?: HOUSE
    }
}

enum class UnitType(
    val id: String,
    val labelFa: String,
    val cost: ResourceCost,
    val maxHp: Int,
    val attack: Int,
    val range: Float, // in tiles
    val speed: Float, // tiles per second
    val attackCooldown: Float,
    val visionRange: Float,
    val isRanged: Boolean = false,
    val eraOnly: HistoricalEra? = null,
    val trainedAt: BuildingType? = null
) {
    WORKER(
        id = "worker",
        labelFa = "کارگر",
        cost = ResourceCost(food = 25),
        maxHp = 55,
        attack = 4,
        range = 1.0f,
        speed = 2.6f,
        attackCooldown = 1.2f,
        visionRange = 7f,
        trainedAt = BuildingType.PALACE
    ),
    SWORDSMAN(
        id = "swordsman",
        labelFa = "شمشیرزن",
        cost = ResourceCost(wood = 10, iron = 15, food = 30),
        maxHp = 115,
        attack = 15,
        range = 1.1f,
        speed = 2.5f,
        attackCooldown = 0.95f,
        visionRange = 8f,
        trainedAt = BuildingType.BARRACKS
    ),
    SPEARMAN(
        id = "spearman",
        labelFa = "نیزه‌دار",
        cost = ResourceCost(wood = 20, iron = 8, food = 25),
        maxHp = 95,
        attack = 13,
        range = 1.45f,
        speed = 2.6f,
        attackCooldown = 1.05f,
        visionRange = 8f,
        trainedAt = BuildingType.BARRACKS
    ),
    ARCHER(
        id = "archer",
        labelFa = "کماندار",
        cost = ResourceCost(wood = 25, iron = 5, food = 25),
        maxHp = 75,
        attack = 12,
        range = 6.2f,
        speed = 2.4f,
        attackCooldown = 1.35f,
        visionRange = 10f,
        isRanged = true,
        trainedAt = BuildingType.BARRACKS
    ),
    CAVALRY(
        id = "cavalry",
        labelFa = "سواره‌نظام",
        cost = ResourceCost(wood = 20, iron = 25, food = 45),
        maxHp = 175,
        attack = 22,
        range = 1.25f,
        speed = 4.1f,
        attackCooldown = 1.0f,
        visionRange = 10f,
        trainedAt = BuildingType.STABLE
    ),
    ARMORED(
        id = "armored",
        labelFa = "سرباز زره‌پوش",
        cost = ResourceCost(iron = 40, food = 45),
        maxHp = 230,
        attack = 24,
        range = 1.2f,
        speed = 2.15f,
        attackCooldown = 1.05f,
        visionRange = 8.5f,
        trainedAt = BuildingType.BARRACKS
    ),
    CHARIOT(
        id = "chariot",
        labelFa = "ارابه جنگی",
        cost = ResourceCost(wood = 55, iron = 35, food = 50),
        maxHp = 250,
        attack = 32,
        range = 1.5f,
        speed = 4.3f,
        attackCooldown = 1.15f,
        visionRange = 10.5f,
        eraOnly = HistoricalEra.ACHAEMENID,
        trainedAt = BuildingType.STABLE
    ),
    WAR_ELEPHANT(
        id = "war_elephant",
        labelFa = "فیل جنگی",
        cost = ResourceCost(wood = 40, iron = 55, food = 90),
        maxHp = 480,
        attack = 46,
        range = 1.7f,
        speed = 1.95f,
        attackCooldown = 1.5f,
        visionRange = 9.5f,
        eraOnly = HistoricalEra.SASSANID,
        trainedAt = BuildingType.STABLE
    );

    fun eraLabelFa(era: HistoricalEra): String = when (this) {
        ARMORED -> if (era == HistoricalEra.ACHAEMENID) "سرباز جاویدان" else "سوار زره‌پوش"
        ARCHER -> if (era == HistoricalEra.ACHAEMENID) "کماندار پارسی" else "کماندار ساسانی"
        else -> labelFa
    }

    fun isAvailableIn(era: HistoricalEra): Boolean = eraOnly == null || eraOnly == era

    companion object {
        fun fromId(id: String): UnitType =
            entries.firstOrNull { it.id == id } ?: SWORDSMAN
    }
}

enum class OrderType(val labelFa: String) {
    IDLE("آماده‌باش"),
    MOVE("حرکت"),
    ATTACK("حمله"),
    DEFEND("دفاع"),
    CHASE("دنبال‌کردن دشمن"),
    GUARD("محافظت از ساختمان"),
    GATHER("جمع‌آوری منبع"),
    RETURN_RESOURCE("تحویل منبع")
}

enum class WorkerState {
    IDLE,
    SEEK_RESOURCE,
    MOVING_TO_RESOURCE,
    HARVESTING,
    RETURNING_TO_STORAGE
}

enum class GameOutcome {
    ONGOING,
    VICTORY,
    DEFEAT
}
