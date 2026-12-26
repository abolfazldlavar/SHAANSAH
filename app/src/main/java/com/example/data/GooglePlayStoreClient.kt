package com.example.data

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.example.game.model.StoreGrant
import ir.myket.billingclient.IabHelper
import ir.myket.billingclient.util.Inventory
import ir.myket.billingclient.util.Purchase
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Iranian marketplace billing adapter.
 *
 * The official Myket Billing Client supports Bazaar/Myket market flavors.
 * Purchases are signature-checked by IabHelper using the flavor's RSA public key,
 * then consumed before a consumable grant is delivered to the local game save.
 */
class IranMarketStoreClient(
    context: Context,
    private val onVerifiedGrant: (StoreGrant) -> Unit
) {
    private val appContext = context.applicationContext
    private val _offers = MutableStateFlow(
        StoreCatalog.products.map { spec ->
            StoreOffer(spec.productId, spec.titleFa, spec.descriptionFa, "در انتظار اتصال به فروشگاه", false)
        }
    )
    val offers: StateFlow<List<StoreOffer>> = _offers.asStateFlow()

    private val _status = MutableStateFlow("فروشگاه ${BuildConfig.STORE_NAME} آماده اتصال است.")
    val status: StateFlow<String> = _status.asStateFlow()
    private var helper: IabHelper? = null
    private var connected = false

    fun connect() {
        if (connected) {
            queryInventory()
            return
        }
        if (BuildConfig.IAB_PUBLIC_KEY.isBlank() || BuildConfig.IAB_PUBLIC_KEY.startsWith("YOUR_")) {
            _status.value = "کلید عمومی پرداخت ${BuildConfig.STORE_NAME} تنظیم نشده است؛ آن را در تنظیمات ساخت وارد کنید."
            return
        }
        runCatching {
            IabHelper(appContext, BuildConfig.IAB_PUBLIC_KEY).also { client ->
                client.enableDebugLogging(BuildConfig.DEBUG, "ShaansahBilling")
                helper = client
                client.startSetup { result ->
                    if (result.isSuccess) {
                        connected = true
                        _status.value = "اتصال به ${BuildConfig.STORE_NAME} برقرار شد."
                        queryInventory()
                    } else {
                        _status.value = "اتصال به فروشگاه ناموفق بود: ${result.message}"
                    }
                }
            }
        }.onFailure {
            _status.value = "راه‌اندازی پرداخت انجام نشد: ${it.localizedMessage ?: "خطای ناشناخته"}"
        }
    }

    fun refresh() {
        if (connected) queryInventory() else connect()
    }

    private fun queryInventory() {
        val client = helper ?: return
        client.queryInventoryAsync(true, StoreCatalog.products.map { it.productId }) { result, inventory ->
            if (!result.isSuccess || inventory == null) {
                _status.value = "دریافت محصولات فروشگاه ناموفق بود: ${result.message}"
                return@queryInventoryAsync
            }
            _offers.value = StoreCatalog.products.map { spec ->
                val details = inventory.getSkuDetails(spec.productId)
                StoreOffer(
                    spec.productId, spec.titleFa, spec.descriptionFa,
                    details?.price ?: "در پنل فروشگاه ثبت نشده",
                    details != null
                )
            }
            _status.value = if (_offers.value.any { it.available }) {
                "قیمت‌ها از ${BuildConfig.STORE_NAME} دریافت شدند."
            } else {
                "محصولی در پنل ${BuildConfig.STORE_NAME} ثبت نشده است."
            }

            // Recover a completed purchase if the app closed before consumption.
            StoreCatalog.products.forEach { spec ->
                val pending = inventory.getPurchase(spec.productId)
                if (pending != null) consumeAndGrant(pending)
            }
        }
    }

    fun buy(activity: Activity, productId: String) {
        val client = helper
        if (!connected || client == null) {
            _status.value = "فروشگاه متصل نیست؛ ابتدا قیمت‌ها را تازه‌سازی کنید."
            connect()
            return
        }
        if (StoreCatalog.byId(productId) == null) {
            _status.value = "شناسه محصول معتبر نیست."
            return
        }
        val payload = UUID.randomUUID().toString()
        client.launchPurchaseFlow(activity, productId, { result, purchase ->
            if (!result.isSuccess || purchase == null) {
                _status.value = if (result.message.contains("cancel", ignoreCase = true)) {
                    "خرید لغو شد."
                } else "خرید ناموفق بود: ${result.message}"
                return@launchPurchaseFlow
            }
            if (purchase.developerPayload != payload) {
                _status.value = "اعتبارسنجی اطلاعات سفارش ناموفق بود."
                return@launchPurchaseFlow
            }
            consumeAndGrant(purchase)
        }, payload)
    }

    private fun consumeAndGrant(purchase: Purchase) {
        val client = helper ?: return
        val product = StoreCatalog.byId(purchase.sku) ?: return
        client.consumeAsync(purchase) { consumed, result ->
            if (!result.isSuccess || consumed == null) {
                _status.value = "تأیید/مصرف خرید کامل نشد؛ برای جلوگیری از گم‌شدن خرید دوباره تلاش کنید."
                return@consumeAsync
            }
            val token = consumed.token
            if (token.isBlank()) {
                _status.value = "رسید خرید معتبر نیست و پاداشی اعمال نشد."
                return@consumeAsync
            }
            val purchaseId = sha256(token)
            val grant = when (product.productId) {
                "shaansah_coins_pouch" -> StoreGrant(purchaseId = purchaseId, gold = 1_200)
                "shaansah_coins_chest" -> StoreGrant(purchaseId = purchaseId, gold = 6_500)
                "shaansah_coins_treasury" -> StoreGrant(purchaseId = purchaseId, gold = 15_000)
                "shaansah_resource_chest" -> StoreGrant(
                    purchaseId = purchaseId, wood = 500, stone = 400, iron = 180, food = 600
                )
                "shaansah_royal_army" -> StoreGrant(
                    purchaseId = purchaseId, swordsmen = 3, archers = 2
                )
                "shaansah_weapon_arsenal" -> StoreGrant(purchaseId = purchaseId, weaponLevels = 1)
                else -> return@consumeAsync
            }
            onVerifiedGrant(grant)
            _status.value = "خرید در ${BuildConfig.STORE_NAME} تأیید شد و پاداش به بازی افزوده شد."
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun close() {
        runCatching { helper?.dispose() }
        helper = null
        connected = false
    }
}
