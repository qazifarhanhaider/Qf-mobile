package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.TestReport
import com.example.data.telemetry.BrowserTestEngine
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    reports: List<TestReport>
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var previewScreenshotFile by remember { mutableStateOf<File?>(null) }

    val filtered = remember(reports, statusFilter) {
        when (statusFilter) {
            "SUCCESS" -> reports.filter { it.status == "SUCCESS" }
            "FAILED" -> reports.filter { it.status == "FAILED" }
            else -> reports
        }
    }

    if (previewScreenshotFile != null) {
        AlertDialog(
            onDismissRequest = { previewScreenshotFile = null },
            title = { Text("Captured Screenshot") },
            text = {
                AsyncImage(
                    model = previewScreenshotFile,
                    contentDescription = "Captured test screenshot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { previewScreenshotFile = null }) {
                    Text("Close")
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Compatibility Test Reports", style = MaterialTheme.typography.titleLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ALL", "SUCCESS", "FAILED")) { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("reports_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Assessment, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(36.dp))
                            Text("No Reports Recorded", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Run a TikTok, YouTube, or custom URL browser compatibility test to generate timestamped reports with screenshots.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id.ifBlank { "${it.startedAtEpochMs}_${it.testUrl}" } }) { report ->
                val statusColor = when (report.status) {
                    "SUCCESS" -> EmeraldOnline
                    "FAILED" -> RoseError
                    "RUNNING" -> ElectricBlue
                    else -> AmberWarning
                }
                val fmt = SimpleDateFormat("MMM dd HH:mm:ss", Locale.US)
                val startStr = fmt.format(Date(report.startedAtEpochMs))
                val endStr = if (report.completedAtEpochMs > 0L) fmt.format(Date(report.completedAtEpochMs)) else "Running"
                val shotFile = remember(report.screenshotFileName) {
                    BrowserTestEngine.getScreenshotFile(context, report.screenshotFileName)
                }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = report.deviceId,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricBlue,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(text = "${report.platform} • ${report.countryCode}", color = QuantumPurple)
                            }
                            StatusPill(text = report.status, color = statusColor)
                        }

                        Text(
                            text = report.testUrl,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = "Start: $startStr  •  Done: $endStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Load: ${report.loadingTimeMs}ms", style = MaterialTheme.typography.labelMedium)
                            Text("HTTP: ${report.httpStatusCode}", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "Responsive: ${if (report.responsivePassed) "PASS" else "FAIL"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (report.responsivePassed) EmeraldOnline else RoseError
                            )
                            Text(
                                "Broken links: ${report.brokenLinksCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (report.brokenLinksCount == 0L) MaterialTheme.colorScheme.onSurfaceVariant else AmberWarning
                            )
                        }

                        if (report.errorDetails.isNotBlank()) {
                            Surface(
                                color = RoseError.copy(alpha = 0.1f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = report.errorDetails,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RoseError,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (shotFile != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { previewScreenshotFile = shotFile }
                                        .padding(6.dp)
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = "View Screenshot", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Screenshot: ${report.screenshotFileName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricBlue
                                    )
                                }
                            } else {
                                Text(
                                    text = if (report.screenshotFileName.isBlank()) "No screenshot captured" else "Screenshot: ${report.screenshotFileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = {
                                    val shareBody = """
                                        QF Cloud Test Report
                                        Device: ${report.deviceId}
                                        URL: ${report.testUrl}
                                        Status: ${report.status}
                                        Load Time: ${report.loadingTimeMs} ms
                                        HTTP: ${report.httpStatusCode}
                                        Responsive: ${report.responsivePassed}
                                        Broken Links: ${report.brokenLinksCount}
                                        Errors: ${report.errorDetails.ifBlank { "None" }}
                                    """.trimIndent()
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Test Report"))
                                }
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share Report")
                            }
                        }
                    }
                }
            }
        }
    }
}
