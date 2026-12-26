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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun SettingsDialog(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onDismiss: () -> Unit,
    googleAccountStatus: String = "حساب گوگل متصل نیست",
    onGoogleSignIn: () -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianPanel)
                .border(1.5.dp, TurquoiseLight.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                .padding(18.dp)
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "تنظیمات بازی",
                style = MaterialTheme.typography.headlineMedium,
                color = PersianGold,
                fontSize = 20.sp
            )
            Spacer(Modifier.height(12.dp))

            Text("کیفیت گرافیک", color = PersianGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            val quality = GraphicsQuality.fromId(settings.graphicsQuality)
            Button(onClick = {
                val next = GraphicsQuality.entries[(GraphicsQuality.entries.indexOf(quality) + 1) % GraphicsQuality.entries.size]
                onUpdate { it.copy(graphicsQuality = next.id) }
            }, colors = ButtonDefaults.buttonColors(containerColor = BronzeBorder, contentColor = ParchmentText), modifier = Modifier.fillMaxWidth()) {
                Text("${quality.labelFa}  •  لمس برای تغییر")
            }

            Text("زبان بازی", color = PersianGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            val languages = listOf("fa" to "فارسی", "en" to "English", "ar" to "العربية")
            val languageIndex = languages.indexOfFirst { it.first == settings.language }.coerceAtLeast(0)
            Button(onClick = { onUpdate { it.copy(language = languages[(languageIndex + 1) % languages.size].first) } }, colors = ButtonDefaults.buttonColors(containerColor = BronzeBorder, contentColor = ParchmentText), modifier = Modifier.fillMaxWidth()) {
                Text("${languages[languageIndex].second}  •  لمس برای تغییر")
            }

            Text("حساب کاربری", color = PersianGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(googleAccountStatus, color = SandstoneMuted, fontSize = 11.sp)
            Button(onClick = onGoogleSignIn, colors = ButtonDefaults.buttonColors(containerColor = TurquoiseLight, contentColor = ObsidianPanel), modifier = Modifier.fillMaxWidth()) {
                Text("ورود / اتصال با حساب Google", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))

            SettingToggleRow(
                title = "موسیقی سنتی ایران باستان",
                checked = settings.musicEnabled,
                onCheckedChange = { onUpdate { s -> s.copy(musicEnabled = it) } },
                tag = "toggle_music"
            )
            Slider(
                value = settings.musicVolume,
                onValueChange = { onUpdate { s -> s.copy(musicVolume = it) } },
                enabled = settings.musicEnabled,
                colors = SliderDefaults.colors(thumbColor = PersianGold, activeTrackColor = PersianGold)
            )

            SettingToggleRow(
                title = "افکت‌های صوتی نبرد و ساخت‌وساز",
                checked = settings.sfxEnabled,
                onCheckedChange = { onUpdate { s -> s.copy(sfxEnabled = it) } },
                tag = "toggle_sfx"
            )
            Slider(
                value = settings.sfxVolume,
                onValueChange = { onUpdate { s -> s.copy(sfxVolume = it) } },
                enabled = settings.sfxEnabled,
                colors = SliderDefaults.colors(thumbColor = TurquoiseLight, activeTrackColor = TurquoiseLight)
            )

            SettingToggleRow(
                title = "نمایش جوی‌استیک حرکت دوربین",
                checked = settings.showJoystick,
                onCheckedChange = { onUpdate { s -> s.copy(showJoystick = it) } },
                tag = "toggle_joystick"
            )

            Spacer(Modifier.height(6.dp))
            Text(
                text = "سرعت حرکت دوربین: ${(settings.cameraSpeed * 100).toInt()}٪",
                style = MaterialTheme.typography.bodyMedium,
                color = SandstoneMuted
            )
            Slider(
                value = settings.cameraSpeed,
                onValueChange = { onUpdate { s -> s.copy(cameraSpeed = it) } },
                valueRange = 0.5f..1.8f,
                colors = SliderDefaults.colors(thumbColor = PersianGold, activeTrackColor = BronzeBorder)
            )

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("تأیید و بازگشت", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = ParchmentText, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianPanel,
                checkedTrackColor = PersianGold
            )
        )
    }
}
