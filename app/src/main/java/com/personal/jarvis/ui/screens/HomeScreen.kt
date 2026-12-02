package com.personal.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.jarvis.core.ai.LiveSessionState
import com.personal.jarvis.core.ai.TranscriptMessage
import com.personal.jarvis.core.data.UserConfig
import com.personal.jarvis.service.ServiceMode
import com.personal.jarvis.ui.components.VoiceOrb

@Composable
fun HomeScreen(
    config: UserConfig,
    serviceMode: ServiceMode,
    liveState: LiveSessionState,
    liveError: String?,
    amplitude: Float,
    transcripts: List<TranscriptMessage>,
    isSendingText: Boolean,
    onToggleLive: () -> Unit,
    onStartStandby: () -> Unit,
    onStopService: () -> Unit,
    onSendText: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMemorySkills: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(transcripts.size) {
        if (transcripts.isNotEmpty()) {
            listState.animateScrollToItem(transcripts.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080C16))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = config.assistantName,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Personal AI • Made by ${config.creatorName}",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
            }

            Row {
                IconButton(onClick = onOpenMemorySkills) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = "Memory & Skills",
                        tint = Color(0xFF38BDF8)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // API Key warning banner if missing
        if (config.apiKey.isBlank()) {
            Card(
                onClick = onOpenSettings,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF3B1D2A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = "Gemini API Key missing — yahan tap karke Settings mein apni API key daalein.",
                    color = Color(0xFFFDA4AF),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!liveError.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2D1B22)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = liveError,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Center Voice Orb + Status
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VoiceOrb(
                serviceMode = serviceMode,
                liveState = liveState,
                amplitude = amplitude,
                onClick = onToggleLive
            )

            val statusText = when {
                serviceMode == ServiceMode.LIVE_ACTIVE -> when (liveState) {
                    LiveSessionState.CONNECTING -> "Connecting Gemini Live..."
                    LiveSessionState.LISTENING -> "Live Mode ON • Sun raha hoon (background bhi)"
                    LiveSessionState.SPEAKING -> "${config.assistantName} bol raha hai (barge-in active)"
                    LiveSessionState.EXECUTING_SKILL -> "Task execute ho raha hai..."
                    LiveSessionState.ERROR -> "Live Error — tap Orb to retry"
                    LiveSessionState.DISCONNECTED -> "Live paused"
                }
                serviceMode == ServiceMode.STANDBY_WAKE_WORD ->
                    "Standby ON • Bolo \"${config.wakeWord}\""
                else -> "Background service OFF • Tap Orb ya Start dabao"
            }

            Surface(
                color = Color(0xFF131B2E),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = statusText,
                    color = Color(0xFF7DD3FC),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isLive = serviceMode == ServiceMode.LIVE_ACTIVE
                Button(
                    onClick = onToggleLive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLive) Color(0xFFDC2626) else Color(0xFF0284C7)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isLive) "Stop Live" else "Start Live Mode")
                }

                if (serviceMode == ServiceMode.STOPPED) {
                    OutlinedButton(
                        onClick = onStartStandby,
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Wake Standby")
                    }
                } else {
                    OutlinedButton(
                        onClick = onStopService,
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop All")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Action Prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickPrompts = listOf(
                "Tumhe kisne banaya?",
                "Time aur battery batao",
                "Camera kholo",
                "Flashlight on karo",
                "Yaad rakhna mujhe black coffee pasand hai"
            )
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { onSendText(prompt) },
                    label = { Text(prompt, fontSize = 12.sp, color = Color(0xFFE2E8F0)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFF151F34))
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Transcript / Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (transcripts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap 'Start Live Mode' ya bolo \"${config.wakeWord}\".\nApp minimize ya screen off karne par bhi background mein chalega!",
                            color = Color(0xFF64748B),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(transcripts, key = { it.id }) { msg ->
                    val bg = when {
                        msg.isToolEvent -> Color(0xFF1E293B)
                        msg.isUser -> Color(0xFF0C4A6E)
                        else -> Color(0xFF172036)
                    }
                    val align = if (msg.isUser) Alignment.End else Alignment.Start
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = align
                    ) {
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isToolEvent) Color(0xFFFCD34D) else Color.White,
                                fontSize = if (msg.isToolEvent) 12.sp else 14.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Text input fallback / quick typing
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Kuch likh kar bolo...", color = Color(0xFF64748B)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF38BDF8),
                    unfocusedBorderColor = Color(0xFF334155)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (isSendingText) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = Color(0xFF38BDF8),
                    strokeWidth = 2.dp
                )
            } else {
                IconButton(
                    onClick = {
                        val txt = inputText
                        inputText = ""
                        onSendText(txt)
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = Color(0xFF38BDF8)
                    )
                }
            }
        }
    }
}
