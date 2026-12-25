package com.vera.open

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vera.open.data.model.ThemeMode
import com.vera.open.ui.VeraViewModel
import com.vera.open.ui.screens.JarvisOrbScreen
import com.vera.open.ui.theme.VeraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false

        setContent {
            val vm: VeraViewModel = viewModel()
            val voiceState by vm.voiceState.collectAsStateWithLifecycle()

            VeraTheme(themeMode = ThemeMode.DARK) {
                JarvisOrbScreen(
                    uiState = voiceState,
                    onProcessCommand = vm::processVoiceCommand,
                    onOpenVideo = vm::openVideoOverlay,
                    onCloseVideo = vm::closeVideoOverlay,
                    onSaveVideo = vm::saveActiveVideoToGallery,
                    onUpdateSettings = vm::updateSettings,
                    onSelectAiProvider = vm::selectAiProvider
                )
            }
        }
    }
}
