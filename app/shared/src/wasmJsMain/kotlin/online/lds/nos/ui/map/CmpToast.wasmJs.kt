package online.lds.nos.ui.map

import androidx.compose.runtime.Composable
import multiplatform.network.cmptoast.ToastHost
import multiplatform.network.cmptoast.showToast

actual fun showCopiedToast(message: String) {
    showToast(message = message)
}

@Composable
actual fun CmpToastHost() {
    ToastHost()
}
