package com.example.ai

import android.util.Log
import com.example.data.model.AgentCommandPlan
import com.example.data.model.TestReport
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class QfAiAgentService {

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = listOf(
                    "RUN_URL_TEST",
                    "OPEN_TIKTOK",
                    "OPEN_YOUTUBE",
                    "PAUSE_LOCAL_SESSION",
                    "RESUME_LOCAL_SESSION",
                    "STOP_LOCAL_SESSION",
                    "PAUSE_ALL_SESSIONS",
                    "RESUME_ALL_SESSIONS",
                    "STOP_ALL_SESSIONS",
                    "SWITCH_COUNTRY",
                    "CAPTURE_SCREENSHOT",
                    "OPEN_DEVICE_FULLSCREEN",
                    "ANALYZE_REPORTS",
                    "EXPLAIN_STATUS"
                ),
                description = "The authorized QF Cloud testing action to run."
            ),
            "targetUrl" to Schema.string(
                description = "Normalized https URL if testing a webpage/platform, or empty string."
            ),
            "platform" to Schema.string(
                description = "Platform name such as TikTok, YouTube, Chrome Web, or empty string."
            ),
            "countryCode" to Schema.string(
                description = "2-letter ISO country code if switching region (US, GB, CA, DE, JP, AU), or empty string."
            ),
            "deviceScope" to Schema.string(
                description = "Target device scope such as QF-LOCAL-01 or ALL_ACTIVE."
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True for sensitive or bulk actions (stopping sessions, opening external sites, bulk pause/resume, or clearing state)."
            ),
            "confirmationReason" to Schema.string(
                description = "Short explanation shown to user when confirmation is required."
            ),
            "explanation" to Schema.string(
                description = "Clear concise summary of what QF AI Agent will do."
            )
        )
    )

    private val plannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
            }
        )
    }

    private val streamingModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    suspend fun interpretCommand(
        userPrompt: String,
        activeCountryCode: String,
        onlineDevicesCount: Int,
        localNodeState: String,
        recentReportSummary: String
    ): AgentCommandPlan {
        val fullPrompt = """
            You are QF AI Agent inside QF Mobile Cloud (an authorized Android Device Farm & Browser Compatibility Console).
            Safety rules:
            - Only translate authorized UI/browser testing, session control, region switching, screenshot capture, and report analysis commands.
            - Never spoof identities, bypass security/DRM/auth, or fabricate offline devices as online.
            - Mark requiresConfirmation = true for bulk operations (PAUSE_ALL_SESSIONS, RESUME_ALL_SESSIONS, STOP_ALL_SESSIONS), STOP_LOCAL_SESSION, or opening unfamiliar third-party URLs.
            
            Current System Context:
            - Active Country Profile: $activeCountryCode
            - Real Online Devices: $onlineDevicesCount (Local engine: QF-LOCAL-01 is $localNodeState)
            - Recent Test Summary: $recentReportSummary
            
            User Command: "$userPrompt"
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                plannerModel.generateContent(fullPrompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("AI Agent returned an empty response.")
            val json = JSONObject(rawJson)
            AgentCommandPlan(
                actionType = json.optString("actionType", "EXPLAIN_STATUS"),
                targetUrl = json.optString("targetUrl", ""),
                platform = json.optString("platform", ""),
                countryCode = json.optString("countryCode", ""),
                deviceScope = json.optString("deviceScope", "QF-LOCAL-01"),
                requiresConfirmation = json.optBoolean("requiresConfirmation", false),
                confirmationReason = json.optString("confirmationReason", ""),
                explanation = json.optString("explanation", "Command analyzed.")
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Agent timed out", e)
            throw IllegalStateException("QF AI Agent timed out after 60 seconds. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Agent command interpretation failed", e)
            throw e
        }
    }

    fun streamReportAnalysis(reports: List<TestReport>, activeCountry: String): Flow<String> = flow {
        val digest = if (reports.isEmpty()) {
            "No compatibility test reports recorded yet."
        } else {
            reports.take(10).joinToString("\n") { r ->
                "- [${r.status}] ${r.deviceId} | ${r.platform} (${r.countryCode}) | ${r.testUrl} | load=${r.loadingTimeMs}ms | http=${r.httpStatusCode} | responsive=${r.responsivePassed} | brokenLinks=${r.brokenLinksCount} | err=${r.errorDetails}"
            }
        }
        val prompt = """
            You are QF AI Agent. Provide a crisp, actionable 3-bullet engineering diagnostic summary of these real device farm test reports (active region: $activeCountry):
            $digest
        """.trimIndent()

        val sb = StringBuilder()
        withTimeout(60_000L) {
            streamingModel.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    sb.append(text)
                    emit(sb.toString())
                }
            }
        }
        if (sb.isBlank()) {
            throw IllegalStateException("AI Agent returned an empty diagnostic summary.")
        }
    }

    private companion object {
        const val TAG = "QfAiAgentService"
    }
}
