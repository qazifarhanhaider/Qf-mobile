package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FarmConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provisionedCapacity: Long = 10000L,
    val workerEndpointUrl: String = "",
    val activeCountryCode: String = "US",
    val languageTag: String = "en-US",
    val timezoneId: String = "America/New_York",
    val simulationDemoMode: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CountryProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val countryCode: String = "US",
    val countryName: String = "United States",
    val languageTag: String = "en-US",
    val timezoneId: String = "America/New_York",
    val viewportWidthDp: Long = 390L,
    val regionNotes: String = "",
    val active: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val email: String = "",
    val platform: String = "YouTube",
    val loginStatus: String = "ACTIVE",
    val sessionExpiresAtEpochMs: Long = 0L,
    val hasStoredSecret: Boolean = false,
    val keyAlias: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "QF-LOCAL-01",
    val platform: String = "Custom",
    val testUrl: String = "",
    val countryCode: String = "US",
    val status: String = "RUNNING",
    val startedAtEpochMs: Long = 0L,
    val completedAtEpochMs: Long = 0L,
    val loadingTimeMs: Long = 0L,
    val httpStatusCode: Long = 0L,
    val responsivePassed: Boolean = true,
    val brokenLinksCount: Long = 0L,
    val errorDetails: String = "",
    val screenshotFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiCommandRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val promptText: String = "",
    val inputSource: String = "TEXT",
    val interpretedAction: String = "",
    val targetUrl: String = "",
    val targetDeviceScope: String = "",
    val requiresConfirmation: Boolean = false,
    val executionStatus: String = "EXECUTING",
    val agentSummary: String = "",
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DeviceConnectionType {
    REAL_LOCAL_ENGINE,
    REAL_REMOTE_WORKER,
    OFFLINE_STANDBY,
    SIMULATED_DEMO
}

enum class DeviceSessionState {
    IDLE,
    RUNNING,
    PAUSED,
    STOPPED,
    ERROR,
    OFFLINE
}

data class DeviceNode(
    val slotNumber: Int,
    val deviceId: String,
    val label: String,
    val connectionType: DeviceConnectionType,
    val sessionState: DeviceSessionState,
    val currentUrl: String = "",
    val platform: String = "",
    val countryCode: String = "US",
    val lastLoadTimeMs: Long = 0L,
    val lastScreenshotPath: String = "",
    val osVersion: String = "Android",
    val errorBanner: String = ""
)

data class SystemTelemetry(
    val cpuUsagePercent: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramUsagePercent: Int = 0,
    val networkOnline: Boolean = false,
    val networkTransportLabel: String = "Offline",
    val cpuHistory: List<Float> = emptyList(),
    val ramHistory: List<Float> = emptyList()
)

data class DeviceLogEntry(
    val timestampEpochMs: Long,
    val deviceId: String,
    val level: String,
    val message: String
)

data class RemoteGatewayStatus(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val message: String = "No remote worker API configured (Local Engine active)",
    val remoteDevices: List<DeviceNode> = emptyList()
)

data class AgentCommandPlan(
    val actionType: String,
    val targetUrl: String,
    val platform: String,
    val countryCode: String,
    val deviceScope: String,
    val requiresConfirmation: Boolean,
    val confirmationReason: String,
    val explanation: String
)
