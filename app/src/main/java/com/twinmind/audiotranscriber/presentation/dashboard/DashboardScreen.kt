package com.twinmind.audiotranscriber.presentation.dashboard


import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinmind.audiotranscriber.R
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.presentation.recording.RecordingOverlay
import com.twinmind.audiotranscriber.presentation.recording.RecordingViewModel
import com.twinmind.audiotranscriber.recording.RecordingService
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToSummary: (Long) -> Unit,
    dashboardViewModel: DashboardViewModel = hiltViewModel(),
    recordingViewModel: RecordingViewModel = hiltViewModel()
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
                    color = Color.White,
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

            if (recordingState.isRecording || recordingState.isPaused) {
                RecordingOverlay(
                    recordingState = recordingState,
                    recordingViewModel = recordingViewModel
                )
                Divider()
            }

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