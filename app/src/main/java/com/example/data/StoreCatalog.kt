package com.example.data

data class StoreProductSpec(
    val productId: String,
    val titleFa: String,
    val descriptionFa: String,
    val category: String
)

data class StoreOffer(
    val productId: String,
    val titleFa: String,
    val descriptionFa: String,
    val formattedPrice: String,
    val available: Boolean
)

object StoreCatalog {
    val products = listOf(
        StoreProductSpec("shaansah_coins_pouch", "کیسه سکه", "۱۲۰۰ سکه طلای شاهنشاهی", "سکه"),
        StoreProductSpec("shaansah_coins_chest", "صندوقچه سکه", "۶۵۰۰ سکه طلا با ارزش خرید بهتر", "سکه"),
        StoreProductSpec("shaansah_coins_treasury", "خزانه سلطنتی", "۱۵۰۰۰ سکه طلا برای توسعه امپراتوری", "سکه"),
        StoreProductSpec("shaansah_resource_chest", "صندوقچه منابع", "۵۰۰ چوب، ۴۰۰ سنگ، ۱۸۰ آهن و ۶۰۰ غذا", "منابع"),
        StoreProductSpec("shaansah_royal_army", "بسته سپاه سلطنتی", "۳ شمشیرزن و ۲ کماندار آماده نبرد", "ارتش"),
        StoreProductSpec("shaansah_weapon_arsenal", "زرادخانه شاهنشاهی", "یک سطح ارتقای دائمی قدرت سلاح ارتش؛ حداکثر سطح ۵", "سلاح")
    )

    fun byId(productId: String): StoreProductSpec? = products.firstOrNull { it.productId == productId }
}
