package com.vera.open

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vera.open.data.model.ThemeMode
import com.vera.open.ui.VeraViewModel
import com.vera.open.ui.screens.JarvisOrbScreen
import com.vera.open.ui.theme.VeraTheme

class MainActivity : ComponentActivity() {

    private val sharedLinkState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false

        extractShareIntent(intent)

        setContent {
            val vm: VeraViewModel = viewModel()
            val voiceState by vm.voiceState.collectAsStateWithLifecycle()
            val sharedLink by sharedLinkState

            VeraTheme(themeMode = ThemeMode.DARK) {
                JarvisOrbScreen(
                    uiState = voiceState,
                    sharedLinkText = sharedLink,
                    onConsumeSharedLink = { sharedLinkState.value = null },
                    takeDailyGreeting = vm::takeDailyGreetingIfDue,
                    onHandleLink = vm::handleIncomingLink,
                    onProcessCommand = vm::processVoiceCommand,
                    onOpenAccessibilitySettings = vm::openAccessibilitySettings,
                    onOpenVideo = vm::openVideoOverlay,
                    onCloseVideo = vm::closeVideoOverlay,
                    onSaveVideo = vm::saveActiveVideoToGallery,
                    onScanMarkets = vm::scanTopMarkets,
                    onGeneratePoster = vm::generateBusinessPoster,
                    onSharePoster = vm::sharePoster,
                    onApproveAndSendReview = vm::approveAndSendReview,
                    onToggleDevice = vm::toggleDeviceById,
                    onRunScene = vm::triggerScene,
                    onResolveInquiry = vm::resolveInquiry,
                    onUpdateSettings = vm::updateSettings,
                    onSelectAiProvider = vm::selectAiProvider
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShareIntent(intent)
    }

    private fun extractShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                sharedLinkState.value = shared
            }
        }
    }
}
