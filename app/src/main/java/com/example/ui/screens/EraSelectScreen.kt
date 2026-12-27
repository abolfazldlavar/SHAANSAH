package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.model.HistoricalEra
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.LapisNight
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun EraSelectScreen(
    onSelectEra: (HistoricalEra) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(LapisNight, ObsidianPanel))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("era_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "بازگشت",
                    tint = ParchmentText
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "انتخاب دوره تاریخی",
                style = MaterialTheme.typography.headlineMedium,
                color = PersianGold
            )
        }

        Spacer(Modifier.height(14.dp))

        EraCard(
            era = HistoricalEra.ACHAEMENID,
            imageRes = R.drawable.img_era_achaemenid_1798286196548,
            highlights = listOf(
                "تخت جمشید و کاخ‌های ستون‌دار",
                "سربازان جاویدان و کمانداران پارسی",
                "ارابه‌های جنگی پرسرعت",
                "منابع آغازین بیشتر برای اقتصاد شکوفا"
            ),
            accent = PersianGold,
            onChoose = { onSelectEra(HistoricalEra.ACHAEMENID) },
            testTag = "select_era_achaemenid"
        )

        Spacer(Modifier.height(16.dp))

        EraCard(
            era = HistoricalEra.SASSANID,
            imageRes = R.drawable.img_era_sassanid_1798286197111,
            highlights = listOf(
                "کاخ‌های سنگی تیسفون با گنبد فیروزه‌ای",
                "سواره‌نظام سنگین و سواران زره‌پوش",
                "فیل‌های جنگی سهمگین با آسیب منطقه‌ای",
                "سنگ و آهن آغازین بیشتر برای قلعه استوار"
            ),
            accent = TurquoiseLight,
            onChoose = { onSelectEra(HistoricalEra.SASSANID) },
            testTag = "select_era_sassanid"
        )

        Spacer(Modifier.height(16.dp))
        EraCard(
            era = HistoricalEra.PARTHIAN,
            imageRes = R.drawable.img_era_parthian_1798312735686,
            highlights = listOf(
                "پایتخت صددروازه و دژهای کاروانی",
                "سواره‌نظام تندرو و تیراندازی از پشت اسب",
                "یورش سریع و عقب‌نشینی تاکتیکی",
                "اسب و چوب بیشتر برای گسترش سواره‌نظام"
            ),
            accent = Color(0xFFE06055),
            onChoose = { onSelectEra(HistoricalEra.PARTHIAN) },
            testTag = "select_era_parthian"
        )

        Spacer(Modifier.height(16.dp))
        EraCard(
            era = HistoricalEra.MEDIAN,
            imageRes = R.drawable.img_era_median_1798312735998,
            highlights = listOf(
                "دژ کوهستانی هگمتانه",
                "نیزه‌داران مقاوم و نگهبانان سنگین",
                "زمین‌های مرتفع و مسیرهای دفاعی",
                "سنگ بیشتر برای استحکامات آغازین"
            ),
            accent = Color(0xFF34D399),
            onChoose = { onSelectEra(HistoricalEra.MEDIAN) },
            testTag = "select_era_median"
        )

        Spacer(Modifier.height(16.dp))
        EraCard(
            era = HistoricalEra.ELAMITE,
            imageRes = R.drawable.img_era_elamite_1798312735530,
            highlights = listOf(
                "زیگورات چغازنبیل و شهر کهن شوش",
                "کمانداران آموزش‌دیده و نگهبانان معابد",
                "تجارت منابع و توسعه شهر",
                "اقتصاد آغازین متعادل برای ساخت‌وساز"
            ),
            accent = Color(0xFFF59E0B),
            onChoose = { onSelectEra(HistoricalEra.ELAMITE) },
            testTag = "select_era_elamite"
        )
    }
}

@Composable
private fun EraCard(
    era: HistoricalEra,
    imageRes: Int,
    highlights: List<String>,
    accent: androidx.compose.ui.graphics.Color,
    onChoose: () -> Unit,
    testTag: String
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(imageRes) else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BronzeSurface)
            .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(onClick = onChoose)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            AsyncImage(
                model = imageRes,
                contentDescription = era.titleFa,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianPanel.copy(alpha = 0.85f))
                    .border(1.dp, accent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "پایتخت: ${era.capitalFa}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = era.titleFa,
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent
                )
                Text(
                    text = era.subtitleFa,
                    style = MaterialTheme.typography.labelMedium,
                    color = SandstoneMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            highlights.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentText,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onChoose,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianPanel),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("فرمانروایی بر ${era.titleFa}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
