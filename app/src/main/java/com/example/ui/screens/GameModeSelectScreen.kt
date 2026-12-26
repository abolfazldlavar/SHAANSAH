package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.CharacterStyle
import com.example.game.model.GameMode
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.LapisNight
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun GameModeSelectScreen(
    onContinue: (GameMode, CharacterStyle, Int) -> Unit,
    onBack: () -> Unit,
    language: String = "fa"
) {
    var selectedMode by remember { mutableStateOf(GameMode.CONQUEST) }
    var selectedStyle by remember { mutableStateOf(CharacterStyle.PERSIAN_RED) }
    var selectedStage by remember { mutableIntStateOf(1) }

    BackHandler { onBack() }

    Column(
        modifier = Modifier.fillMaxSize().background(LapisNight)
            .verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(when (language) { "en" -> "Choose Your Rule"; "ar" -> "اختر أسلوب حكمك"; else -> "شیوه فرمانروایی" }, color = PersianGold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(when (language) { "en" -> "Choose your game experience"; "ar" -> "اختر تجربة اللعب"; else -> "نوع تجربه خود را انتخاب کنید" }, color = SandstoneMuted, fontSize = 14.sp)

        GameMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (selected) BronzeSurface else ObsidianPanel)
                    .border(if (selected) 2.dp else 1.dp, if (selected) PersianGold else BronzeBorder, RoundedCornerShape(14.dp))
                    .clickable { selectedMode = mode }.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val modeTitle = when (language) {
                    "en" -> when (mode) { GameMode.SANDBOX -> "Sandbox"; GameMode.CONQUEST -> "Conquest"; GameMode.CAMPAIGN -> "Campaign" }
                    "ar" -> when (mode) { GameMode.SANDBOX -> "العالم المفتوح"; GameMode.CONQUEST -> "الفتح والحرب"; GameMode.CAMPAIGN -> "الحملة القصصية" }
                    else -> mode.titleFa
                }
                val modeDescription = when (language) {
                    "en" -> when (mode) { GameMode.SANDBOX -> "Build and expand without enemies"; GameMode.CONQUEST -> "Compete with rival lords and conquer lands"; GameMode.CAMPAIGN -> "Progress through increasingly difficult missions" }
                    "ar" -> when (mode) { GameMode.SANDBOX -> "ابنِ ووسّع إمبراطوريتك دون أعداء"; GameMode.CONQUEST -> "نافس اللوردات وافتح الأراضي"; GameMode.CAMPAIGN -> "مهام متدرجة الصعوبة" }
                    else -> mode.descriptionFa
                }
                Text(modeTitle, color = if (selected) PersianGold else ParchmentText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(modeDescription, color = SandstoneMuted, fontSize = 13.sp)
            }
        }

        if (selectedMode == GameMode.CAMPAIGN) {
            Text(when (language) { "en" -> "Choose Stage"; "ar" -> "اختر المرحلة"; else -> "انتخاب مرحله" }, color = TurquoiseLight, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                (1..5).forEach { stage ->
                    val active = selectedStage == stage
                    OutlinedButton(
                        onClick = { selectedStage = stage },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (active) PersianGold else ObsidianPanel,
                            contentColor = if (active) ObsidianPanel else ParchmentText
                        )
                    ) { Text("$stage") }
                }
            }
            Text(when (language) { "en" -> "Each stage brings stronger armies and enemy pressure."; "ar" -> "تزداد قوة الجيوش وضغط الأعداء في كل مرحلة."; else -> "هر مرحله با سپاه و فشار دشمن قوی‌تری همراه است." }, color = SandstoneMuted, fontSize = 12.sp)
        }

        Spacer(Modifier.height(4.dp))
        Text(when (language) { "en" -> "Ruler and Army Appearance"; "ar" -> "مظهر الحاكم والجيش"; else -> "ظاهر فرمانروا و لباس نیروها" }, color = TurquoiseLight, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        CharacterStyle.entries.forEach { style ->
            val active = selectedStyle == style
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (active) BronzeSurface else ObsidianPanel)
                    .border(1.dp, if (active) PersianGold else BronzeBorder, RoundedCornerShape(10.dp))
                    .clickable { selectedStyle = style }.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(if (active) "●  " else "○  ", color = PersianGold)
                Text(when (language) {
                    "en" -> when (style) { CharacterStyle.PERSIAN_RED -> "Persian Red"; CharacterStyle.ROYAL_BLUE -> "Royal Blue"; CharacterStyle.EMERALD -> "Emerald"; CharacterStyle.PURPLE -> "Purple"; CharacterStyle.GOLD -> "Golden" }
                    "ar" -> when (style) { CharacterStyle.PERSIAN_RED -> "الأحمر الفارسي"; CharacterStyle.ROYAL_BLUE -> "الأزرق الملكي"; CharacterStyle.EMERALD -> "الزمردي"; CharacterStyle.PURPLE -> "الأرجواني"; CharacterStyle.GOLD -> "الذهبي" }
                    else -> style.titleFa
                }, color = ParchmentText, fontSize = 14.sp)
            }
        }

        Button(
            onClick = { onContinue(selectedMode, selectedStyle, selectedStage) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel)
        ) {
            Text(when (language) { "en" -> "Continue to Era Selection"; "ar" -> "متابعة لاختيار الحقبة"; else -> "ادامه و انتخاب دوره تاریخی" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(when (language) { "en" -> "Back"; "ar" -> "رجوع"; else -> "بازگشت" }, color = ParchmentText)
        }
    }
}
