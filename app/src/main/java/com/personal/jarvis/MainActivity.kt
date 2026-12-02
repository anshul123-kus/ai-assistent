package com.personal.jarvis

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.jarvis.ui.JarvisViewModel
import com.personal.jarvis.ui.screens.HomeScreen
import com.personal.jarvis.ui.screens.MemorySkillsScreen
import com.personal.jarvis.ui.screens.OnboardingDialog
import com.personal.jarvis.ui.screens.SettingsScreen

enum class ScreenRoute {
    HOME,
    SETTINGS,
    MEMORY_SKILLS
}

class MainActivity : ComponentActivity() {

    private val corePermissions: Array<String>
        get() = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: JarvisViewModel = viewModel()
            val config by vm.config.collectAsState()
            val serviceMode by vm.serviceMode.collectAsState()
            val liveState by vm.liveState.collectAsState()
            val liveError by vm.liveError.collectAsState()
            val transcripts by vm.transcripts.collectAsState()
            val amplitude by vm.micAmplitude.collectAsState()
            val memories by vm.memories.collectAsState()
            val isSendingText by vm.isSendingText.collectAsState()

            var route by remember { mutableStateOf(ScreenRoute.HOME) }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                if (results[Manifest.permission.RECORD_AUDIO] == true && config.wakeWordEnabled) {
                    vm.startStandbyService()
                }
            }

            // Auto-start passive wake-word standby if permissions already granted
            LaunchedEffect(config.onboardingDone, config.wakeWordEnabled) {
                if (config.onboardingDone &&
                    config.wakeWordEnabled &&
                    vm.isPermissionGranted(Manifest.permission.RECORD_AUDIO) &&
                    serviceMode == com.personal.jarvis.service.ServiceMode.STOPPED
                ) {
                    vm.startStandbyService()
                }
            }

            MaterialTheme(colorScheme = darkColorScheme()) {
                when (route) {
                    ScreenRoute.HOME -> HomeScreen(
                        config = config,
                        serviceMode = serviceMode,
                        liveState = liveState,
                        liveError = liveError,
                        amplitude = amplitude,
                        transcripts = transcripts,
                        isSendingText = isSendingText,
                        onToggleLive = {
                            if (!vm.isPermissionGranted(Manifest.permission.RECORD_AUDIO)) {
                                permissionLauncher.launch(corePermissions)
                            } else {
                                vm.toggleLiveMode()
                            }
                        },
                        onStartStandby = {
                            if (!vm.isPermissionGranted(Manifest.permission.RECORD_AUDIO)) {
                                permissionLauncher.launch(corePermissions)
                            } else {
                                vm.startStandbyService()
                            }
                        },
                        onStopService = { vm.stopBackgroundService() },
                        onSendText = { vm.sendTextCommand(it) },
                        onOpenSettings = { route = ScreenRoute.SETTINGS },
                        onOpenMemorySkills = {
                            vm.refreshMemories()
                            route = ScreenRoute.MEMORY_SKILLS
                        }
                    )

                    ScreenRoute.SETTINGS -> SettingsScreen(
                        config = config,
                        onUpdateConfig = { vm.updateConfig(it) },
                        onRequestAllPermissions = { permissionLauncher.launch(corePermissions) },
                        onRestartStandby = {
                            if (config.wakeWordEnabled && vm.isPermissionGranted(Manifest.permission.RECORD_AUDIO)) {
                                vm.startStandbyService()
                            }
                        },
                        onBack = { route = ScreenRoute.HOME }
                    )

                    ScreenRoute.MEMORY_SKILLS -> MemorySkillsScreen(
                        memories = memories,
                        skills = vm.skills,
                        isPermissionGranted = { vm.isPermissionGranted(it) },
                        onAddMemory = { cat, text, alias -> vm.addManualMemory(cat, text, alias) },
                        onDeleteMemory = { vm.deleteMemory(it) },
                        onBack = { route = ScreenRoute.HOME }
                    )
                }

                if (!config.onboardingDone) {
                    OnboardingDialog(
                        initialConfig = config,
                        onComplete = { creator, assistant, wake, key ->
                            vm.updateConfig {
                                it.copy(
                                    creatorName = creator,
                                    assistantName = assistant,
                                    wakeWord = wake,
                                    apiKey = key,
                                    onboardingDone = true
                                )
                            }
                            permissionLauncher.launch(corePermissions)
                        }
                    )
                }
            }
        }
    }
}
