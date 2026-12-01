package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.QfAiAgentService
import com.example.data.model.AgentCommandPlan
import com.example.data.model.AiCommandRecord
import com.example.data.model.CountryProfile
import com.example.data.model.DeviceConnectionType
import com.example.data.model.DeviceLogEntry
import com.example.data.model.DeviceNode
import com.example.data.model.DeviceSessionState
import com.example.data.model.FarmConfig
import com.example.data.model.RemoteGatewayStatus
import com.example.data.model.SystemTelemetry
import com.example.data.model.TestAccount
import com.example.data.model.TestReport
import com.example.data.remote.FarmRepository
import com.example.data.remote.WorkerGatewayClient
import com.example.data.telemetry.BrowserTestEngine
import com.example.data.telemetry.SystemTelemetryProvider
import com.example.security.CredentialVault
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PendingAgentConfirmation(
    val commandId: String,
    val promptText: String,
    val plan: AgentCommandPlan
)

data class LocalBrowserSession(
    val sessionState: DeviceSessionState = DeviceSessionState.IDLE,
    val currentUrl: String = "https://www.youtube.com",
    val platform: String = "YouTube",
    val viewportWidthDp: Int = 390,
    val activeReportId: String? = null,
    val startedAtEpochMs: Long = 0L,
    val lastLoadTimeMs: Long = 0L,
    val lastHttpStatusCode: Int = 200,
    val lastResponsivePassed: Boolean = true,
    val lastBrokenLinksCount: Int = 0,
    val lastScreenshotFileName: String = "",
    val lastError: String = "",
    val loadRequestNonce: Long = 0L,
    val captureScreenshotNonce: Long = 0L
)

data class AiStreamState(
    val isLoading: Boolean = false,
    val streamingAnalysis: String = "",
    val errorMessage: String? = null
)

class QfCloudViewModel(
    private val repository: FarmRepository,
    private val currentUserId: String,
    private val telemetryProvider: SystemTelemetryProvider,
    private val credentialVault: CredentialVault,
    private val workerGatewayClient: WorkerGatewayClient,
    private val aiAgentService: QfAiAgentService
) : ViewModel() {

    val farmConfigState: StateFlow<UiState<FarmConfig>> = repository.observeFarmConfig(currentUserId)
        .map<FarmConfig?, UiState<FarmConfig>> { UiState.Success(it ?: FarmConfig(userId = currentUserId)) }
        .catchFirestore("farm config")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val countryProfilesState: StateFlow<UiState<List<CountryProfile>>> = repository.observeCountryProfiles(currentUserId)
        .map<List<CountryProfile>, UiState<List<CountryProfile>>> { UiState.Success(it) }
        .catchFirestore("country profiles")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val testAccountsState: StateFlow<UiState<List<TestAccount>>> = repository.observeTestAccounts(currentUserId)
        .map<List<TestAccount>, UiState<List<TestAccount>>> { UiState.Success(it) }
        .catchFirestore("test accounts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val testReportsState: StateFlow<UiState<List<TestReport>>> = repository.observeTestReports(currentUserId)
        .map<List<TestReport>, UiState<List<TestReport>>> { UiState.Success(it) }
        .catchFirestore("test reports")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val aiCommandsState: StateFlow<UiState<List<AiCommandRecord>>> = repository.observeAiCommands(currentUserId)
        .map<List<AiCommandRecord>, UiState<List<AiCommandRecord>>> { UiState.Success(it) }
        .catchFirestore("AI commands")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _telemetry = MutableStateFlow(telemetryProvider.sample())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _gatewayStatus = MutableStateFlow(RemoteGatewayStatus())
    val gatewayStatus: StateFlow<RemoteGatewayStatus> = _gatewayStatus.asStateFlow()

    private val _localSession = MutableStateFlow(LocalBrowserSession())
    val localSession: StateFlow<LocalBrowserSession> = _localSession.asStateFlow()

    private val _selectedDeviceIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedDeviceIds: StateFlow<Set<String>> = _selectedDeviceIds.asStateFlow()

    private val _deviceLogs = MutableStateFlow<List<DeviceLogEntry>>(
        listOf(
            DeviceLogEntry(
                timestampEpochMs = System.currentTimeMillis(),
                deviceId = LOCAL_DEVICE_ID,
                level = "INFO",
                message = "Local Android Chromium test engine initialized."
            )
        )
    )
    val deviceLogs: StateFlow<List<DeviceLogEntry>> = _deviceLogs.asStateFlow()

    private val _fullscreenDeviceId = MutableStateFlow<String?>(null)
    val fullscreenDeviceId: StateFlow<String?> = _fullscreenDeviceId.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingAgentConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingAgentConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _aiStreamState = MutableStateFlow(AiStreamState())
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultFarmSetup().onFailure { err ->
                _bannerMessage.value = "Sync warning: ${err.localizedMessage ?: "Failed to initialize farm settings"}"
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _telemetry.value = telemetryProvider.sample()
                delay(1500L)
            }
        }
    }

    private fun <T> Flow<UiState<T>>.catchFirestore(label: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load $label"))
        }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
    }

    // --- Farm Config & Gateway ---

    fun setProvisionedCapacity(capacity: Long) {
        viewModelScope.launch {
            repository.updateFarmCapacity(capacity)
                .onSuccess { appendLog(LOCAL_DEVICE_ID, "INFO", "Updated capacity pool to ${capacity.coerceIn(1L, 10000L)} slots.") }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to update capacity" }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkTheme(enabled).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to update theme"
            }
        }
    }

    fun setSimulationDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSimulationDemoMode(enabled).onSuccess {
                appendLog(
                    LOCAL_DEVICE_ID,
                    "INFO",
                    if (enabled) "Demo Simulation preview enabled (clearly labeled)." else "Demo Simulation preview disabled."
                )
            }
        }
    }

    fun configureAndProbeGateway(endpointUrl: String) {
        viewModelScope.launch {
            repository.updateWorkerEndpoint(endpointUrl)
            val result = workerGatewayClient.probeAndFetchDevices(endpointUrl)
            _gatewayStatus.value = result
            appendLog("GATEWAY", if (result.connected) "INFO" else "WARN", result.message)
        }
    }

    // --- Local & Remote Device Control ---

    fun openDeviceFullscreen(deviceId: String) {
        _fullscreenDeviceId.value = deviceId
    }

    fun closeDeviceFullscreen() {
        _fullscreenDeviceId.value = null
    }

    fun toggleDeviceSelection(deviceId: String) {
        _selectedDeviceIds.value = _selectedDeviceIds.value.let { current ->
            if (deviceId in current) current - deviceId else current + deviceId
        }
    }

    fun selectOnlineDevices(devices: List<DeviceNode>) {
        _selectedDeviceIds.value = devices
            .filter {
                it.connectionType == DeviceConnectionType.REAL_LOCAL_ENGINE ||
                    it.connectionType == DeviceConnectionType.REAL_REMOTE_WORKER
            }
            .map { it.deviceId }
            .toSet()
    }

    fun clearDeviceSelection() {
        _selectedDeviceIds.value = emptySet()
    }

    fun bulkAction(action: String) {
        val selected = _selectedDeviceIds.value
        if (selected.isEmpty()) {
            _bannerMessage.value = "Select at least one device first."
            return
        }
        val includesLocal = LOCAL_DEVICE_ID in selected
        when (action) {
            "PAUSE" -> if (includesLocal) pauseLocalSession()
            "RESUME" -> if (includesLocal) resumeLocalSession()
            "STOP" -> if (includesLocal) stopLocalSession()
        }
        if (!includesLocal) {
            _bannerMessage.value = "Selected slots are unprovisioned/offline. Connect a worker gateway or select QF-LOCAL-01."
        }
    }

    fun startUrlCompatibilityTest(rawUrl: String, explicitPlatform: String? = null) {
        val url = BrowserTestEngine.normalizeTestUrl(rawUrl)
        val platform = explicitPlatform ?: BrowserTestEngine.detectPlatformLabel(url)
        val country = (farmConfigState.value as? UiState.Success)?.data?.activeCountryCode ?: "US"
        val startedMs = System.currentTimeMillis()

        viewModelScope.launch {
            val reportId = repository.createTestReport(
                deviceId = LOCAL_DEVICE_ID,
                platform = platform,
                testUrl = url,
                countryCode = country,
                startedAtEpochMs = startedMs
            ).getOrNull()

            _localSession.value = _localSession.value.copy(
                sessionState = DeviceSessionState.RUNNING,
                currentUrl = url,
                platform = platform,
                activeReportId = reportId,
                startedAtEpochMs = startedMs,
                lastError = "",
                loadRequestNonce = System.currentTimeMillis()
            )
            _fullscreenDeviceId.value = LOCAL_DEVICE_ID
            appendLog(LOCAL_DEVICE_ID, "INFO", "Started compatibility test [$platform / $country] -> $url")
        }
    }

    fun setViewportWidth(widthDp: Int) {
        _localSession.value = _localSession.value.copy(viewportWidthDp = widthDp)
        appendLog(LOCAL_DEVICE_ID, "INFO", "Switched test viewport width to ${widthDp}dp")
    }

    fun pauseLocalSession() {
        _localSession.value = _localSession.value.copy(sessionState = DeviceSessionState.PAUSED)
        appendLog(LOCAL_DEVICE_ID, "WARN", "Session paused on $LOCAL_DEVICE_ID")
    }

    fun resumeLocalSession() {
        _localSession.value = _localSession.value.copy(sessionState = DeviceSessionState.RUNNING)
        appendLog(LOCAL_DEVICE_ID, "INFO", "Session resumed on $LOCAL_DEVICE_ID")
    }

    fun stopLocalSession() {
        val current = _localSession.value
        _localSession.value = current.copy(sessionState = DeviceSessionState.STOPPED)
        appendLog(LOCAL_DEVICE_ID, "WARN", "Session stopped on $LOCAL_DEVICE_ID")
        val reportId = current.activeReportId
        if (!reportId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.finalizeTestReport(
                    reportId = reportId,
                    status = "STOPPED",
                    completedAtEpochMs = System.currentTimeMillis(),
                    loadingTimeMs = current.lastLoadTimeMs,
                    httpStatusCode = current.lastHttpStatusCode.toLong(),
                    responsivePassed = current.lastResponsivePassed,
                    brokenLinksCount = current.lastBrokenLinksCount.toLong(),
                    errorDetails = "Session stopped manually by operator.",
                    screenshotFileName = current.lastScreenshotFileName
                )
            }
        }
    }

    fun recoverLocalSession() {
        val current = _localSession.value
        _localSession.value = current.copy(
            sessionState = DeviceSessionState.RUNNING,
            lastError = "",
            loadRequestNonce = System.currentTimeMillis()
        )
        appendLog(LOCAL_DEVICE_ID, "INFO", "Session recovered; reloading ${current.currentUrl}")
    }

    fun requestScreenshotCapture() {
        _localSession.value = _localSession.value.copy(
            captureScreenshotNonce = System.currentTimeMillis()
        )
    }

    fun onWebViewDiagnosticsCompleted(
        url: String,
        loadTimeMs: Long,
        httpStatusCode: Int,
        responsivePassed: Boolean,
        brokenLinksCount: Int,
        errorDetails: String,
        screenshotFileName: String
    ) {
        val current = _localSession.value
        val succeeded = errorDetails.isBlank() && httpStatusCode in 200..399
        _localSession.value = current.copy(
            sessionState = if (succeeded) DeviceSessionState.IDLE else DeviceSessionState.ERROR,
            currentUrl = url,
            lastLoadTimeMs = loadTimeMs,
            lastHttpStatusCode = httpStatusCode,
            lastResponsivePassed = responsivePassed,
            lastBrokenLinksCount = brokenLinksCount,
            lastScreenshotFileName = screenshotFileName.ifBlank { current.lastScreenshotFileName },
            lastError = errorDetails
        )

        appendLog(
            LOCAL_DEVICE_ID,
            if (succeeded) "INFO" else "ERROR",
            "Completed $url in ${loadTimeMs}ms | HTTP $httpStatusCode | Responsive=$responsivePassed | BrokenLinks=$brokenLinksCount ${if (errorDetails.isNotBlank()) "| $errorDetails" else ""}"
        )

        val reportId = current.activeReportId
        if (!reportId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.finalizeTestReport(
                    reportId = reportId,
                    status = if (succeeded) "SUCCESS" else "FAILED",
                    completedAtEpochMs = System.currentTimeMillis(),
                    loadingTimeMs = loadTimeMs,
                    httpStatusCode = httpStatusCode.toLong(),
                    responsivePassed = responsivePassed,
                    brokenLinksCount = brokenLinksCount.toLong(),
                    errorDetails = errorDetails,
                    screenshotFileName = screenshotFileName.ifBlank { current.lastScreenshotFileName }
                )
                _localSession.value = _localSession.value.copy(activeReportId = null)
            }
        }
    }

    fun onScreenshotCaptured(fileName: String) {
        _localSession.value = _localSession.value.copy(lastScreenshotFileName = fileName)
        appendLog(LOCAL_DEVICE_ID, "INFO", "Captured screenshot: $fileName")
        _bannerMessage.value = "Screenshot saved: $fileName"
    }

    fun appendLog(deviceId: String, level: String, message: String) {
        val entry = DeviceLogEntry(
            timestampEpochMs = System.currentTimeMillis(),
            deviceId = deviceId,
            level = level,
            message = message
        )
        _deviceLogs.value = (listOf(entry) + _deviceLogs.value).take(80)
    }

    // --- Country Profiles ---

    fun selectCountryProfile(profile: CountryProfile) {
        val all = (countryProfilesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.selectActiveCountryProfile(profile, all)
                .onSuccess {
                    appendLog(LOCAL_DEVICE_ID, "INFO", "Active test region set to ${profile.countryName} (${profile.languageTag}, ${profile.timezoneId})")
                    _localSession.value = _localSession.value.copy(viewportWidthDp = profile.viewportWidthDp.toInt())
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to switch country profile" }
        }
    }

    fun addCustomCountryProfile(
        code: String,
        name: String,
        languageTag: String,
        timezoneId: String,
        viewportDp: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addCustomCountryProfile(code, name, languageTag, timezoneId, viewportDp, notes)
                .onSuccess { _bannerMessage.value = "Added regional profile $code" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to add country profile" }
        }
    }

    // --- Encrypted Test Accounts ---

    fun addTestAccount(
        label: String,
        email: String,
        platform: String,
        passwordOrToken: String,
        expiryHours: Long
    ) {
        viewModelScope.launch {
            val accountId = "acc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val keyAlias = "secret_$accountId"
            val stored = credentialVault.storeEncryptedSecret(keyAlias, passwordOrToken)
            val expiresAt = System.currentTimeMillis() + (expiryHours.coerceIn(1L, 720L) * 3_600_000L)
            repository.addTestAccount(
                accountId = accountId,
                label = label,
                email = email,
                platform = platform,
                keyAlias = keyAlias,
                hasStoredSecret = stored,
                expiresAtEpochMs = expiresAt
            ).onSuccess {
                _bannerMessage.value = "Encrypted account saved to Android Keystore & Firestore."
            }.onFailure {
                credentialVault.deleteEncryptedSecret(keyAlias)
                _bannerMessage.value = it.localizedMessage ?: "Failed to save account"
            }
        }
    }

    fun renewAccountSession(account: TestAccount, hours: Long = 24L) {
        viewModelScope.launch {
            val newExpiry = System.currentTimeMillis() + (hours * 3_600_000L)
            repository.updateAccountStatus(account.id, "ACTIVE", newExpiry)
        }
    }

    fun signOutAccountSession(account: TestAccount) {
        viewModelScope.launch {
            repository.updateAccountStatus(account.id, "SIGNED_OUT", System.currentTimeMillis())
        }
    }

    fun deleteTestAccount(account: TestAccount) {
        viewModelScope.launch {
            credentialVault.deleteEncryptedSecret(account.keyAlias)
            repository.deleteTestAccount(account.id)
                .onSuccess { _bannerMessage.value = "Removed test account and wiped Keystore secret." }
        }
    }

    // --- QF AI Agent ---

    fun submitAiCommand(promptText: String, inputSource: String = "TEXT") {
        val trimmed = promptText.trim()
        if (trimmed.isBlank()) return

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState(isLoading = true)
            val activeCountry = (farmConfigState.value as? UiState.Success)?.data?.activeCountryCode ?: "US"
            val onlineCount = 1 + _gatewayStatus.value.remoteDevices.count { it.sessionState != DeviceSessionState.OFFLINE }
            val reports = (testReportsState.value as? UiState.Success)?.data.orEmpty()
            val summary = "${reports.count { it.status == "SUCCESS" }} passed, ${reports.count { it.status == "FAILED" }} failed"

            try {
                val plan = aiAgentService.interpretCommand(
                    userPrompt = trimmed,
                    activeCountryCode = activeCountry,
                    onlineDevicesCount = onlineCount,
                    localNodeState = _localSession.value.sessionState.name,
                    recentReportSummary = summary
                )

                val initialStatus = if (plan.requiresConfirmation) "PENDING_CONFIRM" else "EXECUTING"
                val commandId = repository.createAiCommandRecord(
                    promptText = trimmed,
                    inputSource = inputSource,
                    interpretedAction = plan.actionType,
                    targetUrl = plan.targetUrl,
                    targetDeviceScope = plan.deviceScope,
                    requiresConfirmation = plan.requiresConfirmation,
                    executionStatus = initialStatus,
                    agentSummary = plan.explanation,
                    errorMessage = ""
                ).getOrNull().orEmpty()

                if (plan.requiresConfirmation) {
                    _aiStreamState.value = AiStreamState(isLoading = false)
                    _pendingConfirmation.value = PendingAgentConfirmation(commandId, trimmed, plan)
                } else {
                    executeAgentPlan(commandId, plan)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "QF AI Agent failed to process command."
                _aiStreamState.value = AiStreamState(isLoading = false, errorMessage = errMsg)
                repository.createAiCommandRecord(
                    promptText = trimmed,
                    inputSource = inputSource,
                    interpretedAction = "ERROR",
                    targetUrl = "",
                    targetDeviceScope = LOCAL_DEVICE_ID,
                    requiresConfirmation = false,
                    executionStatus = "ERROR",
                    agentSummary = "",
                    errorMessage = errMsg
                )
            }
        }
    }

    fun confirmPendingAgentAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            executeAgentPlan(pending.commandId, pending.plan)
        }
    }

    fun cancelPendingAgentAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            if (pending.commandId.isNotBlank()) {
                repository.updateAiCommandStatus(
                    commandId = pending.commandId,
                    executionStatus = "CANCELLED",
                    agentSummary = "Cancelled by operator before execution.",
                    errorMessage = ""
                )
            }
        }
    }

    private suspend fun executeAgentPlan(commandId: String, plan: AgentCommandPlan) {
        when (plan.actionType) {
            "OPEN_TIKTOK" -> startUrlCompatibilityTest(plan.targetUrl.ifBlank { "https://www.tiktok.com" }, "TikTok")
            "OPEN_YOUTUBE" -> startUrlCompatibilityTest(plan.targetUrl.ifBlank { "https://www.youtube.com" }, "YouTube")
            "RUN_URL_TEST" -> startUrlCompatibilityTest(plan.targetUrl.ifBlank { "https://www.youtube.com" }, plan.platform.ifBlank { null })
            "PAUSE_LOCAL_SESSION", "PAUSE_ALL_SESSIONS" -> pauseLocalSession()
            "RESUME_LOCAL_SESSION", "RESUME_ALL_SESSIONS" -> resumeLocalSession()
            "STOP_LOCAL_SESSION", "STOP_ALL_SESSIONS" -> stopLocalSession()
            "CAPTURE_SCREENSHOT" -> requestScreenshotCapture()
            "OPEN_DEVICE_FULLSCREEN" -> openDeviceFullscreen(LOCAL_DEVICE_ID)
            "SWITCH_COUNTRY" -> {
                val profiles = (countryProfilesState.value as? UiState.Success)?.data.orEmpty()
                val match = profiles.firstOrNull { it.countryCode.equals(plan.countryCode, ignoreCase = true) }
                if (match != null) selectCountryProfile(match)
            }
            "ANALYZE_REPORTS" -> {
                val reports = (testReportsState.value as? UiState.Success)?.data.orEmpty()
                val country = (farmConfigState.value as? UiState.Success)?.data?.activeCountryCode ?: "US"
                try {
                    aiAgentService.streamReportAnalysis(reports, country).collect { chunk ->
                        _aiStreamState.value = AiStreamState(isLoading = true, streamingAnalysis = chunk)
                    }
                    _aiStreamState.value = _aiStreamState.value.copy(isLoading = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _aiStreamState.value = AiStreamState(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to stream report diagnostics"
                    )
                }
            }
        }

        if (plan.actionType != "ANALYZE_REPORTS") {
            _aiStreamState.value = AiStreamState(isLoading = false, streamingAnalysis = plan.explanation)
        }

        if (commandId.isNotBlank()) {
            repository.updateAiCommandStatus(
                commandId = commandId,
                executionStatus = "COMPLETED",
                agentSummary = plan.explanation,
                errorMessage = ""
            )
        }
    }

    fun buildVisibleDeviceList(
        config: FarmConfig,
        gateway: RemoteGatewayStatus,
        local: LocalBrowserSession
    ): List<DeviceNode> {
        val localNode = DeviceNode(
            slotNumber = 1,
            deviceId = LOCAL_DEVICE_ID,
            label = "Local Chromium Test Engine",
            connectionType = DeviceConnectionType.REAL_LOCAL_ENGINE,
            sessionState = local.sessionState,
            currentUrl = local.currentUrl,
            platform = local.platform,
            countryCode = config.activeCountryCode,
            lastLoadTimeMs = local.lastLoadTimeMs,
            lastScreenshotPath = local.lastScreenshotFileName,
            osVersion = "Android ${android.os.Build.VERSION.RELEASE}",
            errorBanner = local.lastError
        )
        val result = mutableListOf(localNode)
        result.addAll(gateway.remoteDevices)
        return result
    }

    companion object {
        private const val TAG = "QfCloudVM"
        const val LOCAL_DEVICE_ID = "QF-LOCAL-01"
    }
}
