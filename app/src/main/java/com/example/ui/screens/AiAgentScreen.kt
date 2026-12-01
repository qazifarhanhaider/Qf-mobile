package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AiCommandRecord
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.PendingAgentConfirmation

@Composable
fun AiAgentScreen(
    commands: List<AiCommandRecord>,
    streamState: AiStreamState,
    pendingConfirmation: PendingAgentConfirmation?,
    onSubmitCommand: (String, String) -> Unit,
    onConfirmSensitiveAction: () -> Unit,
    onCancelSensitiveAction: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var commandInput by remember { mutableStateOf("") }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                commandInput = spoken
                onSubmitCommand(spoken, "VOICE")
            }
        }
    }

    val launchVoiceRecognizer = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a QF Cloud testing command...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            onShowMessage("No speech recognition service available on this device.")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchVoiceRecognizer()
        } else {
            onShowMessage("Microphone permission is required for voice commands.")
        }
    }

    if (pendingConfirmation != null) {
        AlertDialog(
            onDismissRequest = onCancelSensitiveAction,
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = AmberWarning) },
            title = { Text("Confirm Sensitive AI Action") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Action: ${pendingConfirmation.plan.actionType}",
                        style = MaterialTheme.typography.titleMedium,
                        color = QuantumPurple
                    )
                    Text(
                        text = pendingConfirmation.plan.confirmationReason.ifBlank {
                            pendingConfirmation.plan.explanation
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (pendingConfirmation.plan.targetUrl.isNotBlank()) {
                        Text(
                            text = "Target: ${pendingConfirmation.plan.targetUrl}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmSensitiveAction,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("ai_confirm_button")
                ) {
                    Text("Authorize & Run")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelSensitiveAction,
                    modifier = Modifier.testTag("ai_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Command Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = QuantumPurple, modifier = Modifier.size(26.dp))
                    Column {
                        Text("QF AI Agent", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Natural language & voice automation via Gemini",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val quickPrompts = listOf(
                        "Test youtube.com responsiveness",
                        "Launch TikTok browser test",
                        "Switch region to United Kingdom",
                        "Analyze test reports",
                        "Stop all active sessions"
                    )
                    items(quickPrompts) { prompt ->
                        AssistChip(
                            onClick = {
                                commandInput = prompt
                                onSubmitCommand(prompt, "TEXT")
                            },
                            label = { Text(prompt) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = { Text("Ask QF AI Agent to run a test or control nodes...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_command_input")
                    )
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchVoiceRecognizer()
                            else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_mic_button")
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice Command", tint = QuantumPurple)
                    }
                    Button(
                        onClick = {
                            val toSend = commandInput.trim()
                            if (toSend.isNotBlank()) {
                                commandInput = ""
                                onSubmitCommand(toSend, "TEXT")
                            }
                        },
                        enabled = !streamState.isLoading && commandInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Command")
                    }
                }

                if (streamState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (!streamState.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = RoseError.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "AI Error: ${streamState.errorMessage}",
                            color = RoseError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (streamState.streamingAnalysis.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = QuantumPurple.copy(alpha = 0.09f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, QuantumPurple.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Agent Output",
                                style = MaterialTheme.typography.labelMedium,
                                color = QuantumPurple,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = streamState.streamingAnalysis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Command History List
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ai_command_history"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (commands.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(34.dp))
                            Text("No AI Commands Yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Use text or the microphone button to instruct QF AI Agent.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(commands, key = { it.id.ifBlank { it.promptText + it.createdAt?.seconds } }) { record ->
                val statusColor = when (record.executionStatus) {
                    "COMPLETED" -> EmeraldOnline
                    "PENDING_CONFIRM", "EXECUTING" -> AmberWarning
                    "ERROR" -> RoseError
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${record.inputSource} • ${record.interpretedAction}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlue,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(text = record.executionStatus, color = statusColor)
                        }
                        Text(
                            text = record.promptText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (record.agentSummary.isNotBlank()) {
                            Text(
                                text = record.agentSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (record.errorMessage.isNotBlank()) {
                            Text(
                                text = record.errorMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = RoseError
                            )
                        }
                    }
                }
            }
        }
    }
}
