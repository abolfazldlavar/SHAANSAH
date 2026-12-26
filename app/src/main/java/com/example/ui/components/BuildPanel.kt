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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.engine.SpriteSheetBank
import com.example.game.model.BuildingCategory
import com.example.game.model.CityBuildingType
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.GameHudState
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.RubyDanger
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SteelIron
import com.example.ui.theme.StoneLight
import com.example.ui.theme.TimberWood

@Composable
fun BuildPanel(
    hud: GameHudState,
    sprites: SpriteSheetBank,
    onSelectBuilding: (BuildingType) -> Unit,
    onSelectCityBuilding: (CityBuildingType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<BuildingCategory?>(null) }
    var showCityBuildings by remember { mutableStateOf(false) }
    val buildings = remember(selectedCategory) {
        if (selectedCategory == null) BuildingType.entries
        else BuildingType.entries.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianPanel.copy(alpha = 0.94f))
            .border(1.5.dp, PersianGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(8.dp)
    ) {
        // Category filter row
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
                CategoryChip(
                    label = "قلعه و اقتصاد",
                    selected = !showCityBuildings,
                    onClick = { showCityBuildings = false; selectedCategory = null }
                )
                CategoryChip(
                    label = "خدمات شهری (${CityBuildingType.entries.size})",
                    selected = showCityBuildings,
                    onClick = { showCityBuildings = true }
                )
                if (!showCityBuildings) BuildingCategory.entries.forEach { cat ->
                    CategoryChip(
                        label = cat.labelFa,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_build_panel")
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
        Text(
            text = "سطح قلعه اصلی: ${hud.palaceLevel} از ۲۰",
            style = MaterialTheme.typography.labelSmall,
            color = PersianGold
        )

        // Scrollable fort / economy buildings or civic service buildings.
        if (showCityBuildings) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CityBuildingType.entries.forEach { type ->
                    val affordable = type.cost.canAfford(hud.resources) && hud.goldCoins >= type.goldCost
                    val selected = hud.placementCityBuilding == type
                    Column(
                        modifier = Modifier.width(116.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) PersianGold.copy(alpha = 0.24f) else BronzeSurface)
                            .border(1.dp, if (selected) PersianGold else BronzeBorder, RoundedCornerShape(10.dp))
                            .clickable(enabled = affordable) { onSelectCityBuilding(type) }
                            .padding(7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(type.labelFa, color = if (affordable) ParchmentText else SandstoneMuted,
                            fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(type.descriptionFa, color = SandstoneMuted, fontSize = 9.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("🪙 ${type.goldCost}", color = if (hud.goldCoins >= type.goldCost) PersianGold else RubyDanger,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (type.cost.wood > 0) CostTag("چ${type.cost.wood}", TimberWood, hud.resources.wood >= type.cost.wood)
                            if (type.cost.stone > 0) CostTag("س${type.cost.stone}", StoneLight, hud.resources.stone >= type.cost.stone)
                            if (type.cost.iron > 0) CostTag("آ${type.cost.iron}", SteelIron, hud.resources.iron >= type.cost.iron)
                            if (type.cost.food > 0) CostTag("غ${type.cost.food}", SandstoneMuted, hud.resources.food >= type.cost.food)
                        }
                    }
                }
            }
        } else Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            buildings.forEach { type ->
                val affordable = type.cost.canAfford(hud.resources)
                val palaceAlreadyExists = type == BuildingType.PALACE && hud.hasMainPalace
                val locked = type.requiredCastleLevel > hud.palaceLevel || palaceAlreadyExists
                val isSelected = hud.placementBuilding == type
                val bmp = remember(type, hud.era) { sprites.getBuilding(type, hud.era, Faction.PLAYER) }

                Column(
                    modifier = Modifier
                        .width(106.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isSelected -> PersianGold.copy(alpha = 0.24f)
                                locked -> Color(0xFF171310)
                                affordable -> BronzeSurface
                                else -> Color(0xFF211A16)
                            }
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) PersianGold else if (locked) Color(0xFF55463A) else if (affordable) BronzeBorder else Color(0xFF3E3028),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !locked) { onSelectBuilding(type) }
                        .padding(6.dp)
                        .testTag("build_card_${type.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PixelSpritePreview(
                        bitmap = bmp,
                        contentDescription = type.eraDisplayLabel(hud.era),
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = type.eraDisplayLabel(hud.era),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (locked || !affordable) SandstoneMuted else ParchmentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    if (palaceAlreadyExists) {
                        Text("قلعه اصلی موجود است", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SandstoneMuted)
                    } else if (locked) {
                        Text(
                            text = "قفل: قلعه سطح ${type.requiredCastleLevel}",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = RubyDanger,
                            maxLines = 1
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (type.cost.wood > 0) CostTag("چ${type.cost.wood}", TimberWood, hud.resources.wood >= type.cost.wood)
                            if (type.cost.stone > 0) CostTag("س${type.cost.stone}", StoneLight, hud.resources.stone >= type.cost.stone)
                            if (type.cost.iron > 0) CostTag("آ${type.cost.iron}", SteelIron, hud.resources.iron >= type.cost.iron)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) ObsidianPanel else ParchmentText,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) PersianGold else BronzeSurface)
            .border(1.dp, if (selected) PersianGold else BronzeBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
fun CostTag(text: String, color: Color, enough: Boolean) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = if (enough) color else RubyDanger
    )
}
