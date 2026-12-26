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
    goldCoins: Int,
    language: String = "fa",
    canReceiveArmy: Boolean = true,
    weaponTier: Int = 0,
    onBuy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val english = language == "en"
    val arabic = language == "ar"
    val title = when { english -> "ROYAL MARKET"; arabic -> "السوق الملكي"; else -> "بازار شاهنشاهی" }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(ObsidianPanel).border(1.5.dp, PersianGold, RoundedCornerShape(18.dp))
                .padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(title, color = PersianGold, fontWeight = FontWeight.Black, fontSize = 21.sp)
            Text(
                if (english) "Buy supplies, troops and upgrades with gold earned in your realm."
                else if (arabic) "اشترِ الإمدادات والجنود والترقيات بالذهب الذي تكسبه."
                else "خرید منابع، سرباز و ارتقا فقط با سکه‌هایی که در بازی به دست آورده‌اید.",
                color = SandstoneMuted, fontSize = 11.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(BronzeSurface).padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (english) "YOUR TREASURY" else if (arabic) "خزينتك" else "خزانه شما", color = ParchmentText)
                Text("$goldCoins سکه", color = PersianGold, fontWeight = FontWeight.Black)
            }
            offers.forEach { offer ->
                val blocked = (offer.productId.contains("army") && !canReceiveArmy) ||
                    (offer.productId.contains("weapon") && weaponTier >= 5)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                        .background(BronzeSurface).border(1.dp, BronzeBorder, RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(offer.titleFa, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(offer.descriptionFa, color = SandstoneMuted, fontSize = 10.sp)
                        Text(
                            if (blocked) {
                                if (offer.productId.contains("army")) "ظرفیت جمعیت کافی نیست" else "زرادخانه به حداکثر سطح رسیده است"
                            } else if (!offer.available) "سکه کافی نیست" else "${offer.goldCost} سکه طلا",
                            color = if (blocked) RubyDanger else PersianGold,
                            fontWeight = FontWeight.Bold, fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { onBuy(offer.productId) },
                        enabled = offer.available && !blocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PersianGold, contentColor = ObsidianPanel,
                            disabledContainerColor = BronzeBorder
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) { Text(if (english) "Buy" else if (arabic) "شراء" else "خرید", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                }
            }
            Text(status, color = TurquoiseLight, fontSize = 10.sp)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(if (english) "Close" else if (arabic) "إغلاق" else "بستن", color = PersianGold)
            }
        }
    }
}
