package com.twinmind.audiotranscriber.presentation.summary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.twinmind.audiotranscriber.data.repository.SummaryStreamState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(
    sessionId: Long,
    viewModel: SummaryViewModel = hiltViewModel()
) {

    val streamState by viewModel.streamState.collectAsState()

    LaunchedEffect(sessionId) {
        viewModel.loadSummary(sessionId)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Meeting Summary") }) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                streamState.isLoading && streamState.summaryText.isEmpty() -> {
                    // Initial loading state
                    CircularProgressIndicator(Modifier.padding(32.dp))
                    Text("Generating summary...", style = MaterialTheme.typography.titleMedium)
                }
                streamState.error != null -> {
                    SummaryErrorState(
                        errorMessage = streamState.error!!,
                        onRetry = { viewModel.retrySummaryGeneration(sessionId) }
                    )
                }
                else -> {
                    SummaryContent(streamState)
                }
            }
        }
    }
}

@Composable
fun SummaryContent(state: SummaryStreamState) {

    val text = state.summaryText
    val sections = remember(text) {
        text.split('\n').filter { it.isNotEmpty() && it.contains(":") }
    }

    Column(Modifier.fillMaxWidth()) {
        if (sections.isEmpty()) {
            Text(
                "Summary",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                text.ifBlank { "No summary available yet." },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
        sections.forEach { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size == 2) {
                val title = parts[0].trim()
                val content = parts[1].trim()

                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 16.dp)
                )
                Text(
                    content,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
        if (state.isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
            Text("Streaming live updates...", style = MaterialTheme.typography.labelMedium)
        }
    }


}

@Composable
fun SummaryErrorState(errorMessage: String, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Error Generating Summary", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
        Text(errorMessage, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Icon(Icons.Default.Refresh, contentDescription = "Retry")
            Spacer(Modifier.width(8.dp))
            Text("Retry")
        }
    }
}