package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IranMarketStoreClient
import com.example.ui.screens.StoreDialog
import com.example.game.model.GameOutcome
import com.example.ui.components.ArmyPanel
import com.example.ui.components.BuildPanel
import com.example.ui.components.CameraQuickControls
import com.example.ui.components.GameCanvasView
import com.example.ui.components.MiniMapView
import com.example.ui.components.ResourceBar
import com.example.ui.components.SelectionInspector
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight
import com.example.ui.theme.TurquoiseRoyal
import com.example.viewmodel.GameViewModel

private enum class BottomPanelTab {
    NONE,
    BUILD,
    ARMY
}

@Composable
fun GameScreen(viewModel: GameViewModel, storeClient: IranMarketStoreClient) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val saveToast by viewModel.saveToastFa.collectAsStateWithLifecycle()
    val storeOffers by storeClient.offers.collectAsStateWithLifecycle()
    val storeStatus by storeClient.status.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    var showStore by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(BottomPanelTab.NONE) }
    var joystickVel by remember { mutableStateOf(Offset.Zero) }
    var hudTick by remember { mutableIntStateOf(0) }

    BackHandler {
        when {
            hud.placementBuilding != null -> viewModel.selectPlacementBuilding(null)
            hud.placementCityBuilding != null -> viewModel.selectCityBuildingPlacement(null)
            activeTab != BottomPanelTab.NONE -> activeTab = BottomPanelTab.NONE
            else -> viewModel.backToTitle()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed live 60fps Pixel Art RTS World Canvas
        GameCanvasView(
            simulation = viewModel.simulation,
            sprites = viewModel.sprites,
            joystickVelocity = joystickVel,
            cameraSpeedMultiplier = settings.cameraSpeed,
            graphicsQuality = settings.graphicsQuality,
            onHudRefresh = { fps ->
                viewModel.refreshHud(fps)
                hudTick++
            },
            modifier = Modifier.fillMaxSize()
        )

        // Adaptive HUD Overlay respecting safe cutouts & navigation bar
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --- TOP BAR AREA ---
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ResourceBar(
                    hud = hud,
                    onTogglePause = { viewModel.togglePause() },
                    onCycleSpeed = { viewModel.cycleSpeed() },
                    onOpenSave = { viewModel.openSaveDialog() },
                    onOpenSettings = { viewModel.openSettingsDialog() }
                )

                // Compact Status chips row: Era + Raid countdown + Explored % + Villages
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianPanel.copy(alpha = 0.80f))
                                .border(1.dp, BronzeBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hud.era.titleFa,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PersianGold
                            )
                            Text(
                                text = viewModel.simulation.gameMode.titleFa +
                                    if (viewModel.simulation.gameMode == com.example.game.model.GameMode.CAMPAIGN) " • مرحله ${viewModel.simulation.campaignStage}" else "",
                                fontSize = 10.sp,
                                color = TurquoiseLight
                            )
                            Text(
                                text = "کشف: ${hud.exploredPercent}٪",
                                fontSize = 10.sp,
                                color = TurquoiseLight
                            )
                            Text(
                                text = "روستا: ${hud.capturedVillages}/${hud.totalVillages}",
                                fontSize = 10.sp,
                                color = ParchmentText
                            )
                            if (viewModel.simulation.gameMode != com.example.game.model.GameMode.SANDBOX) {
                                Text(
                                    text = "هجوم: ${hud.nextRaidSeconds}ث",
                                    fontSize = 10.sp,
                                    color = if (hud.nextRaidSeconds < 20) CrimsonBanner else SandstoneMuted
                                )
                            }
                        }

                        // Camera Quick Zoom & Jump
                        CameraQuickControls(
                            onZoomIn = { viewModel.zoomBy(1.22f) },
                            onZoomOut = { viewModel.zoomBy(0.82f) },
                            onGoPalace = { viewModel.centerOnPalace() },
                            onGoEnemy = { viewModel.centerOnEnemy() }
                        )
                    }

                    // Interactive Live Mini-Map on the opposite top corner
                    MiniMapView(
                        simulation = viewModel.simulation,
                        hudTick = hudTick,
                        sizeDp = 102.dp,
                        onJumpCamera = { wx, wy -> viewModel.jumpCameraTo(wx, wy) }
                    )
                }

                // Raid alert banner
                val alertMsg = hud.activeAlertFa
                if (alertMsg != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CrimsonBanner.copy(alpha = 0.92f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = ParchmentText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(alertMsg, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ParchmentText)
                    }
                }

                // Placement mode hint pill
                val placing = hud.placementBuilding
                if (hud.placementCityBuilding != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(ObsidianPanel.copy(alpha = 0.90f))
                            .border(1.5.dp, TurquoiseLight, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "برای ساخت «${hud.placementCityBuilding.labelFa}» زمین خالی را لمس کنید",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TurquoiseLight
                        )
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(BronzeSurface)
                                .clickable { viewModel.selectCityBuildingPlacement(null) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "لغو", tint = ParchmentText, modifier = Modifier.size(16.dp))
                            Text("لغو", fontSize = 11.sp, color = ParchmentText)
                        }
                    }
                } else if (placing != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianPanel.copy(alpha = 0.90f))
                            .border(1.5.dp, PersianGold, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "برای ساخت «${placing.eraDisplayLabel(hud.era)}» روی زمین سبز لمس کنید",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PersianGold
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(BronzeSurface)
                                .clickable { viewModel.selectPlacementBuilding(null) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "لغو", tint = ParchmentText, modifier = Modifier.size(16.dp))
                            Text("لغو", fontSize = 11.sp, color = ParchmentText)
                        }
                    }
                }
            }

            // --- BOTTOM HUD AREA ---
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Status message toast
                val toast = saveToast ?: hud.statusMessageFa
                if (toast != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianPanel.copy(alpha = 0.86f))
                            .border(1.dp, BronzeBorder, RoundedCornerShape(12.dp))
                            .clickable { viewModel.clearToast() }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = toast,
                            fontSize = 11.5.sp,
                            color = ParchmentText,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Virtual Joystick floating just above bottom dock when enabled & panels collapsed
                if (settings.showJoystick && activeTab == BottomPanelTab.NONE) {
                    VirtualJoystick(
                        onVelocityChange = { joystickVel = it },
                        modifier = Modifier.align(Alignment.Start)
                    )
                }

                // Contextual Building / Unit Inspector
                if (activeTab == BottomPanelTab.NONE) {
                    SelectionInspector(
                        hud = hud,
                        sprites = viewModel.sprites,
                        onUpgrade = { viewModel.upgradeSelectedBuilding() },
                        onRepair = { viewModel.repairSelectedBuilding() },
                        onDemolish = { viewModel.demolishSelectedBuilding() },
                        onQuickTrain = { viewModel.trainUnit(it) }
                    )
                }

                // Collapsible Build Menu (15 Buildings)
                AnimatedVisibility(visible = activeTab == BottomPanelTab.BUILD) {
                    BuildPanel(
                        hud = hud,
                        sprites = viewModel.sprites,
                        onSelectBuilding = { type ->
                            viewModel.selectPlacementBuilding(type)
                            activeTab = BottomPanelTab.NONE
                        },
                        onSelectCityBuilding = { type ->
                            viewModel.selectCityBuildingPlacement(type)
                            activeTab = BottomPanelTab.NONE
                        },
                        onClose = { activeTab = BottomPanelTab.NONE }
                    )
                }

                // Collapsible Army Menu (Units + 5 Orders)
                AnimatedVisibility(visible = activeTab == BottomPanelTab.ARMY) {
                    ArmyPanel(
                        hud = hud,
                        sprites = viewModel.sprites,
                        onTrainUnit = { viewModel.trainUnit(it) },
                        onSetOrderMode = { order ->
                            viewModel.setOrderMode(order)
                            activeTab = BottomPanelTab.NONE
                        },
                        onSelectAllArmy = { viewModel.selectAllArmy() },
                        onClose = { activeTab = BottomPanelTab.NONE }
                    )
                }

                // Classic Strategy Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianPanel.copy(alpha = 0.94f))
                        .border(1.dp, BronzeBorder, RoundedCornerShape(12.dp))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DockButton(
                        icon = Icons.Rounded.AccountBalance,
                        label = "ساختمان‌ها",
                        active = activeTab == BottomPanelTab.BUILD,
                        accent = PersianGold,
                        onClick = {
                            activeTab = if (activeTab == BottomPanelTab.BUILD) BottomPanelTab.NONE else BottomPanelTab.BUILD
                        },
                        modifier = Modifier.weight(1f).testTag("tab_build_button")
                    )
                    DockButton(
                        icon = Icons.Rounded.Shield,
                        label = "ارتش",
                        active = activeTab == BottomPanelTab.ARMY,
                        accent = TurquoiseLight,
                        onClick = {
                            activeTab = if (activeTab == BottomPanelTab.ARMY) BottomPanelTab.NONE else BottomPanelTab.ARMY
                        },
                        modifier = Modifier.weight(1f).testTag("tab_army_button")
                    )
                    DockButton(
                        icon = Icons.Rounded.ShoppingCart,
                        label = "بازار",
                        active = showStore,
                        accent = PersianGold,
                        onClick = { showStore = true; storeClient.refresh() },
                        modifier = Modifier.weight(0.9f).testTag("dock_store_btn")
                    )
                    DockButton(
                        icon = Icons.Rounded.Groups,
                        label = "لشکر (${hud.armyCount})",
                        active = false,
                        accent = Color(0xFFFFB74D),
                        onClick = { viewModel.selectAllArmy() },
                        modifier = Modifier.weight(1f).testTag("dock_select_army_btn")
                    )
                    DockButton(
                        icon = Icons.Rounded.Home,
                        label = "منو",
                        active = false,
                        accent = SandstoneMuted,
                        onClick = { viewModel.backToTitle() },
                        modifier = Modifier.weight(0.78f).testTag("dock_menu_btn")
                    )
                }
            }
        }

        if (showStore) {
            StoreDialog(
                offers = storeOffers,
                status = storeStatus,
                language = settings.language,
                canReceiveArmy = hud.population + 5 <= hud.popCap && hud.population + 5 <= 65,
                weaponTier = hud.weaponTier,
                onBuy = { productId -> activity?.let { storeClient.buy(it, productId) } },
                onRefresh = { storeClient.refresh() },
                onDismiss = { showStore = false }
            )
        }

        // Paused translucent overlay badge
        if (hud.isPaused && hud.outcome == GameOutcome.ONGOING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianPanel.copy(alpha = 0.92f))
                    .border(2.dp, PersianGold, RoundedCornerShape(16.dp))
                    .clickable { viewModel.togglePause() }
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("بازی متوقف شد", style = MaterialTheme.typography.headlineMedium, color = PersianGold)
                    Spacer(Modifier.height(4.dp))
                    Text("برای ادامه لمس کنید", style = MaterialTheme.typography.bodyMedium, color = ParchmentText)
                }
            }
        }

        // Victory / Defeat modal overlay
        if (hud.outcome != GameOutcome.ONGOING) {
            val isVictory = hud.outcome == GameOutcome.VICTORY
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA0C0A09)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianPanel)
                        .border(2.dp, if (isVictory) PersianGold else CrimsonBanner, RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Castle,
                        contentDescription = null,
                        tint = if (isVictory) PersianGold else CrimsonBanner,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isVictory) "پیروزی باشکوه!" else "شکست قلمرو",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (isVictory) PersianGold else CrimsonBanner
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isVictory) "قلعه دشمن سقوط کرد و پرچم ${hud.era.titleFa} بر فراز ایران باستان برافراشته شد!"
                        else "کاخ شاهنشاهی سقوط کرد. دوباره برخیزید و امپراتوری را بازسازی کنید.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ParchmentText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.startNewGame(hud.era) },
                            colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("بازی دوباره", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.backToTitle() },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("صفحه اصلی", color = ParchmentText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else BronzeSurface)
            .border(1.dp, if (active) accent else BronzeBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = ParchmentText,
            maxLines = 1
        )
    }
}
