package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DeviceConnectionType
import com.example.data.model.DeviceNode
import com.example.data.model.DeviceSessionState
import com.example.data.model.FarmConfig
import com.example.data.telemetry.BrowserTestEngine
import com.example.ui.components.CapacityConfigDialog
import com.example.ui.components.LivePulseDot
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.QfCloudViewModel

@Composable
fun DeviceGridScreen(
    config: FarmConfig,
    connectedDevices: List<DeviceNode>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onSelectAllOnline: (List<DeviceNode>) -> Unit,
    onClearSelection: () -> Unit,
    onBulkAction: (String) -> Unit,
    onOpenFullscreen: (String) -> Unit,
    onPauseLocal: () -> Unit,
    onResumeLocal: () -> Unit,
    onStopLocal: () -> Unit,
    onRecoverLocal: () -> Unit,
    onUpdateCapacity: (Long) -> Unit
) {
    var activeFilter by remember { mutableStateOf("ALL") }
    var showCapacityDialog by remember { mutableStateOf(false) }

    val totalSlots = config.provisionedCapacity.toInt().coerceIn(1, 10000)
    val connectedBySlot = remember(connectedDevices) {
        connectedDevices.associateBy { it.slotNumber }
    }

    val displayedCount = when (activeFilter) {
        "ONLINE" -> connectedDevices.size
        "RUNNING" -> connectedDevices.count { it.sessionState == DeviceSessionState.RUNNING }
        "OFFLINE" -> (totalSlots - connectedDevices.size).coerceAtLeast(0)
        else -> totalSlots
    }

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

    Column(modifier = Modifier.fillMaxSize()) {
        // Header & Bulk Action Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Device Matrix ($totalSlots Slots)",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${connectedDevices.size} Online • ${(totalSlots - connectedDevices.size).coerceAtLeast(0)} Standby/Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showCapacityDialog = true },
                        modifier = Modifier.testTag("grid_capacity_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Count")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ALL", "ONLINE", "RUNNING", "OFFLINE")) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedIds.isNotEmpty(),
                            onClick = {
                                if (selectedIds.isEmpty()) onSelectAllOnline(connectedDevices)
                                else onClearSelection()
                            },
                            label = {
                                Text(if (selectedIds.isEmpty()) "Select Online" else "Clear (${selectedIds.size})")
                            }
                        )
                    }
                }

                if (selectedIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onBulkAction("PAUSE") },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bulk_pause_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pause")
                        }
                        Button(
                            onClick = { onBulkAction("RESUME") },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bulk_resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Resume")
                        }
                        Button(
                            onClick = { onBulkAction("STOP") },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bulk_stop_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        // Virtualized 10,000-slot Device Screen Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 166.dp),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("device_grid")
        ) {
            items(count = displayedCount, key = { idx -> "${activeFilter}_$idx" }) { index ->
                val node = resolveNodeForIndex(
                    filter = activeFilter,
                    index = index,
                    connectedDevices = connectedDevices,
                    connectedBySlot = connectedBySlot,
                    config = config
                )
                DevicePhoneCard(
                    node = node,
                    selected = node.deviceId in selectedIds,
                    onToggleSelect = { onToggleSelect(node.deviceId) },
                    onOpenFullscreen = { onOpenFullscreen(node.deviceId) },
                    onPause = onPauseLocal,
                    onResume = onResumeLocal,
                    onStop = onStopLocal,
                    onRecover = onRecoverLocal
                )
            }
        }
    }
}

private fun resolveNodeForIndex(
    filter: String,
    index: Int,
    connectedDevices: List<DeviceNode>,
    connectedBySlot: Map<Int, DeviceNode>,
    config: FarmConfig
): DeviceNode {
    if (filter == "ONLINE") return connectedDevices[index]
    if (filter == "RUNNING") {
        return connectedDevices.filter { it.sessionState == DeviceSessionState.RUNNING }[index]
    }
    val slotNumber = if (filter == "OFFLINE") index + 1 + connectedDevices.size else index + 1
    val existing = connectedBySlot[slotNumber]
    if (existing != null) return existing

    val formattedId = "QF-NODE-%04d".format(slotNumber)
    return if (config.simulationDemoMode) {
        DeviceNode(
            slotNumber = slotNumber,
            deviceId = formattedId,
            label = "Simulated Preview Slot",
            connectionType = DeviceConnectionType.SIMULATED_DEMO,
            sessionState = DeviceSessionState.OFFLINE,
            countryCode = config.activeCountryCode,
            osVersion = "Demo Preview"
        )
    } else {
        DeviceNode(
            slotNumber = slotNumber,
            deviceId = formattedId,
            label = "Standby Capacity Slot",
            connectionType = DeviceConnectionType.OFFLINE_STANDBY,
            sessionState = DeviceSessionState.OFFLINE,
            countryCode = config.activeCountryCode,
            osVersion = "Awaiting Worker"
        )
    }
}

@Composable
private fun DevicePhoneCard(
    node: DeviceNode,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onRecover: () -> Unit
) {
    val context = LocalContext.current
    val isRealLocal = node.connectionType == DeviceConnectionType.REAL_LOCAL_ENGINE
    val isRealRemote = node.connectionType == DeviceConnectionType.REAL_REMOTE_WORKER
    val isOnline = isRealLocal || isRealRemote

    val accentColor = when {
        !isOnline && node.connectionType == DeviceConnectionType.SIMULATED_DEMO -> AmberWarning
        !isOnline -> MaterialTheme.colorScheme.outline
        node.sessionState == DeviceSessionState.RUNNING -> EmeraldOnline
        node.sessionState == DeviceSessionState.PAUSED -> AmberWarning
        node.sessionState == DeviceSessionState.ERROR -> RoseError
        else -> ElectricBlue
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected || isOnline) 1.5.dp else 1.dp,
                color = if (selected) QuantumPurple else accentColor.copy(alpha = if (isOnline) 0.8f else 0.45f),
                shape = MaterialTheme.shapes.medium
            )
            .clickable { onOpenFullscreen() }
            .testTag("device_card_${node.deviceId}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Card Header: ID + Checkbox
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LivePulseDot(
                        color = if (isOnline) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        isActive = node.sessionState == DeviceSessionState.RUNNING
                    )
                    Text(
                        text = node.deviceId,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleSelect,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                        contentDescription = "Select ${node.deviceId}",
                        tint = if (selected) QuantumPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Miniature Android Phone Screen Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            if (isOnline) {
                                listOf(Color(0xFF0A1128), Color(0xFF131D3D))
                            } else {
                                listOf(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                        )
                    )
                    .border(
                        2.dp,
                        if (isOnline) ElectricBlue.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                val screenshotFile = remember(node.lastScreenshotPath) {
                    BrowserTestEngine.getScreenshotFile(context, node.lastScreenshotPath)
                }

                if (isRealLocal && screenshotFile != null) {
                    AsyncImage(
                        model = screenshotFile,
                        contentDescription = "Live screenshot for ${node.deviceId}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        StatusPill(
                            text = node.sessionState.name,
                            color = accentColor,
                            showPulse = node.sessionState == DeviceSessionState.RUNNING
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Smartphone,
                            contentDescription = null,
                            tint = if (isOnline) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = when (node.connectionType) {
                                DeviceConnectionType.REAL_LOCAL_ENGINE -> "REAL LOCAL ENGINE"
                                DeviceConnectionType.REAL_REMOTE_WORKER -> "REMOTE WORKER"
                                DeviceConnectionType.SIMULATED_DEMO -> "SIMULATED DEMO"
                                DeviceConnectionType.OFFLINE_STANDBY -> "OFFLINE / STANDBY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        if (isOnline && node.currentUrl.isNotBlank()) {
                            Text(
                                text = node.currentUrl.removePrefix("https://").take(26),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Action Controls
            if (node.deviceId == QfCloudViewModel.LOCAL_DEVICE_ID) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = EmeraldOnline, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = AmberWarning, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = RoseError, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRecover, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Recover", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onOpenFullscreen, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen", tint = QuantumPurple, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${node.countryCode} • ${node.osVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "Inspect Slot",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
