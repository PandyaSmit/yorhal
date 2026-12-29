package io.github.pandyasmit.yorhal.siqor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.pandyasmit.yorhal.siqor.MainActivity
import io.github.pandyasmit.yorhal.siqor.R
import io.github.pandyasmit.yorhal.siqor.data.HotspotManager
import io.github.pandyasmit.yorhal.siqor.data.SiqorRepository
import io.github.pandyasmit.yorhal.siqor.model.HotspotRateSample
import io.github.pandyasmit.yorhal.siqor.model.HotspotSession
import io.github.pandyasmit.yorhal.siqor.model.HotspotSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * User-started Foreground Service watchdog for hotspot sessions.
 * Tracks uptime, live throughput & session data via TrafficStats, battery %, temperature,
 * configurable threshold alerts (75/90/100% data cap, low battery, high temp, idle),
 * and logs completed sessions locally via SiqorRepository.
 */
class HotspotWatchdogService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private lateinit var hotspotManager: HotspotManager
    private lateinit var repository: SiqorRepository
    private lateinit var notifManager: NotificationManager

    private var startedAtMs = 0L
    private var baseTx = 0L
    private var baseRx = 0L
    private var prevTx = 0L
    private var prevRx = 0L
    private var prevTickMs = 0L
    private var peakRateBps = 0L
    private var peakTempC = 0f
    private var minBatteryPct = 100
    private var activeTag = "General"
    private var activeInterface = "System"
    private var lastTrafficAtMs = 0L

    private var firedCap75 = false
    private var firedCap90 = false
    private var firedCap100 = false
    private var firedLowBattery = false
    private var firedHighTemp = false
    private var firedIdle = false

    companion object {
        const val ACTION_START = "io.github.pandyasmit.yorhal.siqor.WATCHDOG_START"
        const val ACTION_STOP = "io.github.pandyasmit.yorhal.siqor.WATCHDOG_STOP"
        const val EXTRA_TAG = "session_tag"
        const val CHANNEL_WATCHDOG = "siqor_watchdog"
        const val CHANNEL_ALERTS = "siqor_alerts"
        private const val NOTIF_ID = 4101

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _snapshot = MutableStateFlow(HotspotSnapshot())
        val snapshot: StateFlow<HotspotSnapshot> = _snapshot.asStateFlow()

        private val _rateHistory = MutableStateFlow<List<HotspotRateSample>>(emptyList())
        val rateHistory: StateFlow<List<HotspotRateSample>> = _rateHistory.asStateFlow()

        fun start(context: Context, tag: String = "General") {
            val intent = Intent(context, HotspotWatchdogService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_TAG, tag)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HotspotWatchdogService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        hotspotManager = HotspotManager(this)
        repository = SiqorRepository(this)
        notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finishAndStop("Stopped by user")
                return START_NOT_STICKY
            }
            else -> {
                intent?.getStringExtra(EXTRA_TAG)?.takeIf { it.isNotBlank() }?.let { activeTag = it }
                if (!_isRunning.value) {
                    beginSession()
                }
            }
        }
        return START_STICKY
    }

    private fun beginSession() {
        val now = System.currentTimeMillis()
        startedAtMs = now
        lastTrafficAtMs = now
        val (tx, rx) = hotspotManager.readTotalTrafficBytes()
        baseTx = tx
        baseRx = rx
        prevTx = tx
        prevRx = rx
        prevTickMs = now
        peakRateBps = 0L
        peakTempC = 0f
        minBatteryPct = 100
        firedCap75 = false
        firedCap90 = false
        firedCap100 = false
        firedLowBattery = false
        firedHighTemp = false
        firedIdle = false

        val detected = hotspotManager.detectHotspotInterface()
        activeInterface = detected.interfaceName.ifBlank { "System" }
        _rateHistory.value = emptyList()
        _isRunning.value = true

        val initial = buildNotification("Watchdog active · waiting for throughput...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, initial)
        }

        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                tick()
                delay(2_000L)
            }
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val dtSec = ((now - prevTickMs) / 1000.0).coerceAtLeast(1.0)
        val (curTx, curRx) = hotspotManager.readTotalTrafficBytes()
        val txSession = (curTx - baseTx).coerceAtLeast(0L)
        val rxSession = (curRx - baseRx).coerceAtLeast(0L)
        val deltaTx = (curTx - prevTx).coerceAtLeast(0L)
        val deltaRx = (curRx - prevRx).coerceAtLeast(0L)
        val txRate = (deltaTx / dtSec).toLong()
        val rxRate = (deltaRx / dtSec).toLong()
        val totalRate = txRate + rxRate
        if (totalRate > peakRateBps) peakRateBps = totalRate
        if (deltaTx + deltaRx > 2048L) lastTrafficAtMs = now

        prevTx = curTx
        prevRx = curRx
        prevTickMs = now

        val det = hotspotManager.detectHotspotInterface()
        if (det.interfaceName.isNotBlank()) activeInterface = det.interfaceName
        val health = hotspotManager.readDeviceHealth()
        if (health.tempCelsius > peakTempC) peakTempC = health.tempCelsius
        if (health.batteryPct in 0..minBatteryPct) minBatteryPct = health.batteryPct
        val uptimeSec = ((now - startedAtMs) / 1000L).coerceAtLeast(0L)
        val prefs = repository.loadPrefs()

        var alertText = ""
        if (prefs.alertsEnabled) {
            val totalMb = (txSession + rxSession) / (1024.0 * 1024.0)
            val cap = prefs.dataCapMb.toDouble()
            if (cap > 0) {
                val pct = (totalMb / cap) * 100.0
                if (pct >= 100 && !firedCap100) {
                    firedCap100 = true
                    alertText = "Data cap reached (${prefs.dataCapMb} MB)."
                    postAlert("Data cap reached", "Hotspot watchdog crossed ${prefs.dataCapMb} MB this session.")
                } else if (pct >= 90 && !firedCap90) {
                    firedCap90 = true
                    alertText = "90% of session data cap used."
                    postAlert("90% data cap used", "Approaching ${prefs.dataCapMb} MB hotspot limit.")
                } else if (pct >= 75 && !firedCap75) {
                    firedCap75 = true
                    alertText = "75% of session data cap used."
                    postAlert("75% data cap used", "Used ${totalMb.toInt()} MB of ${prefs.dataCapMb} MB.")
                }
            }
            if (health.batteryPct in 1..prefs.lowBatteryAlertPct && !health.isCharging && !firedLowBattery) {
                firedLowBattery = true
                alertText = "Battery low (${health.batteryPct}%)."
                postAlert("Low battery (${health.batteryPct}%)", "Consider plugging in while running hotspot.")
            }
            if (health.tempCelsius >= prefs.highTempAlertC && !firedHighTemp) {
                firedHighTemp = true
                alertText = "Device warm (${"%.1f".format(health.tempCelsius)}°C)."
                postAlert("High device temp", "Phone reached ${"%.1f".format(health.tempCelsius)}°C during hotspot session.")
            }
            if (prefs.idleAlertMinutes > 0 && !firedIdle) {
                val idleMs = now - lastTrafficAtMs
                if (idleMs >= prefs.idleAlertMinutes * 60_000L) {
                    firedIdle = true
                    alertText = "No hotspot traffic for ${prefs.idleAlertMinutes} min."
                    postAlert("Hotspot idle", "Minimal data transferred for ${prefs.idleAlertMinutes} minutes.")
                }
            }
        }

        val snap = HotspotSnapshot(
            isActive = det.isActive,
            interfaceName = det.interfaceName.ifBlank { activeInterface },
            localIp = det.localIp,
            subnetCidr = det.subnetCidr,
            txBytesSession = txSession,
            rxBytesSession = rxSession,
            txRateBps = txRate,
            rxRateBps = rxRate,
            uptimeSeconds = uptimeSec,
            batteryPct = health.batteryPct,
            isCharging = health.isCharging,
            tempCelsius = health.tempCelsius,
            startedAtMs = startedAtMs,
            sourceLabel = if (det.isActive) "System Hotspot Active" else "Watchdog Listening",
            alertActive = alertText,
            sessionTag = activeTag,
            peakTempCelsius = peakTempC,
            minBatteryPct = if (minBatteryPct <= 100) minBatteryPct else -1,
        )
        _snapshot.value = snap
        _rateHistory.value = (_rateHistory.value + HotspotRateSample(txRate, rxRate)).takeLast(60)

        val summary = "${formatDuration(uptimeSec)} · ${formatBytes(txSession + rxSession)} · " +
            "↑${formatRate(txRate)} ↓${formatRate(rxRate)} · ${health.batteryPct}% · ${"%.1f".format(health.tempCelsius)}°C"
        notifManager.notify(NOTIF_ID, buildNotification(summary))
    }

    private fun finishAndStop(reason: String) {
        monitorJob?.cancel()
        if (_isRunning.value && startedAtMs > 0L) {
            val now = System.currentTimeMillis()
            val snap = _snapshot.value
            val session = HotspotSession(
                id = UUID.randomUUID().toString().take(8),
                startedAtMs = startedAtMs,
                endedAtMs = now,
                durationSeconds = ((now - startedAtMs) / 1000L).coerceAtLeast(1L),
                txBytes = snap.txBytesSession,
                rxBytes = snap.rxBytesSession,
                peakRateBps = peakRateBps,
                interfaceName = activeInterface,
                mode = "Watchdog",
                endReason = reason,
                tag = activeTag,
                peakTempCelsius = peakTempC,
                minBatteryPct = if (minBatteryPct <= 100) minBatteryPct else -1,
            )
            runCatching { repository.appendSession(session) }
        }
        _isRunning.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_TAB, "HOTSPOT")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, HotspotWatchdogService::class.java).setAction(ACTION_STOP)
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_WATCHDOG)
            .setSmallIcon(R.drawable.ic_tile_radar)
            .setContentTitle("Siqor Hotspot Watchdog")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    private fun postAlert(title: String, body: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_TAB, "HOTSPOT")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 2, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_tile_radar)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()
        notifManager.notify(NOTIF_ID + (System.currentTimeMillis() % 1000).toInt(), notif)
    }

    private fun ensureChannels() {
        val watch = NotificationChannel(
            CHANNEL_WATCHDOG,
            getString(R.string.channel_watchdog_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            getString(R.string.channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        notifManager.createNotificationChannel(watch)
        notifManager.createNotificationChannel(alerts)
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        scope.cancel()
        _isRunning.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

fun formatBytes(bytes: Long): String {
    val b = bytes.coerceAtLeast(0L).toDouble()
    return when {
        b >= 1_073_741_824.0 -> String.format("%.2f GB", b / 1_073_741_824.0)
        b >= 1_048_576.0 -> String.format("%.1f MB", b / 1_048_576.0)
        b >= 1024.0 -> String.format("%.0f KB", b / 1024.0)
        else -> "${bytes.coerceAtLeast(0L)} B"
    }
}

fun formatRate(bps: Long): String {
    val b = bps.coerceAtLeast(0L).toDouble()
    return when {
        b >= 1_048_576.0 -> String.format("%.1f MB/s", b / 1_048_576.0)
        b >= 1024.0 -> String.format("%.0f KB/s", b / 1024.0)
        else -> "${bps.coerceAtLeast(0L)} B/s"
    }
}

fun formatDuration(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0L)
    val h = s / 3600L
    val m = (s % 3600L) / 60L
    val rem = s % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, rem) else String.format("%02d:%02d", m, rem)
}
