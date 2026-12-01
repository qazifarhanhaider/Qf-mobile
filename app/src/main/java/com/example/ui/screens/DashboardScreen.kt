package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceSessionState
import com.example.data.model.FarmConfig
import com.example.data.model.RemoteGatewayStatus
import com.example.data.model.SystemTelemetry
import com.example.data.model.TestReport
import com.example.data.telemetry.BrowserTestEngine
import com.example.ui.components.CapacityConfigDialog
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SparklineTelemetryCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.LocalBrowserSession

@Composable
fun DashboardScreen(
    config: FarmConfig,
    telemetry: SystemTelemetry,
    gatewayStatus: RemoteGatewayStatus,
    localSession: LocalBrowserSession,
    reports: List<TestReport>,
    onUpdateCapacity: (Long) -> Unit,
    onRunUrlTest: (String, String?) -> Unit,
    onOpenGatewaySettings: () -> Unit,
    onOpenLocalDeviceFullscreen: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf(localSession.currentUrl) }
    var selectedPlatform by remember { mutableStateOf("YouTube") }
    var showCapacityDialog by remember { mutableStateOf(false) }

    val onlineCount = 1 + gatewayStatus.remoteDevices.count { it.sessionState != DeviceSessionState.OFFLINE }
    val offlineCount = (config.provisionedCapacity - onlineCount).coerceAtLeast(0L)
    val runningSessions = (if (localSession.sessionState == DeviceSessionState.RUNNING) 1 else 0) +
        gatewayStatus.remoteDevices.count { it.sessionState == DeviceSessionState.RUNNING }
    val completedTasks = reports.count { it.status == "SUCCESS" }
    val failedTasks = reports.count { it.status == "FAILED" }

    if (showCapacityDialog) {
        CapacityConfigDialog(
            currentCapacity = config.provisionedCapacity,
            onDismiss = { showCapacityDialog = false },
            onSave = {
                onUpdateCapacity(it)
                showCapacityDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Cluster Status Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(ElectricBlue.copy(alpha = 0.5f), QuantumPurple.copy(alpha = 0.5f))),
                        MaterialTheme.shapes.large
                    )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_farm_hero_banner),
                        contentDescription = "QF Device Farm Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x66060914), Color(0xE6060914))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (telemetry.networkOnline) "SYSTEM LIVE • ${telemetry.networkTransportLabel}" else "NETWORK OFFLINE",
                                color = if (telemetry.networkOnline) EmeraldOnline else RoseError,
                                showPulse = telemetry.networkOnline
                            )
                            IconButton(
                                onClick = onOpenGatewaySettings,
                                modifier = Modifier.testTag("dashboard_gateway_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Configure Worker Gateway",
                                    tint = Color.White
                                )
                            }
                        }
                        Text(
                            text = "QF Mobile Cloud Control",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(text = "Region: ${config.activeCountryCode} (${config.languageTag})", color = CyanPulse)
                            if (config.simulationDemoMode) {
                                StatusPill(text = "DEMO SIM ON", color = AmberWarning)
                            }
                        }
                    }
                }
            }
        }

        // Capacity & Device KPI Row 1
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), MaterialTheme.shapes.medium),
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
                                text = "Total Capacity",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { showCapacityDialog = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("edit_capacity_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Change Capacity",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "%,d".format(config.provisionedCapacity),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap tune icon to adjust",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                MetricStatCard(
                    title = "Online Devices",
                    value = "$onlineCount",
                    subtitle = "1 Local + ${gatewayStatus.remoteDevices.size} Remote",
                    icon = Icons.Filled.Devices,
                    accentColor = EmeraldOnline,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Row 2: Offline & Running
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricStatCard(
                    title = "Offline / Standby",
                    value = "%,d".format(offlineCount),
                    subtitle = "Unattached worker slots",
                    icon = Icons.Filled.CloudOff,
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Running Sessions",
                    value = "$runningSessions",
                    subtitle = "Local state: ${localSession.sessionState.name}",
                    icon = Icons.Filled.Speed,
                    accentColor = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Row 3: Completed & Failed Tasks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricStatCard(
                    title = "Completed Tasks",
                    value = "$completedTasks",
                    subtitle = "Verified compatibility runs",
                    icon = Icons.Filled.CheckCircle,
                    accentColor = QuantumPurple,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Failed Tasks",
                    value = "$failedTasks",
                    subtitle = "HTTP or DOM errors logged",
                    icon = Icons.Filled.ErrorOutline,
                    accentColor = RoseError,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Real CPU & RAM Monitoring
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SparklineTelemetryCard(
                    title = "Host CPU Load",
                    valueText = "${telemetry.cpuUsagePercent}%",
                    detailText = "Real process CPU delta",
                    samples = telemetry.cpuHistory,
                    lineColor = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                SparklineTelemetryCard(
                    title = "Host RAM Usage",
                    valueText = "${telemetry.ramUsagePercent}%",
                    detailText = "${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB",
                    samples = telemetry.ramHistory,
                    lineColor = QuantumPurple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Platform Selection & Chrome Browser Testing Launcher
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), MaterialTheme.shapes.large)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Platform & URL Compatibility Lab",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Authorized link opening & live Chromium diagnostics",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = ElectricBlue
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isTikTok = selectedPlatform == "TikTok"
                        Button(
                            onClick = {
                                selectedPlatform = "TikTok"
                                urlInput = "https://www.tiktok.com"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTikTok) QuantumPurple else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isTikTok) Color.White else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("platform_tiktok_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TikTok")
                        }

                        val isYouTube = selectedPlatform == "YouTube"
                        Button(
                            onClick = {
                                selectedPlatform = "YouTube"
                                urlInput = "https://www.youtube.com"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isYouTube) ElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isYouTube) Color.White else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("platform_youtube_button")
                        ) {
                            Icon(Icons.Filled.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("YouTube")
                        }
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            selectedPlatform = BrowserTestEngine.detectPlatformLabel(it)
                        },
                        label = { Text("Target Test URL") },
                        placeholder = { Text("https://www.youtube.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRunUrlTest(urlInput, selectedPlatform) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_compatibility_test_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run Browser Test")
                        }

                        OutlinedButton(
                            onClick = {
                                BrowserTestEngine.openInExternalBrowser(context, urlInput)
                                    .onFailure { onShowMessage("No external browser available to open URL.") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_external_browser_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Chrome")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chrome")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Local Node: QF-LOCAL-01",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${localSession.sessionState.name} • Last load ${localSession.lastLoadTimeMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenLocalDeviceFullscreen,
                                modifier = Modifier.testTag("dashboard_open_local_node")
                            ) {
                                Text("Open Screen")
                            }
                        }
                    }
                }
            }
        }
    }
}
