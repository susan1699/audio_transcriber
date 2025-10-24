package com.twinmind.audiotranscriber.presentation.dashboard


import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.presentation.recording.RecordingOverlay
import com.twinmind.audiotranscriber.presentation.recording.RecordingViewModel
import com.twinmind.audiotranscriber.recording.RecordingService
import java.text.SimpleDateFormat
import java.util.Locale
import com.twinmind.audiotranscriber.R
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToSummary: (Long) -> Unit,
    dashboardViewModel: DashboardViewModel = hiltViewModel(), // VM for session list
    recordingViewModel: RecordingViewModel = hiltViewModel() // VM for recording state
) {
    val sessions by dashboardViewModel.sessions.collectAsState()
    val recordingState by recordingViewModel.uiState.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("TwinMind Meetings") }) },
        floatingActionButton = {
            if (!recordingState.isRecording && !recordingState.isPaused) {
                Surface(
                    modifier = Modifier
                        .padding(bottom = 24.dp, end = 16.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            recordingViewModel.sendServiceAction(RecordingService.Actions.START)
                        },
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White, // Indigo tone similar to screenshot
                    tonalElevation = 6.dp,
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .wrapContentSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mic),
                            contentDescription = "Capture Audio",
                            modifier = Modifier.size(20.dp),
                           // tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Capture",
                            color = Color.Blue,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },


                modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {

            // 1. Show the Live Recording Overlay if active
            if (recordingState.isRecording || recordingState.isPaused) {
                RecordingOverlay(
                    recordingState = recordingState,
                    recordingViewModel = recordingViewModel
                )
                Divider()
            }

            // 2. Dashboard List
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    Text("Past Recordings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
                }
                items(sessions, key = { it.id }) { session ->
                    SessionItem(session = session, onNavigateToSummary = onNavigateToSummary)
                }
            }
        }
    }
}

// Placeholder VM - You need to implement this
// class DashboardViewModel ... (Observes Room for sessions)

@Composable
fun SessionItem(session: RecordingSession, onNavigateToSummary: (Long) -> Unit) {
    Card(
        onClick = { onNavigateToSummary(session.id) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(session.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))

            val statusColor = when (session.status) {
                SessionStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                SessionStatus.PENDING_TRANSCRIPTION -> MaterialTheme.colorScheme.secondary
                SessionStatus.TRANSCRIPTION_FAILED -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }

            Text(
                "Status: ${session.status.name.replace("_", " ")}",
                style = MaterialTheme.typography.labelMedium,
                color = statusColor
            )
            val formatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
            Text(
                "Start: ${formatter.format(session.startTimeMillis)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}