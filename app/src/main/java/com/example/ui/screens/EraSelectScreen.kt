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
    onBack: () -> Unit,
    language: String = "fa"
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
                text = when (language) { "en" -> "Choose Historical Era"; "ar" -> "اختر الحقبة التاريخية"; else -> "انتخاب دوره تاریخی" },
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
            testTag = "select_era_achaemenid",
            language = language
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
            testTag = "select_era_sassanid",
            language = language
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
    testTag: String,
    language: String = "fa"
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(imageRes) else null
    val eraName = when (language) {
        "en" -> if (era == HistoricalEra.ACHAEMENID) "Achaemenid Empire" else "Sassanid Empire"
        "ar" -> if (era == HistoricalEra.ACHAEMENID) "الإمبراطورية الأخمينية" else "الإمبراطورية الساسانية"
        else -> era.titleFa
    }
    val localizedHighlights = when (language) {
        "en" -> if (era == HistoricalEra.ACHAEMENID) listOf("Persepolis and columned palaces", "Immortals and Persian archers", "Fast war chariots", "More starting resources for a thriving economy") else listOf("Stone palaces of Ctesiphon", "Heavy cavalry and armored riders", "Powerful war elephants", "More starting stone and iron for a strong fortress")
        "ar" -> if (era == HistoricalEra.ACHAEMENID) listOf("برسبوليس والقصور ذات الأعمدة", "الخلوديون والرماة الفرس", "عربات حربية سريعة", "موارد بداية أكثر لاقتصاد مزدهر") else listOf("قصور حجرية في قطسيفون", "فرسان ثقيلة ومدرعون", "فيلة حربية قوية", "حجر وحديد إضافيان لبناء حصن متين")
        else -> highlights
    }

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
                    text = when (language) { "en" -> if (era == HistoricalEra.ACHAEMENID) "Capital: Persepolis" else "Capital: Ctesiphon"; "ar" -> if (era == HistoricalEra.ACHAEMENID) "العاصمة: برسبوليس" else "العاصمة: قطسيفون"; else -> "پایتخت: ${era.capitalFa}" },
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
                    text = eraName,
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
            localizedHighlights.forEach { item ->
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
                Text(when (language) { "en" -> "Rule the $eraName"; "ar" -> "احكم $eraName"; else -> "فرمانروایی بر ${era.titleFa}" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
