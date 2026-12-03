package online.lds.nos.ui.map

import androidx.compose.runtime.Composable

/**
 * Opens external http(s) URLs.
 * - [openHttp] (device UI): Android Custom Tabs; iOS Safari sheet; Desktop browse
 * - [openUrl] (Zabbix etc.): Android browser chooser (`ACTION_VIEW`); iOS Safari sheet; Desktop browse
 */
interface DeviceWebUi {
    /** Device HTTP UI: `http://{ip}/` (not NOS pages). */
    fun openHttp(ip: String)

    /** Absolute `http(s)://…` URL (e.g. Zabbix latest.view) — user-facing browser. */
    fun openUrl(url: String)
}

@Composable
expect fun rememberDeviceWebUi(): DeviceWebUi

/** Only dotted IPv4 from markgen — no schemes/paths. */
internal fun httpUrlForDeviceIp(ip: String): String? {
    val trimmed = ip.trim()
    if (!DEVICE_IPV4.matches(trimmed)) return null
    return "http://$trimmed/"
}

private val DEVICE_IPV4 = Regex("""^(?:\d{1,3}\.){3}\d{1,3}$""")
