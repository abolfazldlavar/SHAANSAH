package com.example.data

import com.example.game.model.StoreGrant

data class StoreProductSpec(
    val productId: String,
    val titleFa: String,
    val descriptionFa: String,
    val goldCost: Int,
    val grant: StoreGrant
)

data class StoreOffer(
    val productId: String,
    val titleFa: String,
    val descriptionFa: String,
    val goldCost: Int,
    val available: Boolean
)

object StoreCatalog {
    // All items are bought with gold earned during ordinary offline gameplay.
    val products = listOf(
        StoreProductSpec("shaansah_coins_pouch", "کیسه تدارکات", "۱۸۰ چوب، ۱۲۰ سنگ، ۴۵ آهن و ۲۲۰ غذا", 350,
            StoreGrant(wood = 180, stone = 120, iron = 45, food = 220)),
        StoreProductSpec("shaansah_coins_chest", "صندوقچه منابع", "۵۰۰ چوب، ۴۰۰ سنگ، ۱۸۰ آهن و ۶۰۰ غذا", 900,
            StoreGrant(wood = 500, stone = 400, iron = 180, food = 600)),
        StoreProductSpec("shaansah_coins_treasury", "کاروان آذوقه", "۶۵۰ غذا و ۵۰ چوب برای پشتیبانی شهر", 300,
            StoreGrant(wood = 50, food = 650)),
        StoreProductSpec("shaansah_resource_chest", "بسته آهنگران", "۲۲۰ آهن و ۱۲۰ سنگ برای صنعت و ساخت‌وساز", 700,
            StoreGrant(stone = 120, iron = 220)),
        StoreProductSpec("shaansah_royal_army", "بسته سپاه سلطنتی", "۳ شمشیرزن و ۲ کماندار آماده نبرد", 1100,
            StoreGrant(swordsmen = 3, archers = 2)),
        StoreProductSpec("shaansah_weapon_arsenal", "زرادخانه شاهنشاهی", "یک سطح ارتقای دائمی قدرت سلاح ارتش؛ حداکثر سطح ۵", 1600,
            StoreGrant(weaponLevels = 1))
    )

    fun byId(productId: String): StoreProductSpec? = products.firstOrNull { it.productId == productId }

    fun offers(goldCoins: Int): List<StoreOffer> = products.map {
        StoreOffer(it.productId, it.titleFa, it.descriptionFa, it.goldCost, goldCoins >= it.goldCost)
    }
}
