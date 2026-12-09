package com.example.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.local.LocalLogger

data class HotspotInfo(
    val isActive: Boolean = false,
    val ssid: String = "",
    val passphrase: String = "",
    val statusMessage: String = ""
)

/**
 * Manages Android LocalOnlyHotspot (API 26+) so one phone can host an offline Wi-Fi Hotspot
 * with zero internet/cellular data usage.
 */
class HotspotController(
    private val context: Context,
    private val logger: LocalLogger
) {
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    @SuppressLint("MissingPermission")
    fun startLocalHotspot(
        onResult: (HotspotInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onError("بۇ ئۈسكۈنىدە سىستېما تەڭشىكىدىن Wi-Fi قىزىق نۇقتىسىنى ئېچىڭ.")
            return
        }
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifiManager == null) {
            onError("Wi-Fi مۇلازىمىتى تېپىلمىدى.")
            return
        }
        stopHotspot()
        runCatching {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
                        reservation = res
                        val ssid: String
                        val pass: String
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val cfg = res.softApConfiguration
                            ssid = cfg.ssid ?: "Uchqur-Hotspot"
                            pass = cfg.passphrase ?: ""
                        } else {
                            @Suppress("DEPRECATION")
                            val cfg = res.wifiConfiguration
                            ssid = cfg?.SSID ?: "Uchqur-Hotspot"
                            pass = cfg?.preSharedKey ?: ""
                        }
                        logger.info("Hotspot", "يەرلىك قىزىق نۇقتا قۇرۇلدى: $ssid")
                        onResult(
                            HotspotInfo(
                                isActive = true,
                                ssid = ssid,
                                passphrase = pass,
                                statusMessage = "قىزىق نۇقتا ئوچۇق"
                            )
                        )
                    }

                    override fun onStopped() {
                        reservation = null
                        onResult(HotspotInfo(isActive = false, statusMessage = "قىزىق نۇقتا تاقالدى"))
                    }

                    override fun onFailed(reason: Int) {
                        reservation = null
                        val msg = when (reason) {
                            ERROR_NO_CHANNEL -> "Wi-Fi قانىلى تېپىلمىدى، Wi-Fi نى ئېچىپ قايتا سىناڭ."
                            ERROR_INCOMPATIBLE_MODE -> "قىزىق نۇقتا ئاللىقاچان باشقا ئەپ تەرىپىدىن ئىشلىتىلىۋاتىدۇ."
                            else -> "يەرلىك قىزىق نۇقتا قۇرالمىدى. سىستېمىدىكى قىزىق نۇقتىنى قولدا ئېچىپمۇ ئىشلىتەلەيسىز."
                        }
                        logger.warn("Hotspot", "قىزىق نۇقتا مەغلۇپ بولدى: $reason")
                        onError(msg)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }.onFailure { ex ->
            logger.error("Hotspot", "قىزىق نۇقتا ھوقۇقى ياكى خاتالىقى", ex)
            onError("قىزىق نۇقتا ئېچىش ئۈچۈن يېقىن ئەتراپتىكى Wi-Fi ھوقۇقىغا رۇخسەت بېرىڭ ياكى سىستېما قىزىق نۇقتىسىنى ئېچىڭ.")
        }
    }

    fun stopHotspot() {
        runCatching { reservation?.close() }
        reservation = null
    }
}
