package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.StoreOffer
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.RubyDanger
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun StoreDialog(
    offers: List<StoreOffer>,
    status: String,
    language: String = "fa",
    canReceiveArmy: Boolean = true,
    weaponTier: Int = 0,
    onBuy: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val english = language == "en"
    val arabic = language == "ar"
    val title = when { english -> "ROYAL MARKET"; arabic -> "السوق الملكي"; else -> "بازار شاهنشاهی" }
    val subtitle = when {
        english -> "Treasury, supplies, soldiers and weapons"
        arabic -> "الخزينة والموارد والجنود والأسلحة"
        else -> "خزانه، منابع، سربازان و زرادخانه"
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(ObsidianPanel).border(1.5.dp, PersianGold, RoundedCornerShape(18.dp))
                .padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(title, color = PersianGold, fontWeight = FontWeight.Black, fontSize = 21.sp)
            Text(subtitle, color = SandstoneMuted, fontSize = 12.sp)
            StoreSectionTitle(if (english) "GOLD COINS" else if (arabic) "العملات الذهبية" else "سکه‌های طلا")
            offers.filter { it.productId.contains("coins_") }.forEach { StoreOfferCard(it, language, canReceiveArmy, weaponTier, onBuy) }
            StoreSectionTitle(if (english) "RESOURCE CHESTS" else if (arabic) "صناديق الموارد" else "صندوقچه منابع")
            offers.filter { it.productId.contains("resource_") }.forEach { StoreOfferCard(it, language, canReceiveArmy, weaponTier, onBuy) }
            StoreSectionTitle(if (english) "ARMY & WEAPONS" else if (arabic) "الجيش والأسلحة" else "ارتش و سلاح")
            offers.filter { it.productId.contains("army") || it.productId.contains("weapon") }.forEach { StoreOfferCard(it, language, canReceiveArmy, weaponTier, onBuy) }
            Spacer(Modifier.height(2.dp))
            Text(status, color = TurquoiseLight, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                    Text(if (english) "Refresh prices" else if (arabic) "تحديث الأسعار" else "به‌روزرسانی قیمت‌ها", color = PersianGold)
                }
                Button(onClick = onDismiss, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel)) {
                    Text(if (english) "Close" else if (arabic) "إغلاق" else "بستن", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StoreSectionTitle(text: String) {
    Text(text, color = TurquoiseLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
}

@Composable
private fun StoreOfferCard(offer: StoreOffer, language: String, canReceiveArmy: Boolean, weaponTier: Int, onBuy: (String) -> Unit) {
    val limitReached = (offer.productId.contains("army") && !canReceiveArmy) ||
        (offer.productId.contains("weapon") && weaponTier >= 5)
    val english = language == "en"
    val arabic = language == "ar"
    val title = when (language) {
        "en" -> when {
            offer.productId.contains("pouch") -> "Coin Pouch"
            offer.productId.contains("chest") && offer.productId.contains("coins") -> "Coin Chest"
            offer.productId.contains("treasury") -> "Royal Treasury"
            offer.productId.contains("resource") -> "Resource Chest"
            offer.productId.contains("army") -> "Royal Army"
            else -> "Imperial Arsenal"
        }
        "ar" -> when {
            offer.productId.contains("pouch") -> "كيس العملات"
            offer.productId.contains("chest") && offer.productId.contains("coins") -> "صندوق العملات"
            offer.productId.contains("treasury") -> "الخزينة الملكية"
            offer.productId.contains("resource") -> "صندوق الموارد"
            offer.productId.contains("army") -> "الجيش الملكي"
            else -> "ترسانة الإمبراطورية"
        }
        else -> offer.titleFa
    }
    val description = when (language) {
        "en" -> when {
            offer.productId.contains("pouch") -> "1,200 gold coins"
            offer.productId.contains("chest") && offer.productId.contains("coins") -> "6,500 gold coins"
            offer.productId.contains("treasury") -> "15,000 gold coins"
            offer.productId.contains("resource") -> "Wood, stone, iron and food supplies"
            offer.productId.contains("army") -> "3 swordsmen and 2 archers"
            else -> "Permanently increase army weapon tier"
        }
        "ar" -> when {
            offer.productId.contains("pouch") -> "١٢٠٠ قطعة ذهبية"
            offer.productId.contains("chest") && offer.productId.contains("coins") -> "٦٥٠٠ قطعة ذهبية"
            offer.productId.contains("treasury") -> "١٥٠٠٠ قطعة ذهبية"
            offer.productId.contains("resource") -> "خشب وحجر وحديد وطعام"
            offer.productId.contains("army") -> "٣ سيافين وراميان"
            else -> "زيادة دائمة في مستوى أسلحة الجيش"
        }
        else -> offer.descriptionFa
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
            .background(BronzeSurface).border(1.dp, BronzeBorder, RoundedCornerShape(11.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(description, color = SandstoneMuted, fontSize = 10.sp)
            if (limitReached) Text(if (offer.productId.contains("army")) "ظرفیت جمعیت کافی نیست" else "زرادخانه به حداکثر سطح رسیده است", color = RubyDanger, fontSize = 9.sp)
            Text(offer.formattedPrice, color = if (offer.available) PersianGold else RubyDanger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Button(onClick = { onBuy(offer.productId) }, enabled = offer.available && !limitReached,
            colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel, disabledContainerColor = BronzeBorder),
            shape = RoundedCornerShape(8.dp)) {
            Text(if (english) "Buy" else if (arabic) "شراء" else "خرید", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}
