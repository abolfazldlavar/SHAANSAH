# شاهنشاه — بازار درون‌بازی و پرداخت امن

## محتوای فروشگاه
Create these one-time products in Google Play Console using these exact product IDs. Product names and descriptions shown to players are localized in the app; the actual price is fetched from Google Play and is never hard-coded.

| Product ID | Server-side reward |
|---|---|
| `shaansah_coins_pouch` | 1,200 gold coins |
| `shaansah_coins_chest` | 6,500 gold coins |
| `shaansah_coins_treasury` | 15,000 gold coins |
| `shaansah_resource_chest` | 500 wood, 400 stone, 180 iron, 600 food |
| `shaansah_royal_army` | 3 swordsmen and 2 archers |
| `shaansah_weapon_arsenal` | +1 permanent weapon tier (maximum tier 5) |

All products are consumable one-time products. The server owns the reward table; the Android app cannot submit custom reward amounts.

## In-game gold economy
- New empires start with 650 gold coins.
- At each new in-game day, the treasury receives 45 + 3 per population + 35 per captured village.
- Capturing a neutral village awards 250 gold coins.
- A captured village pays 15 gold coins with its periodic tribute.
- Upgrading any building or the main palace consumes wood, stone, iron and food as before, plus gold.
- Gold upgrade cost for level L is `35 + 24L + 4L²`; the palace multiplier is 2.4x.
- Every successful palace level-up also grants an additional gold reward of `150 + 75 × new palace level`, alongside the existing resource reward.
- Weapon arsenal tiers increase player army damage by 8% per tier, capped at five tiers.

## Android payment flow
- Google Play Billing Library 9.2.1 retrieves localized prices and launches the Play purchase UI.
- The player must be signed into the game's Google/Firebase account before buying.
- The app sends product ID and purchase token to the callable Firebase Function `verifyAndFulfillPlayPurchase`.
- The function verifies the purchase through Google Play Developer API, checks the exact app package, uses a Firestore receipt ledger to prevent double fulfillment, records the account wallet and consumes the one-time product.
- The game applies the returned grant only after server verification and records the purchase ID in local saves to prevent replay.
- Pending or failed purchases never grant game assets.

## Required owner setup before real payments work
1. Create/register the Android app in Google Play Console with package `com.aistudio.shaansah.kprsaz`.
2. Publish a Billing-enabled build to an internal testing track. Configure the six one-time products above with active status and prices.
3. Link a Google Payments profile to the Play developer account.
4. Create a Google Cloud service account with the required Google Play Android Developer API access; grant it access to the app in Play Console.
5. Store the service account JSON as a Firebase Functions secret, never in Git:
   `firebase functions:secrets:set PLAY_SERVICE_ACCOUNT_JSON`
6. Deploy the callable:
   `firebase deploy --only functions:verifyAndFulfillPlayPurchase`
7. Add the Android app to Firebase and configure `app/google-services.json`, enable Google Authentication, and configure the OAuth web client ID as described in `docs/GOOGLE_SIGN_IN_SETUP.md`.
8. Test purchases using license testers and the internal testing track before public release.

## Important boundaries
- The repository contains the Android billing flow and server verification source, but it does not contain the owner's Firebase project, Google Play Console products, payments profile, or service-account credentials. Real payments cannot succeed until those external owner steps are completed.
- The Firestore wallet is an account-side audit/entitlement ledger. Full authoritative cross-device synchronization of gameplay balances and purchases is a separate feature; current gameplay balances are stored in the local save slot.
- This is a Google Play payment implementation. If the game is distributed as a direct APK or through a non-Play marketplace, choose a supported payment provider and implement its server-side callback/verification separately. Do not collect card details in the game client.
