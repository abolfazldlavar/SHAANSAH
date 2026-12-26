package com.example.game.model

/**
 * Domain model for the living imperial city. These definitions are the stable
 * vocabulary for the simulation, save format and renderer integration.
 */
enum class CityBuildingType(val labelFa: String, val category: CityBuildingCategory) {
    ROYAL_OFFICE("اداره مأموران", CityBuildingCategory.GOVERNANCE),
    PRISON("زندان", CityBuildingCategory.JUSTICE),
    AMUSEMENT_GARDEN("شهربازی و باغ شادی", CityBuildingCategory.LEISURE),
    CIRCUS("سیرک", CityBuildingCategory.LEISURE),
    HOSPITAL("بیمارستان", CityBuildingCategory.HEALTH),
    PHARMACY("داروخانه", CityBuildingCategory.HEALTH),
    FIRE_STATION("ایستگاه آتش‌نشانی", CityBuildingCategory.SAFETY),
    WELL("چاه آب", CityBuildingCategory.WATER),
    WATER_CISTERN("آب‌انبار", CityBuildingCategory.WATER),
    MOSQUE("مسجد", CityBuildingCategory.CULTURE)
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

