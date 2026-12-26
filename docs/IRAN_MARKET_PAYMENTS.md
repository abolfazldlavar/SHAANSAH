# پرداخت درون‌بازی شاهنشاه برای کافه‌بازار و مایکت

## پیاده‌سازی فعلی
- دو Gradle flavor با نام‌های `bazaar` و `myket` ایجاد شده‌اند.
- هر دو flavor از SDK رسمی Myket Billing Client نسخه `2.2` با معماری multi-store استفاده می‌کنند؛ تنظیمات service package، bind action و permission برای هر مارکت جداست.
- `IranMarketStoreClient` اتصال، دریافت قیمت محصولات، خرید، بازیابی خریدهای مصرف‌نشده و consume را مدیریت می‌کند.
- SDK با کلید RSA عمومی مختص همان مارکت امضای خرید را در کلاینت بررسی می‌کند. پاداش بسته‌های مصرف‌شدنی فقط پس از موفقیت consume تحویل داده می‌شود.
- قیمت‌ها از SKU details فروشگاه دریافت می‌شوند؛ قیمت hard-coded در UI وجود ندارد.
- شش شناسه محصول قبلی حفظ شده‌اند.

## منابع رسمی
- [Myket Billing Client SDK و راهنمای multi-store](https://github.com/myketstore/billing-sample-android)
- [Poolakey کافه‌بازار](https://github.com/cafebazaar/Poolakey) (SDK جایگزین رسمی بازار؛ در این پیاده‌سازی از مسیر multi-store SDK مایکت استفاده شده است.)

## کلیدهای عمومی
کلیدها محرمانه نیستند، اما باید دقیقاً از پنل همان مارکت گرفته شوند و با flavor متناظر ساخته شوند. کلید واقعی را در مخزن عمومی commit نکنید.

- Gradle property یا environment variable: `BAZAAR_IAB_PUBLIC_KEY`
- Gradle property یا environment variable: `MYKET_IAB_PUBLIC_KEY`

نمونه ساخت محلی:

```bash
./gradlew assembleBazaarRelease -PBAZAAR_IAB_PUBLIC_KEY=BASE64_PUBLIC_KEY
./gradlew assembleMyketRelease -PMYKET_IAB_PUBLIC_KEY=BASE64_PUBLIC_KEY
```

برای CI از GitHub Actions Secrets و متغیرهای محیطی استفاده کنید. اگر کلید خالی باشد، پرداخت عمداً غیرفعال می‌ماند.

## SKUها
- `shaansah_coins_pouch`
- `shaansah_coins_chest`
- `shaansah_coins_treasury`
- `shaansah_resource_chest`
- `shaansah_royal_army`
- `shaansah_weapon_arsenal`

هر SKU باید در پنل هر دو مارکت با همین شناسه، نوع محصول مصرف‌شدنی و قیمت واقعی تعریف شود.

## محدودیت امنیتی مهم
در این نسخه امضای خرید توسط SDK در دستگاه بررسی می‌شود و مصرف خرید پیش از اعطای پاداش انجام می‌گیرد. **اعتبارسنجی سمت سرور و کیف پول مرجع ابری برای رسیدهای بازار/مایکت هنوز پیاده‌سازی نشده است.** بنابراین این مرحله اتصال اولیه SDK است، نه زیرساخت ضدتقلب کامل یا خرید زنده. برای انتشار عمومی باید API سمت سرور هر مارکت، ثبت یکتای رسید، اتصال دارایی‌ها به حساب بازیکن و بازیابی بین دستگاه‌ها تکمیل و تست شود.

## CI
Workflow هر دو variant را جداگانه تست و assemble می‌کند:
- `testBazaarDebugUnitTest`
- `testMyketDebugUnitTest`
- `assembleBazaarDebug`
- `assembleMyketDebug`

ساخت موفق فقط پس از سبز شدن GitHub Actions قابل اعلام است.
