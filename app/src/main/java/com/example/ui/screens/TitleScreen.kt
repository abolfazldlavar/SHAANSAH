package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.PersianGoldDark
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun TitleScreen(
    hasSavedGame: Boolean,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onOpenLoad: () -> Unit,
    onOpenSettings: () -> Unit,
    language: String = "fa"
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_title_hero_1798286196981)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianPanel)
    ) {
        // Full-bleed epic 16-bit pixel art Persepolis sunset key art
        AsyncImage(
            model = R.drawable.img_title_hero_1798286196981,
            contentDescription = "تخت جمشید در غروب آفتاب",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Atmospheric obsidian-lapis vignette gradient for crisp Persian typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x99131D33),
                        0.45f to Color(0x66191410),
                        1f to Color(0xEE140F0C)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Royal Emblem Badge
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (language) { "en" -> "ANCIENT PERSIA  •  OFFLINE PIXEL STRATEGY"; "ar" -> "بلاد فارس القديمة  •  استراتيجية دون اتصال"; else -> "ایران باستان  •  استراتژی پیکسلی آفلاین" },
                    style = MaterialTheme.typography.labelLarge,
                    color = TurquoiseLight,
                    modifier = Modifier
                        .background(Color(0xAA131D33), RoundedCornerShape(20.dp))
                        .border(1.dp, TurquoiseLight.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "شاهنشاه",
                    style = MaterialTheme.typography.displayLarge,
                    fontSize = 64.sp,
                    color = PersianGold
                )
                Text(
                    text = "SHAANSAH",
                    style = MaterialTheme.typography.titleLarge,
                    color = ParchmentText.copy(alpha = 0.9f),
                    letterSpacing = 6.sp
                )
            }

            // Bottom Command Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onNewGame,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PersianGold,
                        contentColor = ObsidianPanel
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("new_game_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(when (language) { "en" -> "Start New Game"; "ar" -> "بدء لعبة جديدة"; else -> "آغاز بازی جدید" }, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }

                if (hasSavedGame) {
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PersianGoldDark,
                            contentColor = ParchmentText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("continue_game_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(when (language) { "en" -> "Continue Latest Save"; "ar" -> "متابعة آخر حفظ"; else -> "ادامه آخرین ذخیره" }, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenLoad,
                        shape = RoundedCornerShape(12.dp),
                        border = ButtonDefaults.outlinedButtonBorder(true).copy(brush = SolidColor(BronzeBorder)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ObsidianPanel.copy(alpha = 0.78f),
                            contentColor = ParchmentText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("load_game_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(when (language) { "en" -> "Load"; "ar" -> "تحميل"; else -> "بارگذاری" }, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(12.dp),
                        border = ButtonDefaults.outlinedButtonBorder(true).copy(brush = SolidColor(BronzeBorder)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ObsidianPanel.copy(alpha = 0.78f),
                            contentColor = ParchmentText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("title_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(when (language) { "en" -> "Settings"; "ar" -> "الإعدادات"; else -> "تنظیمات" }, fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (language) { "en" -> "Achaemenid & Sassanid eras  •  15 buildings  •  Fully offline"; "ar" -> "العصر الأخميني والساساني  •  ١٥ مبنى  •  تعمل دون اتصال"; else -> "دو دوره هخامنشی و ساسانی  •  ۱۵ ساختمان  •  اجرای کاملاً آفلاین" },
                    style = MaterialTheme.typography.labelMedium,
                    color = SandstoneMuted
                )
            }
        }
    }
}
