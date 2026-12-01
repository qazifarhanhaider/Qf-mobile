package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AiCommandRecord
import com.example.data.model.CountryProfile
import com.example.data.model.FarmConfig
import com.example.data.model.TestAccount
import com.example.data.model.TestReport
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FarmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Observe Streams (snapshots() + ServerTimestampBehavior.ESTIMATE) ---

    fun observeFarmConfig(userId: String): Flow<FarmConfig?> = flow {
        val path = "users/$userId/farmConfigs/default"
        emitAll(
            userDoc(userId).collection("farmConfigs").document("default")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        FarmConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeCountryProfiles(userId: String): Flow<List<CountryProfile>> = flow {
        val path = "users/$userId/countryProfiles"
        emitAll(
            userDoc(userId).collection("countryProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CountryProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.countryName }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeTestAccounts(userId: String): Flow<List<TestAccount>> = flow {
        val path = "users/$userId/testAccounts"
        emitAll(
            userDoc(userId).collection("testAccounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TestAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeTestReports(userId: String): Flow<List<TestReport>> = flow {
        val path = "users/$userId/testReports"
        emitAll(
            userDoc(userId).collection("testReports")
                .orderBy("startedAtEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TestReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeAiCommands(userId: String): Flow<List<AiCommandRecord>> = flow {
        val path = "users/$userId/aiCommands"
        emitAll(
            userDoc(userId).collection("aiCommands")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AiCommandRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    private fun logFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Seeding & Mutations ---

    suspend fun ensureDefaultFarmSetup(): Result<Unit> {
        var currentPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val configRef = userDoc(uid).collection("farmConfigs").document("default")
            currentPath = configRef.path
            val configSnap = configRef.get().await()
            if (!configSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "provisionedCapacity" to 10000L,
                    "workerEndpointUrl" to "",
                    "activeCountryCode" to "US",
                    "languageTag" to "en-US",
                    "timezoneId" to "America/New_York",
                    "simulationDemoMode" to false,
                    "darkThemeEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                configRef.set(payload).await()
            }

            val profilesCol = userDoc(uid).collection("countryProfiles")
            currentPath = profilesCol.path
            val existingProfiles = profilesCol.limit(1).get().await()
            if (existingProfiles.isEmpty) {
                val defaults = listOf(
                    DefaultCountry("US", "United States", "en-US", "America/New_York", 390L, "Default US mobile Chrome viewport & locale headers", true),
                    DefaultCountry("GB", "United Kingdom", "en-GB", "Europe/London", 390L, "UK English localization & GMT/BST timezone test profile", false),
                    DefaultCountry("CA", "Canada", "en-CA", "America/Toronto", 390L, "Canadian English locale & Eastern timezone test profile", false),
                    DefaultCountry("DE", "Germany", "de-DE", "Europe/Berlin", 390L, "German EU localization & CET timezone test profile", false),
                    DefaultCountry("JP", "Japan", "ja-JP", "Asia/Tokyo", 390L, "Japanese UTF-8 layout & JST timezone test profile", false),
                    DefaultCountry("AU", "Australia", "en-AU", "Australia/Sydney", 412L, "APAC English locale & AEST timezone test profile", false)
                )
                val batch = db.batch()
                defaults.forEach { d ->
                    val ref = profilesCol.document(d.code)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "countryCode" to d.code,
                            "countryName" to d.name,
                            "languageTag" to d.lang,
                            "timezoneId" to d.tz,
                            "viewportWidthDp" to d.width,
                            "regionNotes" to d.notes,
                            "active" to d.active,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateFarmCapacity(capacity: Long): Result<Unit> {
        val clamped = capacity.coerceIn(1L, 10000L)
        return updateFarmConfigFields(mapOf("provisionedCapacity" to clamped))
    }

    suspend fun updateWorkerEndpoint(url: String): Result<Unit> {
        return updateFarmConfigFields(mapOf("workerEndpointUrl" to url.trim().take(500)))
    }

    suspend fun updateDarkTheme(enabled: Boolean): Result<Unit> {
        return updateFarmConfigFields(mapOf("darkThemeEnabled" to enabled))
    }

    suspend fun updateSimulationDemoMode(enabled: Boolean): Result<Unit> {
        return updateFarmConfigFields(mapOf("simulationDemoMode" to enabled))
    }

    private suspend fun updateFarmConfigFields(fields: Map<String, Any>): Result<Unit> {
        var path = "users/unknown/farmConfigs/default"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("farmConfigs").document("default")
            path = ref.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun selectActiveCountryProfile(profile: CountryProfile, allProfiles: List<CountryProfile>): Result<Unit> {
        var path = "users/unknown/countryProfiles"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            allProfiles.forEach { p ->
                if (p.id.isNotBlank()) {
                    val ref = userDoc(uid).collection("countryProfiles").document(p.id)
                    path = ref.path
                    batch.update(
                        ref,
                        mapOf(
                            "active" to (p.id == profile.id),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val cfgRef = userDoc(uid).collection("farmConfigs").document("default")
            batch.update(
                cfgRef,
                mapOf(
                    "activeCountryCode" to profile.countryCode.take(10),
                    "languageTag" to profile.languageTag.take(20),
                    "timezoneId" to profile.timezoneId.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomCountryProfile(
        countryCode: String,
        countryName: String,
        languageTag: String,
        timezoneId: String,
        viewportWidthDp: Long,
        notes: String
    ): Result<Unit> {
        var path = "users/unknown/countryProfiles"
        return try {
            val uid = requireUserId()
            val cleanCode = countryCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(10)
            require(cleanCode.length >= 2) { "Country code must be at least 2 characters." }
            val docId = "${cleanCode}_${UUID.randomUUID().toString().take(6)}"
            val ref = userDoc(uid).collection("countryProfiles").document(docId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "countryCode" to cleanCode,
                "countryName" to countryName.trim().take(60),
                "languageTag" to languageTag.trim().take(20),
                "timezoneId" to timezoneId.trim().take(60),
                "viewportWidthDp" to viewportWidthDp.coerceIn(240L, 1920L),
                "regionNotes" to notes.trim().take(300),
                "active" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTestAccount(
        accountId: String,
        label: String,
        email: String,
        platform: String,
        keyAlias: String,
        hasStoredSecret: Boolean,
        expiresAtEpochMs: Long
    ): Result<Unit> {
        var path = "users/unknown/testAccounts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("testAccounts").document(accountId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "label" to label.trim().take(80),
                "email" to email.trim().take(150),
                "platform" to platform.trim().take(40),
                "loginStatus" to "ACTIVE",
                "sessionExpiresAtEpochMs" to expiresAtEpochMs.coerceAtLeast(0L),
                "hasStoredSecret" to hasStoredSecret,
                "keyAlias" to keyAlias.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountStatus(
        accountId: String,
        status: String,
        newExpiryEpochMs: Long
    ): Result<Unit> {
        var path = "users/unknown/testAccounts/$accountId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("testAccounts").document(accountId)
            path = ref.path
            ref.update(
                mapOf(
                    "loginStatus" to status,
                    "sessionExpiresAtEpochMs" to newExpiryEpochMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTestAccount(accountId: String): Result<Unit> {
        var path = "users/unknown/testAccounts/$accountId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("testAccounts").document(accountId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createTestReport(
        deviceId: String,
        platform: String,
        testUrl: String,
        countryCode: String,
        startedAtEpochMs: Long
    ): Result<String> {
        var path = "users/unknown/testReports"
        return try {
            val uid = requireUserId()
            val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = userDoc(uid).collection("testReports").document(reportId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "deviceId" to deviceId.take(64),
                "platform" to platform.take(40),
                "testUrl" to testUrl.take(1000),
                "countryCode" to countryCode.take(10),
                "status" to "RUNNING",
                "startedAtEpochMs" to startedAtEpochMs.coerceAtLeast(0L),
                "completedAtEpochMs" to 0L,
                "loadingTimeMs" to 0L,
                "httpStatusCode" to 0L,
                "responsivePassed" to true,
                "brokenLinksCount" to 0L,
                "errorDetails" to "",
                "screenshotFileName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(reportId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun finalizeTestReport(
        reportId: String,
        status: String,
        completedAtEpochMs: Long,
        loadingTimeMs: Long,
        httpStatusCode: Long,
        responsivePassed: Boolean,
        brokenLinksCount: Long,
        errorDetails: String,
        screenshotFileName: String
    ): Result<Unit> {
        var path = "users/unknown/testReports/$reportId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("testReports").document(reportId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to status,
                    "completedAtEpochMs" to completedAtEpochMs.coerceAtLeast(0L),
                    "loadingTimeMs" to loadingTimeMs.coerceAtLeast(0L),
                    "httpStatusCode" to httpStatusCode.coerceIn(0L, 999L),
                    "responsivePassed" to responsivePassed,
                    "brokenLinksCount" to brokenLinksCount.coerceAtLeast(0L),
                    "errorDetails" to errorDetails.take(1000),
                    "screenshotFileName" to screenshotFileName.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAiCommandRecord(
        promptText: String,
        inputSource: String,
        interpretedAction: String,
        targetUrl: String,
        targetDeviceScope: String,
        requiresConfirmation: Boolean,
        executionStatus: String,
        agentSummary: String,
        errorMessage: String
    ): Result<String> {
        var path = "users/unknown/aiCommands"
        return try {
            val uid = requireUserId()
            val commandId = "cmd_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = userDoc(uid).collection("aiCommands").document(commandId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "promptText" to promptText.trim().take(1000).ifEmpty { "Empty command" },
                "inputSource" to if (inputSource == "VOICE") "VOICE" else "TEXT",
                "interpretedAction" to interpretedAction.take(100).ifEmpty { "EXPLAIN_STATUS" },
                "targetUrl" to targetUrl.take(1000),
                "targetDeviceScope" to targetDeviceScope.take(100),
                "requiresConfirmation" to requiresConfirmation,
                "executionStatus" to executionStatus,
                "agentSummary" to agentSummary.take(2000),
                "errorMessage" to errorMessage.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(commandId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAiCommandStatus(
        commandId: String,
        executionStatus: String,
        agentSummary: String,
        errorMessage: String
    ): Result<Unit> {
        var path = "users/unknown/aiCommands/$commandId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("aiCommands").document(commandId)
            path = ref.path
            ref.update(
                mapOf(
                    "executionStatus" to executionStatus,
                    "agentSummary" to agentSummary.take(2000),
                    "errorMessage" to errorMessage.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private data class DefaultCountry(
        val code: String,
        val name: String,
        val lang: String,
        val tz: String,
        val width: Long,
        val notes: String,
        val active: Boolean
    )
}
