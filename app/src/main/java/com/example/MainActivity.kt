package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.EraSelectScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GameModeSelectScreen
import com.example.ui.screens.SaveLoadDialog
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.ShaansahTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShaansahTheme {
                val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val slots by viewModel.saveSlots.collectAsStateWithLifecycle()
                val showSave by viewModel.showSaveDialog.collectAsStateWithLifecycle()
                val showSettings by viewModel.showSettingsDialog.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()

                when (screen) {
                    AppScreen.TITLE -> TitleScreen(
                        hasSavedGame = slots.isNotEmpty(),
                        onNewGame = { viewModel.openEraSelect() },
                        onContinue = { viewModel.continueLatestGame() },
                        onOpenLoad = { viewModel.openSaveDialog() },
                        onOpenSettings = { viewModel.openSettingsDialog() }
                    )
                    AppScreen.MODE_SELECT -> GameModeSelectScreen(
                        onContinue = { mode, style, stage -> viewModel.confirmGameSetup(mode, style, stage) },
                        onBack = { viewModel.backToTitle() }
                    )
                    AppScreen.ERA_SELECT -> EraSelectScreen(
                        onSelectEra = { era -> viewModel.startNewGame(era) },
                        onBack = { viewModel.backToTitle() }
                    )
                    AppScreen.PLAYING -> GameScreen(viewModel = viewModel)
                }

                if (showSave) {
                    SaveLoadDialog(
                        slots = slots,
                        allowSaving = screen == AppScreen.PLAYING,
                        onSaveSlot = { slotId -> viewModel.saveGameToSlot(slotId) },
                        onLoadSlot = { slot -> viewModel.loadFromSlot(slot) },
                        onDeleteSlot = { slotId -> viewModel.deleteSlot(slotId) },
                        onDismiss = { viewModel.closeSaveDialog() }
                    )
                }

                if (showSettings) {
                    SettingsDialog(
                        settings = settings,
                        onUpdate = { transform -> viewModel.updateSettings(transform) },
                        onDismiss = { viewModel.closeSettingsDialog() }
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResume()
    }
}
