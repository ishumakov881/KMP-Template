package online.lds.nos.ui.map

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberDeviceWebUi(): DeviceWebUi {
    val context = LocalContext.current
    return remember(context) {
        object : DeviceWebUi {
            override fun openHttp(ip: String) {
                openUrl(httpUrlForDeviceIp(ip) ?: return)
            }

            override fun openUrl(url: String) {
                // Chooser (not Custom Tabs): user picks a browser and can edit the URL bar.
                val uri = Uri.parse(url)
                val view = Intent(Intent.ACTION_VIEW, uri)
                val chooser = Intent.createChooser(view, null)
                try {
                    context.startActivity(chooser)
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}
