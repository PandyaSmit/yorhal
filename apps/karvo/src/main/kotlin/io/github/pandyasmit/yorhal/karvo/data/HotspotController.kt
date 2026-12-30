package io.github.pandyasmit.yorhal.karvo.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import io.github.pandyasmit.yorhal.karvo.model.HotspotMode
import io.github.pandyasmit.yorhal.karvo.model.HotspotSnapshot

class HotspotController(
    context: Context,
    private val onUpdate: (HotspotSnapshot) -> Unit,
) {
    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    @Volatile
    var snapshot: HotspotSnapshot = HotspotSnapshot()
        private set

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot() {
        stop()
        emit(HotspotSnapshot(mode = HotspotMode.STARTING))
        try {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
                        reservation = res
                        val (ssid, pass) = extractCredentials(res)
                        emit(HotspotSnapshot(mode = HotspotMode.LOCAL_ONLY, ssid = ssid, password = pass))
                    }

                    override fun onStopped() {
                        reservation = null
                        emit(HotspotSnapshot(mode = HotspotMode.OFF))
                    }

                    override fun onFailed(reason: Int) {
                        reservation = null
                        val msg = when (reason) {
                            ERROR_NO_CHANNEL -> "No Wi-Fi channel available for Local-Only Hotspot."
                            ERROR_GENERIC -> "Hotspot failed to start (some OEMs block it while Wi-Fi is on)."
                            ERROR_INCOMPATIBLE_MODE -> "Incompatible mode — turn off existing hotspot or use 'Already On? Start'."
                            ERROR_TETHERING_DISALLOWED -> "Hotspot is restricted by device policy."
                            else -> "Could not start Local-Only Hotspot (code $reason)."
                        }
                        emit(HotspotSnapshot(mode = HotspotMode.ERROR, errorMessage = msg))
                    }
                },
                mainHandler,
            )
        } catch (e: SecurityException) {
            emit(
                HotspotSnapshot(
                    mode = HotspotMode.ERROR,
                    errorMessage = "Grant Nearby Wi-Fi / Location permission to start a hotspot.",
                ),
            )
        } catch (e: Exception) {
            emit(
                HotspotSnapshot(
                    mode = HotspotMode.ERROR,
                    errorMessage = e.message ?: "Unable to start Local-Only Hotspot.",
                ),
            )
        }
    }

    fun markManualExisting() {
        releaseReservation()
        emit(HotspotSnapshot(mode = HotspotMode.MANUAL_EXISTING))
    }

    fun stop() {
        releaseReservation()
        emit(HotspotSnapshot(mode = HotspotMode.OFF))
    }

    private fun releaseReservation() {
        try {
            reservation?.close()
        } catch (_: Exception) {
        }
        reservation = null
    }

    private fun extractCredentials(res: WifiManager.LocalOnlyHotspotReservation): Pair<String, String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cfg = res.softApConfiguration
                val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    cfg.wifiSsid?.toString()?.trim('"').orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    cfg.ssid.orEmpty()
                }
                rawSsid to cfg.passphrase.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                val cfg = res.wifiConfiguration
                val ssid = cfg?.SSID?.trim('"').orEmpty()
                val pass = cfg?.preSharedKey.orEmpty()
                ssid to pass
            }
        } catch (_: Exception) {
            "" to ""
        }
    }

    private fun emit(next: HotspotSnapshot) {
        snapshot = next
        onUpdate(next)
    }
}
