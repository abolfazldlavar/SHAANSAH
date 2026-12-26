package com.example

import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.EraSelectScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GameModeSelectScreen
import com.example.ui.screens.SaveLoadDialog
import com.example.ui.screens.SettingsDialog
import com.example.data.GooglePlayStoreClient
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.ShaansahTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()
    private lateinit var storeClient: GooglePlayStoreClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        storeClient = GooglePlayStoreClient(this) { grant ->
            runOnUiThread { viewModel.applyStoreGrant(grant) }
        }
        storeClient.connect()
        setContent {
            ShaansahTheme {
                val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val slots by viewModel.saveSlots.collectAsStateWithLifecycle()
                val showSave by viewModel.showSaveDialog.collectAsStateWithLifecycle()
                val showSettings by viewModel.showSettingsDialog.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                var googleAccountStatus by remember {
                    mutableStateOf(
                        if (FirebaseApp.getApps(this@MainActivity).isNotEmpty()) {
                            FirebaseAuth.getInstance().currentUser?.email ?: getString(R.string.google_not_connected)
                        } else getString(R.string.google_not_connected)
                    )
                }
                LaunchedEffect(settings.language) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(settings.language))
                }

                when (screen) {
                    AppScreen.TITLE -> TitleScreen(
                        hasSavedGame = slots.isNotEmpty(),
                        onNewGame = { viewModel.openEraSelect() },
                        onContinue = { viewModel.continueLatestGame() },
                        onOpenLoad = { viewModel.openSaveDialog() },
                        onOpenSettings = { viewModel.openSettingsDialog() },
                        language = settings.language
                    )
                    AppScreen.MODE_SELECT -> GameModeSelectScreen(
                        onContinue = { mode, style, stage -> viewModel.confirmGameSetup(mode, style, stage) },
                        onBack = { viewModel.backToTitle() },
                        language = settings.language
                    )
                    AppScreen.ERA_SELECT -> EraSelectScreen(
                        onSelectEra = { era -> viewModel.startNewGame(era) },
                        onBack = { viewModel.backToTitle() },
                        language = settings.language
                    )
                    AppScreen.PLAYING -> GameScreen(viewModel = viewModel, storeClient = storeClient)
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
                        googleAccountStatus = googleAccountStatus,
                        onGoogleSignIn = { beginGoogleSignIn { googleAccountStatus = it } },
                        onDismiss = { viewModel.closeSettingsDialog() }
                    )
                }
            }
        }
    }

    private fun beginGoogleSignIn(onStatus: (String) -> Unit) {
        lifecycleScope.launch {
            try {
                if (FirebaseApp.getApps(this@MainActivity).isEmpty()) {
                    onStatus("ابتدا فایل پیکربندی Firebase را به پروژه اضافه کنید.")
                    return@launch
                }
                val webClientId = getString(R.string.google_web_client_id)
                if (webClientId.isBlank() || webClientId.startsWith("YOUR_")) {
                    onStatus("شناسه OAuth وب در Firebase تنظیم نشده است.")
                    return@launch
                }
                val googleOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleOption)
                    .build()
                val credential = CredentialManager.create(this@MainActivity)
                    .getCredential(this@MainActivity, request).credential
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
                onStatus("در حال اتصال حساب گوگل…")
                FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                    .addOnCompleteListener(this@MainActivity) { task ->
                        onStatus(if (task.isSuccessful) "متصل شد: ${task.result.user?.email ?: "حساب گوگل"}" else "اتصال ناموفق بود: ${task.exception?.localizedMessage ?: "خطای ناشناخته"}")
                    }
            } catch (error: Throwable) {
                onStatus("ورود گوگل انجام نشد: ${error.localizedMessage ?: "خطای ناشناخته"}")
            }
        }
    }

    override fun onDestroy() {
        if (::storeClient.isInitialized) storeClient.close()
        super.onDestroy()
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
