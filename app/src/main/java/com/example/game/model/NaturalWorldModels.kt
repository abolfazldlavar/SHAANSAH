package com.example.game.model

/** Natural world content planned for the living-world simulation and pixel-art renderer. */
enum class NaturalFeatureType(val labelFa: String) {
    TREE_OAK("درخت بلوط"),
    TREE_CEDAR("درخت سرو"),
    DATE_PALM("نخل خرما"),
    FRUIT_BUSH("بوته میوه"),
    BERRY_BUSH("بوته توت"),
    REED_BED("نی‌زار"),
    WILD_FLOWERS("گل‌های وحشی"),
    ROCK_CLUSTER("صخره"),
    LAKE_REEDS("گیاهان ساحلی")
}

enum class DepositType(val labelFa: String) {
    STONE_QUARRY("معدن سنگ"),
    IRON_ORE("معدن آهن"),
    GOLD_ORE("معدن طلا"),
    NATURAL_BITUMEN("قیر طبیعی"),
    SALT("معدن نمک"),
    CLAY("رس و گل رس")
}

enum class AnimalSpecies(val labelFa: String, val behavior: AnimalBehavior) {
    GAZELLE("آهو", AnimalBehavior.PREY),
    DEER("گوزن", AnimalBehavior.PREY),
    WILD_GOAT("بز کوهی", AnimalBehavior.PREY),
    BOAR("گراز", AnimalBehavior.DEFENSIVE_WILD),
    WOLF("گرگ", AnimalBehavior.PREDATOR),
    LION("شیر", AnimalBehavior.PREDATOR),
    FOX("روباه", AnimalBehavior.SHY),
    BEAR("خرس", AnimalBehavior.DEFENSIVE_WILD),
    CAMEL("شتر", AnimalBehavior.DOMESTIC),
    HORSE("اسب", AnimalBehavior.DOMESTIC),
    COW("گاو", AnimalBehavior.DOMESTIC),
    SHEEP("گوسفند", AnimalBehavior.DOMESTIC),
    GOAT("بز اهلی", AnimalBehavior.DOMESTIC),
    DOG("سگ", AnimalBehavior.GUARD),
    CHICKEN("مرغ", AnimalBehavior.DOMESTIC)
}

enum class AnimalBehavior {
    PREY,
    PREDATOR,
    DEFENSIVE_WILD,
    DOMESTIC,
    GUARD,
    SHY
}

data class NaturalFeature(
    val id: Int,
    val type: NaturalFeatureType,
    val tileX: Int,
    val tileY: Int,
    val variant: Int = 0,
    val harvestAmount: Int = 0,
    val regrowthDays: Int = 0
)

data class MineralDeposit(
    val id: Int,
    val type: DepositType,
    val tileX: Int,
    val tileY: Int,
    val remainingYield: Int,
    val maxYield: Int,
    val quality: Int = 1
)

data class AnimalHerd(
    val id: Int,
    val species: AnimalSpecies,
    val count: Int,
    val centerX: Float,
    val centerY: Float,
    val territoryRadius: Float,
    val isTamed: Boolean = false,
    val ownerFaction: Faction = Faction.NEUTRAL
)

enum class SiegeEngineType(val labelFa: String) {
    SLING("فلاخن / قلاب‌سنگ"),
    CATAPULT("منجنیق"),
    TREBUCHET("منجنیق سنگین"),
    BATTERING_RAM("دژکوب"),
    SIEGE_TOWER("برج محاصره"),
    BALLISTA("بالستا")
}

enum class CastleModuleType(val labelFa: String) {
    WALL("دیوار"),
    CORNER_TOWER("برج گوشه"),
    GATEHOUSE("دروازه‌خانه"),
    DRAWBRIDGE("پل متحرک"),
    MOAT("خندق"),
    PARAPET("جان‌پناه"),
    STAIRS("پلکان دیوار"),
    KEEP("ارگ مرکزی")
}

enum class AmbientSoundscape(val labelFa: String) {
    FOREST_BIRDS("صدای پرندگان جنگل"),
    LAKESIDE("صدای آب و قورباغه‌های کنار دریاچه"),
    WIND_DESERT("باد بیابان"),
    MOUNTAIN_WIND("باد کوهستان"),
    VILLAGE_LIFE("همهمه روستا و بازار"),
    FARM_WORK("صدای مزرعه و دام"),
    FOUNDRY("صدای کوره و آهنگری"),
    SIEGE_BATTLE("نبرد و محاصره")
}
