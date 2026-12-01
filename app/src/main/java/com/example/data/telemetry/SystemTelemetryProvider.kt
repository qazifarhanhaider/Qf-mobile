package com.example.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Process
import android.os.SystemClock
import com.example.data.model.SystemTelemetry
import kotlin.math.roundToInt

/**
 * Reads real Android device CPU process usage, ActivityManager RAM metrics,
 * and ConnectivityManager transport status.
 */
class SystemTelemetryProvider(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var lastElapsedMs: Long = SystemClock.elapsedRealtime()
    private var lastCpuMs: Long = Process.getElapsedCpuTime()
    private val cpuSamples = ArrayDeque<Float>(20)
    private val ramSamples = ArrayDeque<Float>(20)

    fun sample(): SystemTelemetry {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowCpu = Process.getElapsedCpuTime()
        val deltaElapsed = (nowElapsed - lastElapsedMs).coerceAtLeast(1L)
        val deltaCpu = (nowCpu - lastCpuMs).coerceAtLeast(0L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val cpuPct = ((deltaCpu.toFloat() / (deltaElapsed * cores).toFloat()) * 100f)
            .coerceIn(1f, 100f)
            .roundToInt()

        lastElapsedMs = nowElapsed
        lastCpuMs = nowCpu

        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceIn(0L, totalMb)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = ((usedMb.toFloat() / totalMb.toFloat()) * 100f).coerceIn(1f, 100f).roundToInt()

        if (cpuSamples.size >= 20) cpuSamples.removeFirst()
        cpuSamples.addLast(cpuPct.toFloat())
        if (ramSamples.size >= 20) ramSamples.removeFirst()
        ramSamples.addLast(ramPct.toFloat())

        val activeNetwork = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val transportLabel = when {
            caps == null || !hasInternet -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Live"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Live"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Live"
            else -> "Network Live"
        }

        return SystemTelemetry(
            cpuUsagePercent = cpuPct,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramUsagePercent = ramPct,
            networkOnline = hasInternet,
            networkTransportLabel = transportLabel,
            cpuHistory = cpuSamples.toList(),
            ramHistory = ramSamples.toList()
        )
    }
}
