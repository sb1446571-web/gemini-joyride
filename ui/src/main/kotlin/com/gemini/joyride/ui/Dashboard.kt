package com.gemini.joyride.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun Dashboard(state: UiState, action: (UiAction) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Gemini Joyride", style = MaterialTheme.typography.headlineMedium)
        Text("This is for you, my love.", style = MaterialTheme.typography.bodySmall)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Gemini: ${state.connection} • Model: ${state.model}")
                Text("Key: ${state.apiKeyMasked}")
                Text("Accessibility: ${if (state.accessibility) "on" else "off"} • Capture: ${if (state.capture) "on" else "off"}")
                Text("Session: ${if (state.sessionActive) "active" else "idle"} • ${state.timer}")
                Text("Status: ${state.status}")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { action(if (state.sessionActive) UiAction.StopSession else UiAction.StartSession) },
                modifier = Modifier.weight(1f),
            ) { Text(if (state.sessionActive) "STOP" else "Start AI session") }
            OutlinedButton(onClick = { action(UiAction.RefreshStatus) }) { Text("Refresh") }
        }

        OutlinedTextField(
            value = state.instruction,
            onValueChange = { action(UiAction.SetInstruction(it)) },
            label = { Text("Instruction (Bangla or English)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { action(UiAction.SendInstruction) },
                enabled = state.instruction.isNotBlank() && !state.busy,
                modifier = Modifier.weight(1f),
            ) { Text("Send to Gemini") }
            OutlinedButton(onClick = { action(UiAction.ToggleVoice(!state.voiceEnabled)) }) {
                Text(if (state.voiceEnabled) "Voice: on" else "Voice: off")
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Settings", style = MaterialTheme.typography.titleMedium)
                ModelPicker(state.model) { action(UiAction.SelectModel(it)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { action(UiAction.SetLanguage("bn")) }) { Text("বাংলা") }
                    Button(onClick = { action(UiAction.SetLanguage("en")) }) { Text("English") }
                }
                Text("Screen understanding: ${if (state.screenUnderstanding) "on" else "off"}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { action(UiAction.StartCapture) }) { Text("Share screen") }
                    OutlinedButton(onClick = { action(UiAction.OpenAccessibility) }) { Text("Accessibility") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { action(UiAction.RequestMic) }) { Text("Microphone") }
                    OutlinedButton(onClick = { action(UiAction.RestartOnboarding) }) { Text("Setup again") }
                }
                OutlinedButton(onClick = { action(UiAction.RemoveKey) }) { Text("Remove saved API key") }
                Text("Stopping a session releases screen and microphone resources. Your Accessibility permission is not disabled.")
            }
        }

        state.pendingConfirmation?.let { reason ->
            AlertDialog(
                onDismissRequest = { action(UiAction.DismissSensitive) },
                title = { Text("Confirm action") },
                text = { Text(reason) },
                confirmButton = {
                    TextButton(onClick = { action(UiAction.ConfirmSensitive) }) { Text("Approve") }
                },
                dismissButton = {
                    TextButton(onClick = { action(UiAction.DismissSensitive) }) { Text("Cancel") }
                },
            )
        }
    }
}
