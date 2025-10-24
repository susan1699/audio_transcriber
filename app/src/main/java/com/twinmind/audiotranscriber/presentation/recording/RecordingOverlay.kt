package com.twinmind.audiotranscriber.presentation.recording


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.twinmind.audiotranscriber.recording.RecordingService

@Composable
fun RecordingOverlay(
    recordingState: RecordingUiState,
    recordingViewModel: RecordingViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp)
    ) {
        // Status and Timer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = recordingState.timer,
                style = MaterialTheme.typography.headlineMedium
            )

            val statusColor = when {
                recordingState.isLowStorage -> MaterialTheme.colorScheme.error
                recordingState.isPaused -> Color(0xFFFFA726) // Orange
                recordingState.showWarning -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }

            Text(
                text = recordingState.statusText,
                style = MaterialTheme.typography.titleMedium,
                color = statusColor
            )
        }

        Spacer(Modifier.height(16.dp))

        // Control Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // STOP Button (Always visible when a session is active)
            Button(
                onClick = { recordingViewModel.sendServiceAction(RecordingService.Actions.STOP) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Stop")
                Spacer(Modifier.width(8.dp))
                Text("Stop")
            }

            // PAUSE / RESUME Button (Requirement: Handle phone call/focus pause)
            val isCurrentlyPaused = recordingState.isPaused
            val icon = if (isCurrentlyPaused) Icons.Default.PlayArrow else Icons.Default.AccountCircle  // pause
            val action = if (isCurrentlyPaused) RecordingService.Actions.RESUME else RecordingService.Actions.PAUSE

            Button(
                onClick = { recordingViewModel.sendServiceAction(action) },
                enabled = !recordingState.isLowStorage, // Cannot interact if low storage
            ) {
                Icon(icon, contentDescription = if (isCurrentlyPaused) "Resume" else "Pause")
                Spacer(Modifier.width(8.dp))
                Text(if (isCurrentlyPaused) "Resume" else "Pause")
            }
        }
    }
}