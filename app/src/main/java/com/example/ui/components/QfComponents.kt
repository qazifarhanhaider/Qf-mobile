package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import kotlin.math.roundToLong

@Composable
fun LivePulseDot(
    color: Color = EmeraldOnline,
    isActive: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = if (isActive) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(9.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    showPulse: Boolean = false
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = Modifier.border(0.75.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showPulse) {
                LivePulseDot(color = color)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MetricStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.medium
        ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SparklineTelemetryCard(
    title: String,
    valueText: String,
    detailText: String,
    samples: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.medium
        ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleLarge,
                    color = lineColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(lineColor.copy(alpha = 0.06f))
            ) {
                if (samples.size >= 2) {
                    val path = Path()
                    val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                    samples.forEachIndexed { idx, pct ->
                        val x = idx * stepX
                        val y = size.height - ((pct.coerceIn(0f, 100f) / 100f) * (size.height - 8f)) - 4f
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                    val lastX = (samples.size - 1) * stepX
                    val lastY = size.height - ((samples.last().coerceIn(0f, 100f) / 100f) * (size.height - 8f)) - 4f
                    drawCircle(color = lineColor, radius = 6f, center = Offset(lastX, lastY))
                }
            }
            Text(
                text = detailText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CapacityConfigDialog(
    currentCapacity: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var sliderVal by remember { mutableFloatStateOf(currentCapacity.toFloat().coerceIn(1f, 10000f)) }
    var textVal by remember { mutableStateOf(currentCapacity.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Device Capacity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Adjust provisioned device farm capacity slots (default 10,000). Unattached slots remain truthfully marked Offline/Standby until a real remote worker connects.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { input ->
                        textVal = input.filter { it.isDigit() }.take(5)
                        textVal.toLongOrNull()?.let { parsed ->
                            sliderVal = parsed.coerceIn(1L, 10000L).toFloat()
                        }
                    },
                    label = { Text("Device Count (1 - 10,000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capacity_input")
                )
                Slider(
                    value = sliderVal,
                    onValueChange = {
                        sliderVal = it
                        textVal = it.roundToLong().coerceIn(1L, 10000L).toString()
                    },
                    valueRange = 1f..10000f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(100L, 1000L, 5000L, 10000L).forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                sliderVal = preset.toFloat()
                                textVal = preset.toString()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (preset >= 1000) "${preset / 1000}k" else "$preset")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalCapacity = (textVal.toLongOrNull() ?: sliderVal.roundToLong()).coerceIn(1L, 10000L)
                    onSave(finalCapacity)
                },
                modifier = Modifier.testTag("capacity_save_button")
            ) {
                Text("Save Capacity")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GatewaySettingsDialog(
    currentEndpoint: String,
    gatewayMessage: String,
    simulationDemoMode: Boolean,
    onToggleSimulationDemo: (Boolean) -> Unit,
    onProbeAndSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var endpoint by remember { mutableStateOf(currentEndpoint) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Worker Gateway & Node Mode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Connect a distributed Android Emulator / Appium Worker API (GET /devices) to bring remote physical or cloud emulators online.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Worker Controller URL (HTTPS)") },
                    placeholder = { Text("https://farm-api.yourdomain.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gateway_url_input")
                )
                Text(
                    text = "Status: $gatewayMessage",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = AmberWarning.copy(alpha = 0.1f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberWarning.copy(alpha = 0.35f), MaterialTheme.shapes.small)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Demo Simulation Preview",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Shows clearly labeled SIMULATED DEMO preview cards for unprovisioned slots.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = simulationDemoMode,
                            onCheckedChange = onToggleSimulationDemo,
                            modifier = Modifier.testTag("simulation_mode_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onProbeAndSave(endpoint)
                    onDismiss()
                },
                modifier = Modifier.testTag("gateway_connect_button")
            ) {
                Text("Connect & Probe")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
