package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.DeviceLogEntry
import com.example.data.model.DeviceSessionState
import com.example.data.model.FarmConfig
import com.example.data.telemetry.BrowserTestEngine
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.LocalBrowserSession
import com.example.ui.viewmodel.QfCloudViewModel
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DeviceFullScreenDialog(
    deviceId: String,
    config: FarmConfig,
    localSession: LocalBrowserSession,
    logs: List<DeviceLogEntry>,
    onClose: () -> Unit,
    onRunUrl: (String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onRecover: () -> Unit,
    onSetViewportWidth: (Int) -> Unit,
    onCaptureScreenshotDone: (String) -> Unit,
    onDiagnosticsDone: (
        url: String,
        loadTimeMs: Long,
        httpStatusCode: Int,
        responsivePassed: Boolean,
        brokenLinksCount: Int,
        errorDetails: String,
        screenshotFileName: String
    ) -> Unit,
    onAppendLog: (String, String, String) -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val isLocalNode = deviceId == QfCloudViewModel.LOCAL_DEVICE_ID

    var addressText by remember(localSession.currentUrl) { mutableStateOf(localSession.currentUrl) }
    var showLogsDrawer by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var loadStartElapsed by remember { mutableLongStateOf(0L) }
    var lastHttpCode by remember { mutableIntStateOf(200) }
    var lastPageError by remember { mutableStateOf("") }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Trigger manual screenshot capture when requested via ViewModel / AI Agent
    LaunchedEffect(localSession.captureScreenshotNonce) {
        if (localSession.captureScreenshotNonce > 0L) {
            webViewRef?.let { wv ->
                val file = BrowserTestEngine.captureWebViewScreenshot(context, wv, "qf_manual")
                if (file != null) onCaptureScreenshotDone(file)
            }
        }
    }

    // Pause / Resume WebView timers honestly
    LaunchedEffect(localSession.sessionState) {
        val wv = webViewRef ?: return@LaunchedEffect
        when (localSession.sessionState) {
            DeviceSessionState.PAUSED -> wv.onPause()
            DeviceSessionState.RUNNING -> wv.onResume()
            DeviceSessionState.STOPPED -> wv.stopLoading()
            else -> Unit
        }
    }

    // Reload when loadRequestNonce updates
    LaunchedEffect(localSession.loadRequestNonce) {
        if (localSession.loadRequestNonce > 0L) {
            val headers = mapOf("Accept-Language" to config.languageTag)
            webViewRef?.loadUrl(localSession.currentUrl, headers)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Fullscreen Console Toolbar
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("fullscreen_close_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Column {
                                Text(
                                    text = deviceId,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${config.activeCountryCode} • ${config.languageTag} • ${localSession.viewportWidthDp}dp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isLocalNode) {
                            StatusPill(
                                text = localSession.sessionState.name,
                                color = when (localSession.sessionState) {
                                    DeviceSessionState.RUNNING -> EmeraldOnline
                                    DeviceSessionState.PAUSED -> AmberWarning
                                    DeviceSessionState.ERROR -> RoseError
                                    else -> ElectricBlue
                                },
                                showPulse = localSession.sessionState == DeviceSessionState.RUNNING
                            )
                        } else {
                            StatusPill(text = "OFFLINE SLOT", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (isLocalNode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = addressText,
                                onValueChange = { addressText = it },
                                singleLine = true,
                                label = { Text("Test URL") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fullscreen_url_input")
                            )
                            Button(
                                onClick = { onRunUrl(addressText) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("fullscreen_go_button")
                            ) {
                                Text("Test")
                            }
                        }

                        // Controls Bar: Pause, Resume, Stop, Recover, Viewport, Screenshot, Logs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = onResume) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = EmeraldOnline)
                                }
                                IconButton(onClick = onPause) {
                                    Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = AmberWarning)
                                }
                                IconButton(onClick = onStop) {
                                    Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = RoseError)
                                }
                                IconButton(onClick = onRecover) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Recover Session", tint = ElectricBlue)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = { onSetViewportWidth(360) }) {
                                    Icon(
                                        Icons.Filled.PhoneAndroid,
                                        contentDescription = "Mobile 360dp",
                                        tint = if (localSession.viewportWidthDp <= 420) QuantumPurple else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onSetViewportWidth(768) }) {
                                    Icon(
                                        Icons.Filled.TabletAndroid,
                                        contentDescription = "Tablet 768dp",
                                        tint = if (localSession.viewportWidthDp > 420) QuantumPurple else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        webViewRef?.let { wv ->
                                            val shot = BrowserTestEngine.captureWebViewScreenshot(context, wv, "qf_shot")
                                            if (shot != null) onCaptureScreenshotDone(shot)
                                        }
                                    },
                                    modifier = Modifier.testTag("capture_screenshot_button")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = "Capture Screenshot", tint = ElectricBlue)
                                }
                                IconButton(
                                    onClick = { showLogsDrawer = !showLogsDrawer },
                                    modifier = Modifier.testTag("toggle_logs_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Terminal,
                                        contentDescription = "Toggle Device Logs",
                                        tint = if (showLogsDrawer) QuantumPurple else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLocalNode && pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Viewport or Honest Offline Message
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                if (!isLocalNode) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "$deviceId is Offline / Standby",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "No real physical or remote Android emulator is currently attached to this slot. Configure a Remote Worker Gateway URL in Settings or use QF-LOCAL-01 for live local Chromium compatibility testing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onClose) {
                            Text("Return to Matrix")
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .widthIn(max = localSession.viewportWidthDp.dp)
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(2.dp, ElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            pageProgress = newProgress
                                        }

                                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                            if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                                onAppendLog(deviceId, "JS_ERR", consoleMessage.message())
                                            }
                                            return super.onConsoleMessage(consoleMessage)
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            loadStartElapsed = SystemClock.elapsedRealtime()
                                            lastHttpCode = 200
                                            lastPageError = ""
                                            url?.let { addressText = it }
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                lastPageError = error?.description?.toString() ?: "Page load error"
                                                lastHttpCode = 0
                                            }
                                        }

                                        override fun onReceivedHttpError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            errorResponse: WebResourceResponse?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                lastHttpCode = errorResponse?.statusCode ?: 500
                                                lastPageError = "HTTP ${lastHttpCode} ${errorResponse?.reasonPhrase.orEmpty()}"
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            val wv = view ?: return
                                            val elapsed = (SystemClock.elapsedRealtime() - loadStartElapsed).coerceAtLeast(1L)
                                            val finalUrl = url ?: localSession.currentUrl

                                            wv.evaluateJavascript(
                                                """
                                                (function() {
                                                  var overflow = document.documentElement.scrollWidth > (window.innerWidth + 4);
                                                  var imgs = Array.from(document.querySelectorAll('img'));
                                                  var brokenImgs = imgs.filter(function(i){ return i.complete && i.naturalWidth === 0; }).length;
                                                  var badLinks = Array.from(document.querySelectorAll('a')).filter(function(a){
                                                    var h = a.getAttribute('href');
                                                    return !h || h === '#' || h.startsWith('javascript:void');
                                                  }).length;
                                                  return JSON.stringify({
                                                    responsive: !overflow,
                                                    broken: brokenImgs + badLinks
                                                  });
                                                })();
                                                """.trimIndent()
                                            ) { raw ->
                                                var responsive = true
                                                var broken = 0
                                                try {
                                                    val clean = raw.trim().removeSurrounding("\"").replace("\\\"", "\"")
                                                    val obj = JSONObject(clean)
                                                    responsive = obj.optBoolean("responsive", true)
                                                    broken = obj.optInt("broken", 0)
                                                } catch (_: Exception) {
                                                }
                                                val shot = BrowserTestEngine.captureWebViewScreenshot(ctx, wv, "qf_auto").orEmpty()
                                                onDiagnosticsDone(
                                                    finalUrl,
                                                    elapsed,
                                                    lastHttpCode,
                                                    responsive,
                                                    broken,
                                                    lastPageError,
                                                    shot
                                                )
                                            }
                                        }
                                    }
                                    loadUrl(localSession.currentUrl, mapOf("Accept-Language" to config.languageTag))
                                    webViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Live Device Logs Bottom Panel
            if (showLogsDrawer) {
                Surface(
                    color = Color(0xFF090E1D),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVE DEVICE LOGS (${logs.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldOnline
                            )
                            IconButton(onClick = { showLogsDrawer = false }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Close Logs", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(logs) { entry ->
                                val lvlColor = when (entry.level) {
                                    "ERROR", "JS_ERR" -> RoseError
                                    "WARN" -> AmberWarning
                                    else -> Color(0xFF93C5FD)
                                }
                                Text(
                                    text = "[${entry.level}] ${entry.deviceId}: ${entry.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lvlColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
