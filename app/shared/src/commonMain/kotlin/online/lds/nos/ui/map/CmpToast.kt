package online.lds.nos.ui.map

import androidx.compose.runtime.Composable

/** CMPToast (`network.chaintech:cmptoast`) — no JS artifact; actuals per platform. */
expect fun showCopiedToast(message: String)

/** Desktop / Wasm host; no-op on Android/iOS/JS. */
@Composable
expect fun CmpToastHost()
