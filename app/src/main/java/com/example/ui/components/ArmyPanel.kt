package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.engine.SpriteSheetBank
import com.example.game.model.Faction
import com.example.game.model.GameHudState
import com.example.game.model.OrderType
import com.example.game.model.UnitType
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SteelIron
import com.example.ui.theme.TimberWood
import com.example.ui.theme.TurquoiseLight
import com.example.ui.theme.TurquoiseRoyal
import com.example.ui.theme.WheatFood

@Composable
fun ArmyPanel(
    hud: GameHudState,
    sprites: SpriteSheetBank,
    onTrainUnit: (UnitType) -> Unit,
    onSetOrderMode: (OrderType) -> Unit,
    onSelectAllArmy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val availableUnits = remember(hud.era) {
        UnitType.entries.filter { it.isAvailableIn(hud.era) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianPanel.copy(alpha = 0.94f))
            .border(1.5.dp, TurquoiseRoyal.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
            .padding(8.dp)
    ) {
        // Header + Tactical Orders row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OrderButton(
                    icon = Icons.Rounded.Groups,
                    label = "همه (${hud.armyCount})",
                    active = false,
                    accent = PersianGold,
                    onClick = onSelectAllArmy,
                    tag = "select_all_army_btn"
                )
                OrderButton(
                    icon = Icons.Rounded.DirectionsRun,
                    label = "حرکت",
                    active = hud.activeOrderMode == OrderType.MOVE,
                    accent = TurquoiseLight,
                    onClick = { onSetOrderMode(OrderType.MOVE) },
                    tag = "order_move_btn"
                )
                OrderButton(
                    icon = Icons.Rounded.TrackChanges,
                    label = "حمله",
                    active = hud.activeOrderMode == OrderType.ATTACK,
                    accent = CrimsonBanner,
                    onClick = { onSetOrderMode(OrderType.ATTACK) },
                    tag = "order_attack_btn"
                )
                OrderButton(
                    icon = Icons.Rounded.Shield,
                    label = "دفاع",
                    active = hud.activeOrderMode == OrderType.DEFEND,
                    accent = PersianGold,
                    onClick = { onSetOrderMode(OrderType.DEFEND) },
                    tag = "order_defend_btn"
                )
                OrderButton(
                    icon = Icons.Rounded.Security,
                    label = "دنبال‌کردن",
                    active = hud.activeOrderMode == OrderType.CHASE,
                    accent = Color(0xFFFF9800),
                    onClick = { onSetOrderMode(OrderType.CHASE) },
                    tag = "order_chase_btn"
                )
                OrderButton(
                    icon = Icons.Rounded.GppGood,
                    label = "محافظت",
                    active = hud.activeOrderMode == OrderType.GUARD,
                    accent = TurquoiseRoyal,
                    onClick = { onSetOrderMode(OrderType.GUARD) },
                    tag = "order_guard_btn"
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_army_panel")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "بستن منو",
                    tint = SandstoneMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Recruitment cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            availableUnits.forEach { ut ->
                val affordable = ut.cost.canAfford(hud.resources) && hud.population < hud.popCap
                val bmp = remember(ut, hud.era) { sprites.getUnit(ut, hud.era, Faction.PLAYER) }

                Column(
                    modifier = Modifier
                        .width(98.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (affordable) BronzeSurface else Color(0xFF211A16))
                        .border(1.dp, if (affordable) BronzeBorder else Color(0xFF3E3028), RoundedCornerShape(10.dp))
                        .clickable { onTrainUnit(ut) }
                        .padding(6.dp)
                        .testTag("train_unit_${ut.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PixelSpritePreview(
                        bitmap = bmp,
                        contentDescription = ut.eraLabelFa(hud.era),
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = ut.eraLabelFa(hud.era),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (affordable) ParchmentText else SandstoneMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "⚔${ut.attack}  ♥${ut.maxHp}",
                        fontSize = 9.5.sp,
                        color = SandstoneMuted
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ut.cost.wood > 0) CostTag("چ${ut.cost.wood}", TimberWood, hud.resources.wood >= ut.cost.wood)
                        if (ut.cost.iron > 0) CostTag("آ${ut.cost.iron}", SteelIron, hud.resources.iron >= ut.cost.iron)
                        if (ut.cost.food > 0) CostTag("غ${ut.cost.food}", WheatFood, hud.resources.food >= ut.cost.food)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else BronzeSurface)
            .border(1.dp, if (active) accent else BronzeBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = ParchmentText,
            fontSize = 11.sp
        )
    }
}
