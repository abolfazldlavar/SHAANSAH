package com.example.game.model

/**
 * Domain model for the living imperial city. These definitions are the stable
 * vocabulary for the simulation, save format and renderer integration.
 */
enum class CityBuildingType(
    val labelFa: String,
    val category: CityBuildingCategory,
    val cost: ResourceCost,
    val goldCost: Int,
    val descriptionFa: String
) {
    ROYAL_OFFICE("اداره مأموران", CityBuildingCategory.GOVERNANCE, ResourceCost(wood = 55, stone = 35), 20, "گشت‌زنی و رسیدگی به گزارش جرم"),
    PRISON("زندان", CityBuildingCategory.JUSTICE, ResourceCost(wood = 65, stone = 75), 20, "نگهداری مجرمان بازداشت‌شده"),
    AMUSEMENT_GARDEN("شهربازی و باغ شادی", CityBuildingCategory.LEISURE, ResourceCost(wood = 85, stone = 35, food = 20), 55, "افزایش شادی و جذب جمعیت"),
    CIRCUS("سیرک", CityBuildingCategory.LEISURE, ResourceCost(wood = 90, stone = 30, food = 25), 55, "نمایش و تفریح شهروندان"),
    HOSPITAL("بیمارستان", CityBuildingCategory.HEALTH, ResourceCost(wood = 80, stone = 90, iron = 10), 45, "درمان بیماران و مجروحان"),
    PHARMACY("داروخانه", CityBuildingCategory.HEALTH, ResourceCost(wood = 45, stone = 30, iron = 5), 20, "تأمین دارو برای بیمارستان"),
    FIRE_STATION("ایستگاه آتش‌نشانی", CityBuildingCategory.SAFETY, ResourceCost(wood = 70, stone = 60, iron = 8), 45, "اعزام نیرو برای مهار آتش"),
    WELL("چاه آب", CityBuildingCategory.WATER, ResourceCost(wood = 25, stone = 20), 20, "تولید آب روزانه"),
    WATER_CISTERN("آب‌انبار", CityBuildingCategory.WATER, ResourceCost(wood = 45, stone = 65), 20, "افزایش ذخیره آب شهر"),
    MOSQUE("مسجد", CityBuildingCategory.CULTURE, ResourceCost(wood = 65, stone = 80), 35, "خدمت اجتماعی و افزایش همبستگی")
}

enum class CityBuildingCategory {
    GOVERNANCE, JUSTICE, LEISURE, HEALTH, SAFETY, WATER, CULTURE
}

enum class CitizenKind(val labelFa: String) {
    MAN("مرد"),
    WOMAN("زن"),
    CHILD("کودک"),
    ELDER("سالخورده")
}

enum class CivilianProfession(val labelFa: String) {
    FARMER("کشاورز"),
    STUDENT("دانش‌آموز"),
    MERCHANT("بازرگان"),
    CRAFTSMAN("پیشه‌ور"),
    PHYSICIAN("پزشک"),
    PHARMACIST("داروساز"),
    OFFICIAL("مأمور حکومتی"),
    FIREFIGHTER("آتش‌نشان"),
    PERFORMER("هنرمند سیرک"),
    CLERIC("خدمت‌گزار مسجد"),
    THIEF("دزد"),
    GUARD("نگهبان")
}

enum class CityIncidentType(val labelFa: String) {
    THEFT("دزدی"),
    FIRE("آتش‌سوزی"),
    ILLNESS("بیماری"),
    WATER_SHORTAGE("کمبود آب"),
    PUBLIC_DISTURBANCE("آشوب شهری")
}

enum class CityServiceType(val labelFa: String) {
    LAW_AND_ORDER("امنیت و اجرای قانون"),
    HEALTHCARE("درمان و دارو"),
    FIRE_RESPONSE("مهار آتش"),
    CLEAN_WATER("آب آشامیدنی"),
    ENTERTAINMENT("تفریح و شادی"),
    WORSHIP_AND_COMMUNITY("عبادت و همبستگی اجتماعی")
}

/** A citizen is a simulation entity, not just a decorative sprite. */
data class CityCitizen(
    val id: Int,
    val kind: CitizenKind,
    val profession: CivilianProfession,
    val x: Float,
    val y: Float,
    val homeBuildingId: Int = -1,
    val workplaceBuildingId: Int = -1,
    val health: Int = 100,
    val happiness: Int = 50,
    val isInsideBuilding: Boolean = false,
    val targetX: Float = x,
    val targetY: Float = y,
    val moveTimer: Float = 0f,
    val theftCooldown: Float = 0f,
    val isDetained: Boolean = false
)

/** Incident records let the simulation create dispatchable tasks for services. */
data class CityIncident(
    val id: Int,
    val type: CityIncidentType,
    val x: Float,
    val y: Float,
    val severity: Int = 1,
    val targetCitizenId: Int = -1,
    val isResolved: Boolean = false,
    val createdAtDay: Int = 1
)

data class CityWaterState(
    val storedWater: Int = 0,
    val dailyDemand: Int = 0,
    val wellOutputPerDay: Int = 0,
    val cisternCapacity: Int = 0
) {
    val shortage: Int get() = (dailyDemand - storedWater - wellOutputPerDay).coerceAtLeast(0)
}

data class CityServiceState(
    val type: CityServiceType,
    val coverage: Float = 0f,
    val capacity: Int = 0,
    val activeStaff: Int = 0
)


/** Placed civic service building. These are separate from military/industrial fort buildings. */
data class CityStructure(
    val id: Int,
    val type: CityBuildingType,
    val tileX: Int,
    val tileY: Int,
    val level: Int = 1,
    val staff: Int = 1,
    val capacity: Int = 12
)

