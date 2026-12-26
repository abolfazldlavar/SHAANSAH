package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameSettings
import com.example.data.StoreCatalog
import com.example.game.model.StoreGrant
import com.example.data.GameStateSerializer
import com.example.data.SaveRepository
import com.example.data.SaveSlotEntity
import com.example.data.SettingsRepository
import com.example.data.ShaansahDatabase
import com.example.game.audio.PersianAudioEngine
import com.example.game.engine.GameSimulation
import com.example.game.engine.SpriteSheetBank
import com.example.game.model.BuildingType
import com.example.game.model.CityBuildingType
import com.example.game.model.GameHudState
import com.example.game.model.GameMode
import com.example.game.model.CharacterStyle
import com.example.game.model.HistoricalEra
import com.example.game.model.OrderType
import com.example.game.model.UnitType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppScreen {
    TITLE,
    MODE_SELECT,
    ERA_SELECT,
    PLAYING
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ShaansahDatabase.getInstance(application)
    private val saveRepo = SaveRepository(db.saveSlotDao())
    private val settingsRepo = SettingsRepository(application)

    val audio = PersianAudioEngine()
    val sprites = SpriteSheetBank()
    val simulation = GameSimulation(
        initialEra = HistoricalEra.ACHAEMENID,
        onSoundEvent = { event -> audio.playSfx(event) }
    )

    private val _currentScreen = MutableStateFlow(AppScreen.TITLE)
    private var selectedMode: GameMode = GameMode.CONQUEST
    private var selectedStyle: CharacterStyle = CharacterStyle.PERSIAN_RED
    private var selectedCampaignStage: Int = 1
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _hudState = MutableStateFlow(simulation.buildHudSnapshot())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private val _showSaveDialog = MutableStateFlow(false)
    val showSaveDialog: StateFlow<Boolean> = _showSaveDialog.asStateFlow()

    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog: StateFlow<Boolean> = _showSettingsDialog.asStateFlow()

    private val _saveToastFa = MutableStateFlow<String?>(null)
    val saveToastFa: StateFlow<String?> = _saveToastFa.asStateFlow()

    val saveSlots: StateFlow<List<SaveSlotEntity>> = saveRepo.allSlots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<GameSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    init {
        audio.startMusic()
        viewModelScope.launch {
            settings.collect { s ->
                audio.musicEnabled = s.musicEnabled
                audio.sfxEnabled = s.sfxEnabled
                audio.musicVolume = s.musicVolume
                audio.sfxVolume = s.sfxVolume
            }
        }
    }

    fun openEraSelect() {
        audio.playSfx(com.example.game.engine.SoundEvent.UI_CLICK)
        _currentScreen.value = AppScreen.MODE_SELECT
    }

    fun confirmGameSetup(mode: GameMode, style: CharacterStyle, stage: Int) {
        selectedMode = mode
        selectedStyle = style
        selectedCampaignStage = stage.coerceIn(1, 10)
        audio.playSfx(com.example.game.engine.SoundEvent.UI_CLICK)
        _currentScreen.value = AppScreen.ERA_SELECT
    }

    fun backToTitle() {
        audio.playSfx(com.example.game.engine.SoundEvent.UI_CLICK)
        simulation.isPaused = true
        _currentScreen.value = AppScreen.TITLE
    }

    fun startNewGame(era: HistoricalEra) {
        simulation.resetNewGame(era, mode = selectedMode, style = selectedStyle, stage = selectedCampaignStage)
        _hudState.value = simulation.buildHudSnapshot()
        _currentScreen.value = AppScreen.PLAYING
        audio.playSfx(com.example.game.engine.SoundEvent.VILLAGE_CAPTURE)
    }

    fun continueLatestGame() {
        viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) { saveRepo.getLatestSlot() }
            if (latest != null) {
                loadFromSlot(latest)
            } else {
                openEraSelect()
            }
        }
    }

    fun openSaveDialog() {
        _showSaveDialog.value = true
    }

    fun closeSaveDialog() {
        _showSaveDialog.value = false
    }

    fun openSettingsDialog() {
        _showSettingsDialog.value = true
    }

    fun closeSettingsDialog() {
        _showSettingsDialog.value = false
    }

    fun togglePause() {
        simulation.isPaused = !simulation.isPaused
        refreshHud()
    }

    fun cycleSpeed() {
        simulation.speedMultiplier = when (simulation.speedMultiplier) {
            1 -> 2
            2 -> 3
            else -> 1
        }
        refreshHud()
    }

    fun selectPlacementBuilding(type: BuildingType?) {
        simulation.placementBuilding = if (simulation.placementBuilding == type) null else type
        simulation.placementCityBuilding = null
        if (simulation.placementBuilding != null) {
            simulation.activeOrderMode = null
            simulation.selectedBuildingId = -1
        }
        refreshHud()
    }

    fun selectCityBuildingPlacement(type: CityBuildingType?) {
        simulation.placementCityBuilding = if (simulation.placementCityBuilding == type) null else type
        if (simulation.placementCityBuilding != null) {
            simulation.placementBuilding = null
            simulation.activeOrderMode = null
            simulation.selectedBuildingId = -1
        }
        refreshHud()
    }

    fun setOrderMode(order: OrderType?) {
        if (order != null && simulation.world.units.none { it.faction == com.example.game.model.Faction.PLAYER && it.isSelected }) {
            // Auto-select all army if none selected so tapping an order button always feels responsive!
            simulation.selectAllArmy()
        }
        simulation.activeOrderMode = if (simulation.activeOrderMode == order) null else order
        simulation.placementCityBuilding = null
        if (simulation.activeOrderMode != null) {
            simulation.placementBuilding = null
        }
        refreshHud()
    }

    fun buyStoreProduct(productId: String) {
        if (_currentScreen.value != AppScreen.PLAYING) return
        val product = StoreCatalog.byId(productId) ?: return
        val transactionId = "earned-${UUID.randomUUID()}"
        if (simulation.purchaseInGameStore(product.goldCost, product.grant, transactionId)) {
            refreshHud()
            saveGameToSlot(0, "ذخیره خودکار پس از خرید بازار")
        } else {
            simulation.showStatus("سکه کافی نیست یا خرید قابل انجام نیست.")
            refreshHud()
        }
    }

    fun trainUnit(type: UnitType) {
        simulation.trainUnit(type)
        refreshHud()
    }

    fun upgradeSelectedBuilding() {
        simulation.upgradeSelectedBuilding()
        refreshHud()
    }

    fun repairSelectedBuilding() {
        simulation.repairSelectedBuilding()
        refreshHud()
    }

    fun demolishSelectedBuilding() {
        simulation.demolishSelectedBuilding()
        refreshHud()
    }

    fun selectAllArmy() {
        simulation.selectAllArmy()
        refreshHud()
    }

    fun centerOnPalace() {
        simulation.centerOnPalace()
    }

    fun centerOnEnemy() {
        simulation.centerOnEnemy()
    }

    fun jumpCameraTo(wx: Float, wy: Float) {
        simulation.cameraX = wx.coerceIn(4f, simulation.world.width - 4f)
        simulation.cameraY = wy.coerceIn(4f, simulation.world.height - 4f)
    }

    fun zoomBy(factor: Float) {
        simulation.zoom = (simulation.zoom * factor).coerceIn(0.42f, 2.25f)
    }

    fun refreshHud(fps: Int = 60) {
        _hudState.value = simulation.buildHudSnapshot(fps)
    }

    fun saveGameToSlot(slotId: Int, customLabel: String? = null) {
        viewModelScope.launch {
            val payload = withContext(Dispatchers.Default) { GameStateSerializer.serialize(simulation) }
            val hud = simulation.buildHudSnapshot()
            val slotName = customLabel ?: "ذخیره $slotId - ${hud.era.titleFa} (روز ${hud.dayNumber})"
            val entity = SaveSlotEntity(
                slotId = slotId,
                nameFa = slotName,
                eraId = hud.era.id,
                dayNumber = hud.dayNumber,
                population = hud.population,
                exploredPercent = hud.exploredPercent,
                updatedAtMs = System.currentTimeMillis(),
                payloadJson = payload
            )
            withContext(Dispatchers.IO) { saveRepo.saveSlot(entity) }
            _saveToastFa.value = "بازی در جایگاه $slotId ذخیره شد."
            simulation.showStatus("بازی ذخیره شد (روز ${hud.dayNumber}).")
            audio.playSfx(com.example.game.engine.SoundEvent.BUILD_DONE)
            refreshHud()
        }
    }

    fun autoSaveIfPlaying() {
        if (_currentScreen.value == AppScreen.PLAYING) {
            saveGameToSlot(slotId = 0, customLabel = "ذخیره خودکار - ${simulation.era.titleFa}")
        }
    }

    fun loadFromSlot(slot: SaveSlotEntity) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) {
                GameStateSerializer.deserializeInto(slot.payloadJson, simulation)
            }
            if (ok) {
                _showSaveDialog.value = false
                _currentScreen.value = AppScreen.PLAYING
                refreshHud()
                audio.playSfx(com.example.game.engine.SoundEvent.BUILD_DONE)
            } else {
                simulation.showStatus("خطا در بارگذاری فایل ذخیره.")
                refreshHud()
            }
        }
    }

    fun deleteSlot(slotId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.deleteSlot(slotId)
        }
    }

    fun clearToast() {
        _saveToastFa.value = null
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
        }
    }

    fun onAppPause() {
        audio.setPaused(true)
        autoSaveIfPlaying()
    }

    fun onAppResume() {
        audio.setPaused(false)
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}
