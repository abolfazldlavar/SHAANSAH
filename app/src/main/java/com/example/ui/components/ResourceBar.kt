package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.GameHudState
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SteelIron
import com.example.ui.theme.StoneLight
import com.example.ui.theme.TimberWood
import com.example.ui.theme.TurquoiseLight
import com.example.ui.theme.WheatFood

@Composable
fun ResourceBar(
    hud: GameHudState,
    onTogglePause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenSave: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNight = hud.timeOfDay < 0.22f || hud.timeOfDay > 0.78f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianPanel.copy(alpha = 0.92f))
            .border(1.dp, BronzeBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Scrollable Resource Counters
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResourcePill(Icons.Rounded.Forest, hud.resources.wood.toString(), TimberWood, "چوب")
            ResourcePill(Icons.Rounded.Landscape, hud.resources.stone.toString(), StoneLight, "سنگ")
            ResourcePill(Icons.Rounded.Hardware, hud.resources.iron.toString(), SteelIron, "آهن")
            ResourcePill(Icons.Rounded.Agriculture, hud.resources.food.toString(), WheatFood, "غذا")
            ResourcePill(Icons.Rounded.MonetizationOn, hud.goldCoins.toString(), PersianGold, "سکه طلا")
            ResourcePill(Icons.Rounded.Groups, "${hud.population}/${hud.popCap}", TurquoiseLight, "جمعیت")

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = if (isNight) Icons.Rounded.NightlightRound else Icons.Rounded.WbSunny,
                    contentDescription = if (isNight) "شب" else "روز",
                    tint = if (isNight) TurquoiseLight else PersianGold,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "روز ${hud.dayNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentText,
                    fontSize = 11.sp
                )
            }
        }

        // Control action buttons (48.dp touch target preserved!)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onCycleSpeed,
                modifier = Modifier.testTag("speed_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "سرعت بازی",
                        tint = if (hud.speedMultiplier > 1) PersianGold else ParchmentText,
                        modifier = Modifier.size(20.dp)
                    )
                    if (hud.speedMultiplier > 1) {
                        Text(
                            text = "${hud.speedMultiplier}x",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = PersianGold,
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }
                }
            }
            IconButton(
                onClick = onTogglePause,
                modifier = Modifier.testTag("pause_button")
            ) {
                Icon(
                    imageVector = if (hud.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (hud.isPaused) "ادامه" else "توقف",
                    tint = if (hud.isPaused) PersianGold else ParchmentText,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onOpenSave,
                modifier = Modifier.testTag("save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = "ذخیره و بارگذاری",
                    tint = ParchmentText,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "تنظیمات",
                    tint = ParchmentText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ResourcePill(
    icon: ImageVector,
    value: String,
    accent: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = ParchmentText,
            fontSize = 11.5.sp
        )
    }
}
