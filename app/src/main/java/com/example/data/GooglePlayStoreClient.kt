package com.example.data

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.Purchase
import com.example.game.model.StoreGrant
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google Play one-time product client. Purchased entitlements are only applied after
 * the Firebase callable verifies the purchase token against Google Play Developer API.
 */
class GooglePlayStoreClient(
    context: Context,
    private val onVerifiedGrant: (StoreGrant) -> Unit
) : PurchasesUpdatedListener {
    private val appContext = context.applicationContext
    private val _offers = MutableStateFlow(
        StoreCatalog.products.map { spec ->
            StoreOffer(spec.productId, spec.titleFa, spec.descriptionFa, "در حال دریافت قیمت…", false)
        }
    )
    val offers: StateFlow<List<StoreOffer>> = _offers.asStateFlow()

    private val _status = MutableStateFlow("در حال اتصال به فروشگاه Google Play…")
    val status: StateFlow<String> = _status.asStateFlow()
    private val productDetails = mutableMapOf<String, ProductDetails>()

    private val billingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun connect() {
        if (billingClient.isReady) {
            queryProducts()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) queryProducts()
                else _status.value = "اتصال به فروشگاه برقرار نشد: ${result.debugMessage}"
            }
            override fun onBillingServiceDisconnected() {
                _status.value = "اتصال فروشگاه قطع شد؛ برای تلاش دوباره فروشگاه را باز کنید."
            }
        })
    }

    fun refresh() = connect()

    private fun queryProducts() {
        val requested = StoreCatalog.products.map { spec ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(spec.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(requested).build()
        billingClient.queryProductDetailsAsync(params) { result, queryResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _status.value = "دریافت فهرست فروشگاه ناموفق بود: ${result.debugMessage}"
                return@queryProductDetailsAsync
            }
            productDetails.clear()
            queryResult.productDetailsList.forEach { productDetails[it.productId] = it }
            _offers.value = StoreCatalog.products.map { spec ->
                val details = productDetails[spec.productId]
                val price = details?.oneTimePurchaseOfferDetails?.formattedPrice
                    ?: details?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                    ?: "در کنسول فروشگاه تعریف نشده"
                StoreOffer(spec.productId, spec.titleFa, spec.descriptionFa, price, details != null)
            }
            _status.value = if (productDetails.isEmpty()) {
                "محصولی در Google Play Console ثبت نشده است؛ شناسه‌ها را مطابق راهنمای فروشگاه ایجاد کنید."
            } else {
                "فروشگاه آماده است. قیمت‌ها از Google Play دریافت شده‌اند."
            }
        }
    }

    fun buy(activity: Activity, productId: String) {
        if (runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() == null) {
            _status.value = "برای خرید و ثبت امن دارایی‌ها ابتدا با حساب Google وارد شوید."
            return
        }
        val details = productDetails[productId]
        if (details == null) {
            _status.value = "این محصول فعلاً در فروشگاه فعال نیست."
            queryProducts()
            return
        }
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        if (!offerToken.isNullOrBlank()) productParamsBuilder.setOfferToken(offerToken)
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _status.value = "شروع پرداخت ناموفق بود: ${result.debugMessage}"
        } else {
            _status.value = "پنجره پرداخت Google Play باز شد."
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases.orEmpty().forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) verifyPurchase(purchase)
                    else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                        _status.value = "پرداخت در انتظار تکمیل است؛ تا تأیید نهایی چیزی به حساب اضافه نمی‌شود."
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> _status.value = "خرید لغو شد."
            else -> _status.value = "پرداخت انجام نشد: ${result.debugMessage}"
        }
    }

    private fun verifyPurchase(purchase: Purchase) {
        val productId = purchase.products.firstOrNull() ?: run {
            _status.value = "شناسه محصول در رسید خرید پیدا نشد."
            return
        }
        _status.value = "پرداخت دریافت شد؛ در حال اعتبارسنجی امن رسید…"
        val payload = hashMapOf(
            "productId" to productId,
            "purchaseToken" to purchase.purchaseToken,
            "packageName" to appContext.packageName
        )
        val verificationTask = runCatching {
            FirebaseFunctions.getInstance().getHttpsCallable("verifyAndFulfillPlayPurchase").call(payload)
        }.getOrElse { error ->
            _status.value = "تنظیمات Firebase کامل نیست: ${error.localizedMessage ?: "خطای اتصال"}"
            return
        }
        verificationTask.addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val grantMap = data?.get("grant") as? Map<*, *>
                if (grantMap == null) {
                    _status.value = "سرور رسید را تأیید نکرد؛ دارایی به حساب اضافه نشد."
                    return@addOnSuccessListener
                }
                val grant = StoreGrant(
                    purchaseId = data?.get("purchaseId") as? String ?: "",
                    gold = grantMap.number("gold"),
                    wood = grantMap.number("wood"),
                    stone = grantMap.number("stone"),
                    iron = grantMap.number("iron"),
                    food = grantMap.number("food"),
                    swordsmen = grantMap.number("swordsmen"),
                    archers = grantMap.number("archers"),
                    weaponLevels = grantMap.number("weaponLevels")
                )
                onVerifiedGrant(grant)
                _status.value = "خرید تأیید شد و دارایی‌ها به امپراتوری اضافه شدند."
            }
            .addOnFailureListener { error ->
                _status.value = "اعتبارسنجی خرید انجام نشد: ${error.localizedMessage ?: "خطای سرور"}"
            }
    }

    fun close() {
        if (billingClient.isReady) billingClient.endConnection()
    }

    private fun Map<*, *>.number(key: String): Int = (this[key] as? Number)?.toInt() ?: 0
}
