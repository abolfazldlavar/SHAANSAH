package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.engine.SpriteSheetBank
import com.example.game.model.Building
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.GameHudState
import com.example.game.model.UnitType
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.OliveValid
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.RubyDanger
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun SelectionInspector(
    hud: GameHudState,
    sprites: SpriteSheetBank,
    onUpgrade: () -> Unit,
    onRepair: () -> Unit,
    onDemolish: () -> Unit,
    onQuickTrain: (UnitType) -> Unit,
    modifier: Modifier = Modifier
) {
    val building: Building? = hud.selectedBuilding
    if (building != null) {
        val bmp = remember(building.type, building.era) {
            sprites.getBuilding(building.type, building.era, Faction.PLAYER)
        }
        val hpRatio = (building.hp / building.maxHp).coerceIn(0f, 1f)
        val upgCost = building.type.upgradeCost(building.level)
        val goldCost = building.type.goldUpgradeCost(building.level)

        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianPanel.copy(alpha = 0.94f))
                .border(1.5.dp, PersianGold.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelSpritePreview(
                bitmap = bmp,
                contentDescription = building.type.eraDisplayLabel(hud.era),
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = building.type.eraDisplayLabel(hud.era),
                        style = MaterialTheme.typography.titleMedium,
                        color = PersianGold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "سطح ${building.level} / ۲۰",
                        style = MaterialTheme.typography.labelSmall,
                        color = TurquoiseLight
                    )
                }
                Text(
                    text = building.type.descFa,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SandstoneMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { if (building.isConstructed) hpRatio else building.buildProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (building.isConstructed) OliveValid else PersianGold,
                    trackColor = BronzeSurface
                )
                Text(
                    text = if (building.isConstructed) "سلامتی: ${building.hp.toInt()} / ${building.maxHp.toInt()}"
                    else "در حال ساخت: ${(building.buildProgress * 100).toInt()}٪",
                    fontSize = 10.sp,
                    color = ParchmentText
                )
                if (building.type == BuildingType.PALACE && building.isConstructed && building.level < 20) {
                    Text(
                        text = if (hud.castleUpgradeBlockedBuildings == 0) "تمام ساختمان‌ها هم‌سطح‌اند؛ قلعه آماده ارتقاست."
                        else "ساخت‌وسازها را تکمیل و ${hud.castleUpgradeBlockedBuildings} ساختمان را به سطح ${building.level} برسانید.",
                        fontSize = 9.sp,
                        color = if (hud.castleUpgradeBlockedBuildings == 0) OliveValid else RubyDanger
                    )
                } else if (building.isConstructed && building.level < 20 && building.level >= hud.palaceLevel) {
                    Text(
                        text = "برای ارتقای این بنا، ابتدا قلعه را به سطح ${building.level + 1} برسانید.",
                        fontSize = 9.sp,
                        color = RubyDanger
                    )
                }
            }
            Spacer(Modifier.width(6.dp))

            // Contextual actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (building.type == BuildingType.PALACE && building.isConstructed) {
                    Button(
                        onClick = { onQuickTrain(UnitType.WORKER) },
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoiseLight, contentColor = ObsidianPanel),
                        modifier = Modifier.testTag("quick_train_worker"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+کارگر", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (building.canUpgrade) {
                    IconButton(
                        onClick = onUpgrade,
                        enabled = hud.selectedBuildingCanUpgrade,
                        modifier = Modifier.testTag("upgrade_building_btn")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "ارتقا", tint = if (hud.selectedBuildingCanUpgrade) PersianGold else SandstoneMuted, modifier = Modifier.size(20.dp))
                            Text("${upgCost.wood}چ ${upgCost.stone}س ${upgCost.iron}آ ${upgCost.food}غ", fontSize = 7.sp, color = PersianGold)
                            Text("$goldCost سکه", fontSize = 8.sp, color = if (hud.goldCoins >= goldCost) PersianGold else RubyDanger)
                        }
                    }
                }
                if (building.hp < building.maxHp - 1f && building.isConstructed) {
                    IconButton(
                        onClick = onRepair,
                        modifier = Modifier.testTag("repair_building_btn")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = "تعمیر", tint = OliveValid, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(
                    onClick = onDemolish,
                    modifier = Modifier.testTag("demolish_building_btn")
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "تخریب", tint = CrimsonBanner, modifier = Modifier.size(20.dp))
                }
            }
        }
    } else if (hud.selectedUnits.isNotEmpty()) {
        val count = hud.selectedUnits.size
        val first = hud.selectedUnits.first()
        val bmp = remember(first.type, first.era) { sprites.getUnit(first.type, first.era, Faction.PLAYER) }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianPanel.copy(alpha = 0.92f))
                .border(1.dp, TurquoiseLight.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelSpritePreview(
                bitmap = bmp,
                contentDescription = first.type.eraLabelFa(hud.era),
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (count == 1) first.type.eraLabelFa(hud.era) else "$count نیرو انتخاب شده",
                    style = MaterialTheme.typography.titleMedium,
                    color = TurquoiseLight,
                    fontSize = 13.sp
                )
                Text(
                    text = if (count == 1) "فرمان: ${first.order.labelFa}  |  سلامتی: ${first.hp.toInt()}/${first.maxHp.toInt()}"
                    else "برای حرکت یا حمله، روی زمین یا دشمن لمس کنید.",
                    fontSize = 11.sp,
                    color = SandstoneMuted
                )
            }
        }
    }
}
