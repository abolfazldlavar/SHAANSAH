package com.example.game.model

/**
 * Persistent political state for one independent realm on the world map.
 * Coordinates are strategic-map positions, not local battlefield tile coordinates.
 */
enum class DiplomaticRelation(val labelFa: String) {
    PEACE("صلح"),
    WAR("جنگ"),
    TRUCE("آتش‌بس"),
    ALLIANCE("اتحاد"),
    TRADE_PACT("پیمان بازرگانی"),
    VASSAL("دست‌نشانده")
}

enum class EmpirePersonality(val labelFa: String) {
    MERCHANT("بازرگان"),
    HONORABLE("شرافتمند"),
    EXPANSIONIST("گسترش‌طلب"),
    DEFENSIVE("دفاع‌محور"),
    DECEIVER("دسیسه‌گر"),
    SCHOLAR("فرهنگ‌دوست")
}

data class EmpireState(
    val id: Int,
    val nameFa: String,
    val capitalFa: String,
    val bannerColor: Int,
    val mapX: Float,
    val mapY: Float,
    val personality: EmpirePersonality,
    val relation: DiplomaticRelation = DiplomaticRelation.PEACE,
    val reputation: Int = 0,
    val militaryStrength: Int = 100,
    val treasury: Int = 500,
    val provinceCount: Int = 1,
    val isPlayer: Boolean = false
) {
    val relationLabelFa: String get() = relation.labelFa
}

enum class TreatyType(val labelFa: String) {
    NON_AGGRESSION("عدم تجاوز"),
    TRADE("تجارت"),
    DEFENSIVE_ALLIANCE("اتحاد دفاعی"),
    TRIBUTE("خراج"),
    OPEN_BORDERS("حق عبور")
}

data class EmpireTreaty(
    val id: Int,
    val firstEmpireId: Int,
    val secondEmpireId: Int,
    val type: TreatyType,
    val remainingDays: Int,
    val isActive: Boolean = true
)

/** Stable starter roster; later world generation can vary these by map seed. */
object EmpireRoster {
    fun createStarterRealms(): List<EmpireState> = listOf(
        EmpireState(1, "شاهنشاهی پارس", "پارسه", 0xFFC43D3D.toInt(), 0.50f, 0.50f, EmpirePersonality.HONORABLE, isPlayer = true, militaryStrength = 180, treasury = 900, provinceCount = 2),
        EmpireState(2, "ماد", "هگمتانه", 0xFF426A9A.toInt(), 0.30f, 0.24f, EmpirePersonality.DEFENSIVE, militaryStrength = 130, treasury = 650, provinceCount = 2),
        EmpireState(3, "پارت", "نسا", 0xFF8A5A9E.toInt(), 0.76f, 0.30f, EmpirePersonality.EXPANSIONIST, militaryStrength = 170, treasury = 420, provinceCount = 3),
        EmpireState(4, "بابل", "بابل", 0xFFB88A35.toInt(), 0.24f, 0.68f, EmpirePersonality.MERCHANT, militaryStrength = 95, treasury = 1100, provinceCount = 2),
        EmpireState(5, "سغد", "سمرقند", 0xFF3F8C79.toInt(), 0.77f, 0.72f, EmpirePersonality.SCHOLAR, militaryStrength = 110, treasury = 800, provinceCount = 2),
        EmpireState(6, "کاپادوکیه", "مازاکا", 0xFF8C5544.toInt(), 0.12f, 0.42f, EmpirePersonality.DECEIVER, militaryStrength = 145, treasury = 520, provinceCount = 1),
        EmpireState(7, "آریانا", "زرنج", 0xFF718044.toInt(), 0.57f, 0.86f, EmpirePersonality.DEFENSIVE, militaryStrength = 105, treasury = 580, provinceCount = 2),
        EmpireState(8, "باختر", "بلخ", 0xFF3C7895.toInt(), 0.89f, 0.49f, EmpirePersonality.EXPANSIONIST, militaryStrength = 155, treasury = 470, provinceCount = 2)
    )
}
