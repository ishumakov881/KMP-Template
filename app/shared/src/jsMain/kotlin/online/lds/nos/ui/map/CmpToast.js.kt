package online.lds.nos.ui.map

import androidx.compose.runtime.Composable

/** cmptoast has no JS target — clipboard copy still works via TextShare. */
actual fun showCopiedToast(message: String) = Unit

@Composable
actual fun CmpToastHost() = Unit
