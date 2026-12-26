const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const crypto = require("node:crypto");
const { google } = require("googleapis");

admin.initializeApp();
const db = admin.firestore();
const PLAY_SERVICE_ACCOUNT_JSON = defineSecret("PLAY_SERVICE_ACCOUNT_JSON");
const PACKAGE_NAME = "com.aistudio.shaansah.kprsaz";

// Product IDs and grants are authoritative on the server. Never accept reward amounts from the app.
const PRODUCTS = {
  shaansah_coins_pouch: { gold: 1200 },
  shaansah_coins_chest: { gold: 6500 },
  shaansah_coins_treasury: { gold: 15000 },
  shaansah_resource_chest: { wood: 500, stone: 400, iron: 180, food: 600 },
  shaansah_royal_army: { swordsmen: 3, archers: 2 },
  shaansah_weapon_arsenal: { weaponLevels: 1 }
};

function stablePurchaseId(token) {
  return crypto.createHash("sha256").update(token).digest("hex");
}

async function getPublisher() {
  const credentials = JSON.parse(PLAY_SERVICE_ACCOUNT_JSON.value());
  const auth = new google.auth.GoogleAuth({
    credentials,
    scopes: ["https://www.googleapis.com/auth/androidpublisher"]
  });
  return google.androidpublisher({ version: "v3", auth });
}

exports.verifyAndFulfillPlayPurchase = onCall(
  { secrets: [PLAY_SERVICE_ACCOUNT_JSON], enforceAppCheck: true },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in before purchasing.");
    const { productId, purchaseToken, packageName } = request.data || {};
    const grant = PRODUCTS[productId];
    if (!grant || typeof purchaseToken !== "string" || purchaseToken.length < 20) {
      throw new HttpsError("invalid-argument", "Invalid product or purchase token.");
    }
    if (packageName !== PACKAGE_NAME) {
      throw new HttpsError("failed-precondition", "Package name mismatch.");
    }

    const publisher = await getPublisher();
    const verification = await publisher.purchases.products.get({
      packageName: PACKAGE_NAME,
      productId,
      token: purchaseToken
    });
    const purchase = verification.data;
    if (purchase.purchaseState !== 0) {
      throw new HttpsError("failed-precondition", "Purchase is not completed.");
    }
    if (purchase.productId && purchase.productId !== productId) {
      throw new HttpsError("failed-precondition", "Product mismatch.");
    }

    const purchaseId = stablePurchaseId(purchaseToken);
    const receiptRef = db.collection("play_purchase_receipts").doc(purchaseId);
    const walletRef = db.collection("player_wallets").doc(request.auth.uid);
    const transactionResult = await db.runTransaction(async (tx) => {
      const existing = await tx.get(receiptRef);
      if (existing.exists) {
        const receipt = existing.data();
        if (receipt.uid !== request.auth.uid || receipt.productId !== productId) {
          throw new HttpsError("already-exists", "Receipt already belongs to another account.");
        }
        return { alreadyProcessed: true, grant: receipt.grant, purchaseId };
      }
      const walletSnapshot = await tx.get(walletRef);
      const oldWallet = walletSnapshot.exists ? walletSnapshot.data() : {};
      const nextWallet = {};
      for (const key of ["gold", "wood", "stone", "iron", "food", "swordsmen", "archers", "weaponLevels"]) {
        nextWallet[key] = (oldWallet[key] || 0) + (grant[key] || 0);
      }
      tx.set(walletRef, { ...nextWallet, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
      tx.create(receiptRef, {
        uid: request.auth.uid,
        productId,
        orderId: purchase.orderId || null,
        grant,
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });
      return { alreadyProcessed: false, grant, purchaseId };
    });

    // Consumables must be consumed so that Google Play permits a future repurchase.
    // Retry consumption on a repeated verification call if the first attempt was interrupted.
    if (purchase.consumptionState !== 1) {
      await publisher.purchases.products.consume({
        packageName: PACKAGE_NAME,
        productId,
        token: purchaseToken
      });
    }
    return transactionResult;
  }
);
