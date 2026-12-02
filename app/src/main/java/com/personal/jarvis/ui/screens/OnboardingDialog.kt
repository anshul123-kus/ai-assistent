package com.personal.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.jarvis.core.data.UserConfig

@Composable
fun OnboardingDialog(
    initialConfig: UserConfig,
    onComplete: (creatorName: String, assistantName: String, wakeWord: String, apiKey: String) -> Unit
) {
    var creatorName by remember { mutableStateOf(if (initialConfig.creatorName == "Boss") "" else initialConfig.creatorName) }
    var assistantName by remember { mutableStateOf(initialConfig.assistantName) }
    var wakeWord by remember { mutableStateOf(initialConfig.wakeWord) }
    var apiKey by remember { mutableStateOf(initialConfig.apiKey) }

    AlertDialog(
        onDismissRequest = {},
        shape = RoundedCornerShape(20.dp),
        title = { Text("Setup Your Personal AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Apna naam daalo taaki jab koi puche \"Tumhe kisne banaya?\", toh assistant hamesha aapka naam le!",
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = creatorName,
                    onValueChange = { creatorName = it },
                    label = { Text("Aapka Naam (Creator Name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = assistantName,
                    onValueChange = { assistantName = it },
                    label = { Text("Assistant Name (e.g. Jarvis)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wakeWord,
                    onValueChange = { wakeWord = it },
                    label = { Text("Wake Word (e.g. hey jarvis)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key (AI Studio se)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onComplete(
                        creatorName.ifBlank { "Boss" },
                        assistantName.ifBlank { "Jarvis" },
                        wakeWord.ifBlank { "hey jarvis" },
                        apiKey.trim()
                    )
                }
            ) {
                Text("Start Jarvis")
            }
        }
    )
}
