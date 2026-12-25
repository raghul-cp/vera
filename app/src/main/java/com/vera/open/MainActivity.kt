package com.vera.open

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vera.open.ui.VeraViewModel
import com.vera.open.ui.screens.AiAssistantScreen
import com.vera.open.ui.screens.BusinessHubScreen
import com.vera.open.ui.screens.DashboardScreen
import com.vera.open.ui.screens.ScenesScreen
import com.vera.open.ui.screens.SettingsScreen
import com.vera.open.ui.theme.VeraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VeraApp()
        }
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@Composable
private fun VeraApp(vm: VeraViewModel = viewModel()) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableIntStateOf(0) }

    val tabs = remember {
        listOf(
            NavTab("Home", Icons.Rounded.Home),
            NavTab("Scenes", Icons.Rounded.AutoMode),
            NavTab("Vera AI", Icons.Rounded.AutoAwesome),
            NavTab("Business", Icons.Rounded.Storefront),
            NavTab("Settings", Icons.Rounded.Settings)
        )
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    VeraTheme(themeMode = uiState.snapshot.settings.themeMode) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = activeTab == index,
                            onClick = { activeTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    0 -> DashboardScreen(
                        uiState = uiState,
                        onSelectRoom = vm::selectRoom,
                        onToggleDevice = vm::toggleDevice,
                        onSetBrightness = vm::setBrightness,
                        onSetThermostat = vm::setThermostat,
                        onAcknowledgeMotion = vm::acknowledgeMotion,
                        onToggleSecurityArmed = vm::toggleSecurityArmed,
                        onRunScene = vm::runScene,
                        onAddDevice = vm::addDevice,
                        onOpenAiTab = { activeTab = 2 },
                        onOpenBusinessTab = { activeTab = 3 }
                    )
                    1 -> ScenesScreen(
                        uiState = uiState,
                        onRunScene = vm::runScene,
                        onToggleScene = vm::toggleSceneEnabled,
                        onDeleteScene = vm::deleteScene,
                        onAddScene = vm::addScene
                    )
                    2 -> AiAssistantScreen(
                        uiState = uiState,
                        onSendMessage = vm::sendAiMessage,
                        onClearChat = vm::clearChat,
                        onBanner = vm::showBanner
                    )
                    3 -> BusinessHubScreen(
                        uiState = uiState,
                        onRegenerateReviewDraft = vm::regenerateReviewDraft,
                        onUpdateReviewDraft = vm::updateReviewDraft,
                        onApproveAndPostReview = vm::approveAndPostReview,
                        onResolveInquiry = vm::resolveInquiry,
                        onToggleEscalateInquiry = vm::toggleEscalateInquiry,
                        onCreatePost = vm::createCampaignPost,
                        onUpdatePostAdjustments = vm::updatePostAdjustments,
                        onUpdatePostPhoto = vm::updatePostPhoto,
                        onPublishPost = vm::publishPost,
                        onToggleCheck = vm::toggleOptimizationCheck
                    )
                    4 -> SettingsScreen(
                        uiState = uiState,
                        onUpdateSettings = vm::updateSettings,
                        onSelectAiProvider = vm::selectAiProvider,
                        onTestController = vm::testAndSyncController,
                        onExportJson = vm::generateBackupExport,
                        onDismissExport = vm::dismissBackupExport,
                        onResetDemo = vm::resetDemoData
                    )
                }
            }
        }

        val pendingUnlock = uiState.pendingUnlock
        if (pendingUnlock != null) {
            var pinInput by remember { mutableStateOf("") }
            var pinError by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = vm::dismissUnlockDialog,
                title = { Text("Confirm Unlock") },
                text = {
                    Column {
                        Text(
                            "Enter your Security PIN to unlock \"${pendingUnlock.deviceName}\".",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                pinInput = it
                                pinError = false
                            },
                            label = { Text("Security PIN") },
                            isError = pinError,
                            supportingText = if (pinError) {
                                { Text("Incorrect PIN (default demo: 1234)") }
                            } else null,
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (!vm.confirmUnlockWithPin(pinInput)) {
                                pinError = true
                            }
                        }
                    ) { Text("Unlock") }
                },
                dismissButton = {
                    TextButton(onClick = vm::dismissUnlockDialog) { Text("Cancel") }
                }
            )
        }
    }
}
