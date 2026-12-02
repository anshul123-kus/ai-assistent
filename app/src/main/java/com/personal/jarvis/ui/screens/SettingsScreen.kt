package com.personal.jarvis.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.jarvis.core.data.UserConfig
import com.personal.jarvis.service.JarvisAccessibilityService

@Composable
fun SettingsScreen(
    config: UserConfig,
    onUpdateConfig: ((UserConfig) -> UserConfig) -> Unit,
    onRequestAllPermissions: () -> Unit,
    onRestartStandby: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var creatorName by remember(config.creatorName) { mutableStateOf(config.creatorName) }
    var assistantName by remember(config.assistantName) { mutableStateOf(config.assistantName) }
    var wakeWord by remember(config.wakeWord) { mutableStateOf(config.wakeWord) }
    var apiKey by remember(config.apiKey) { mutableStateOf(config.apiKey) }
    var liveModel by remember(config.liveModel) { mutableStateOf(config.liveModel) }
    var chatModel by remember(config.chatModel) { mutableStateOf(config.chatModel) }
    var showApiKey by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    val pm = context.getSystemService(PowerManager::class.java)
    val batteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    val overlayGranted = Settings.canDrawOverlays(context)
    val accessibilityActive = JarvisAccessibilityService.isRunning()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080C16))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("Jarvis Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        // Identity Card
        SectionCard("Personal Identity & Wake Word") {
            ConfigTextField("Aapka Naam (Creator Name)", creatorName) { creatorName = it }
            ConfigTextField("Assistant Name", assistantName) { assistantName = it }
            ConfigTextField("Wake Word (e.g. hey jarvis)", wakeWord) { wakeWord = it }

            Text("Language Preference", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hinglish", "Hindi", "English").forEach { lang ->
                    FilterChip(
                        selected = config.preferredLanguage == lang,
                        onClick = { onUpdateConfig { it.copy(preferredLanguage = lang) } },
                        label = { Text(lang) }
                    )
                }
            }
        }

        // Gemini API Card
        SectionCard("Gemini API & Voice") {
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Gemini API Key") },
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(
                            if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle key visibility",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                },
                colors = textFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            ConfigTextField("Live Model", liveModel) { liveModel = it }
            ConfigTextField("Chat Model", chatModel) { chatModel = it }

            Text("Live Voice", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Puck", "Charon", "Kore", "Aoede").forEach { voice ->
                    FilterChip(
                        selected = config.liveVoiceName == voice,
                        onClick = { onUpdateConfig { it.copy(liveVoiceName = voice) } },
                        label = { Text(voice, fontSize = 12.sp) }
                    )
                }
            }
        }

        Button(
            onClick = {
                onUpdateConfig {
                    it.copy(
                        creatorName = creatorName,
                        assistantName = assistantName,
                        wakeWord = wakeWord,
                        apiKey = apiKey,
                        liveModel = liveModel,
                        chatModel = chatModel,
                        onboardingDone = true
                    )
                }
                savedBanner = true
                onRestartStandby()
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Identity & API Settings")
        }

        if (savedBanner) {
            Text("Settings saved!", color = Color(0xFF4ADE80), fontSize = 13.sp)
        }

        // Background & Live Toggles
        SectionCard("Background & Call Behavior") {
            ToggleRow("Always-on Wake Word Standby", config.wakeWordEnabled) { v ->
                onUpdateConfig { it.copy(wakeWordEnabled = v) }
            }
            ToggleRow("Run Even When Screen Is Off (WakeLock)", config.keepScreenOffWakeLock) { v ->
                onUpdateConfig { it.copy(keepScreenOffWakeLock = v) }
            }
            ToggleRow("Floating Mini-Orb Over Other Apps", config.floatingOrbEnabled) { v ->
                onUpdateConfig { it.copy(floatingOrbEnabled = v) }
            }
            ToggleRow("Announce Incoming Calls & Answer by Voice", config.announceIncomingCalls) { v ->
                onUpdateConfig { it.copy(announceIncomingCalls = v) }
            }
            ToggleRow("Auto-Start on Phone Reboot", config.autoStartOnBoot) { v ->
                onUpdateConfig { it.copy(autoStartOnBoot = v) }
            }
        }

        // System Permissions
        SectionCard("Permissions & Background Survival") {
            Button(onClick = onRequestAllPermissions, modifier = Modifier.fillMaxWidth()) {
                Text("Grant Mic, Phone, Contacts, SMS & Camera")
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (overlayGranted) "Floating Orb Overlay: Granted ✓" else "Allow Floating Orb Over Apps")
            }

            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (batteryIgnored) "Battery Unrestricted: Granted ✓"
                    else "Disable Battery Optimization (Recommended)"
                )
            }

            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (accessibilityActive) "Accessibility Helper (WhatsApp Auto-Send): ON ✓"
                    else "Enable Accessibility Helper (WhatsApp Auto-Send)"
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = Color(0xFF38BDF8), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun ConfigTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        colors = textFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color(0xFFE2E8F0), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color(0xFF38BDF8),
    unfocusedBorderColor = Color(0xFF334155),
    focusedLabelColor = Color(0xFF38BDF8),
    unfocusedLabelColor = Color(0xFF94A3B8)
)
