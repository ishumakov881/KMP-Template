@file:OptIn(ExperimentalCupertinoApi::class)

package online.lds.nos.ui.map

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.alexzhirkevich.cupertino.CupertinoActivityIndicator
import io.github.alexzhirkevich.cupertino.CupertinoAlertDialog
import io.github.alexzhirkevich.cupertino.CupertinoButton
import io.github.alexzhirkevich.cupertino.CupertinoButtonDefaults
import io.github.alexzhirkevich.cupertino.CupertinoIcon
import io.github.alexzhirkevich.cupertino.CupertinoIconDefaults
import io.github.alexzhirkevich.cupertino.CupertinoSurface
import io.github.alexzhirkevich.cupertino.CupertinoText
import io.github.alexzhirkevich.cupertino.CupertinoTextField
import io.github.alexzhirkevich.cupertino.ExperimentalCupertinoApi
import io.github.alexzhirkevich.cupertino.default
import io.github.alexzhirkevich.cupertino.destructive
import io.github.alexzhirkevich.cupertino.icons.CupertinoIcons
import io.github.alexzhirkevich.cupertino.icons.outlined.DocOnDoc
import io.github.alexzhirkevich.cupertino.theme.CupertinoTheme
import net.lds.online.network.nos.LeanMapMarker
import net.lds.online.network.nos.resolvedIconUrl

/**
 * Web Leaflet popup parity: details + ping / snmp / node / graphs / maintenance.
 */
@Composable
fun MapMarkerPopup(
    marker: LeanMapMarker,
    pingLoading: Boolean,
    onDismiss: () -> Unit,
    onPing: () -> Unit,
    onOpenPic: () -> Unit,
    onOpenSite: () -> Unit,
    onOpenSnmp: () -> Unit,
    onRequestEnableMaintenance: () -> Unit,
    onDisableMaintenance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textShare = rememberTextShare()
    val deviceWebUi = rememberDeviceWebUi()
    val shareText = remember(marker) { marker.formatShareText() }
    var copiedField by remember(marker) { mutableStateOf<String?>(null) }
    val copyField: (String, String) -> Unit = { label, value ->
        textShare.copy(value)
        copiedField = label
        showCopiedToast("Скопировано: $value")
    }
    CupertinoSurface(
        modifier = modifier.fillMaxWidth(),
        color = CupertinoTheme.colorScheme.secondarySystemGroupedBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val iconUrl = remember(marker) { marker.resolvedIconUrl() }
                if (iconUrl != null) {
                    AsyncImage(
                        model = iconUrl,
                        contentDescription = marker.layer.ifBlank { marker.type },
                        modifier = Modifier.size(28.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                val title = marker.name.ifBlank { "Маркер" }
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CupertinoText(
                        text = title,
                        style = CupertinoTheme.typography.headline,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (title.isNotBlank()) {
                        PopupCopyIcon(
                            copied = copiedField == "Имя",
                            onCopy = { copyField("Имя", title) },
                        )
                    }
                }
                CupertinoButton(
                    onClick = onDismiss,
                    colors = CupertinoButtonDefaults.plainButtonColors(),
                ) { CupertinoText("Закрыть") }
            }

            PopupLine("Тип", marker.type, copiedField, copyField)
            PopupLine("Слой", marker.layer, copiedField, copyField)
            marker.ip?.let { PopupLine("IP", it, copiedField, copyField) }
            marker.siteLabel?.let { PopupLine("Узел", it, copiedField, copyField) }
            marker.place?.let { PopupLine("Адрес", it, copiedField, copyField) }
            marker.deviceModel?.let { PopupLine("Модель", it, copiedField, copyField) }
            marker.serial?.let { PopupLine("Серийник", it, copiedField, copyField) }
            marker.mac?.let { PopupLine("MAC", it, copiedField, copyField) }
            marker.linkDownPorts?.let {
                PopupLine("Нет линков на портах", it, copiedField, copyField)
            }
            if (marker.maintenanceActive) {
                PopupLine(
                    "Техработы",
                    marker.maintenanceText ?: "активны",
                    copiedField,
                    copyField,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (marker.ip != null && marker.pingType != null) {
                    CupertinoButton(
                        onClick = onPing,
                        enabled = !pingLoading,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (pingLoading) CupertinoActivityIndicator()
                        else CupertinoText("Ping")
                    }
                }
                if (marker.ip != null) {
                    CupertinoButton(
                        onClick = onOpenPic,
                        colors = CupertinoButtonDefaults.tintedButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { CupertinoText("Графики") }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (marker.ip != null) {
                    CupertinoButton(
                        onClick = onOpenSnmp,
                        colors = CupertinoButtonDefaults.tintedButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { CupertinoText("SNMP") }
                }
                if (marker.siteId != null) {
                    CupertinoButton(
                        onClick = onOpenSite,
                        colors = CupertinoButtonDefaults.tintedButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { CupertinoText("Узел") }
                }
            }

            // PON: web name → zabbix.lds.online (Custom Tabs / browser), not in-app WebView.
            marker.zabbixUrl?.let { zabbixUrl ->
                CupertinoButton(
                    onClick = { deviceWebUi.openUrl(zabbixUrl) },
                    colors = CupertinoButtonDefaults.tintedButtonColors(),
                    modifier = Modifier.fillMaxWidth(),
                ) { CupertinoText("Zabbix") }
            }

            // Device HTTP UI (not NOS): Custom Tabs / browser → http://{ip}/
//            marker.ip?.let { ip ->
//                if (httpUrlForDeviceIp(ip) != null) {
//                    CupertinoButton(
//                        onClick = { deviceWebUi.openHttp(ip) },
//                        colors = CupertinoButtonDefaults.tintedButtonColors(),
//                        modifier = Modifier.fillMaxWidth(),
//                    ) { CupertinoText("Веб-морда") }
//                }
//            }

            if (marker.maintenanceId != null) {
                CupertinoButton(
                    onClick = {
                        if (marker.maintenanceActive) onDisableMaintenance()
                        else onRequestEnableMaintenance()
                    },
                    colors = CupertinoButtonDefaults.tintedButtonColors(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CupertinoText(
                        if (marker.maintenanceActive) "Снять техработы" else "Техработы",
                    )
                }
            }

            // Mobile-only (not on web): share real marker fields to apps / clipboard.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CupertinoButton(
                    onClick = {
                        textShare.copy(shareText)
                        copiedField = null
                        showCopiedToast("Скопировано")
                    },
                    colors = CupertinoButtonDefaults.tintedButtonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    CupertinoText("Копировать")
                }
                CupertinoButton(
                    onClick = { textShare.share(shareText) },
                    colors = CupertinoButtonDefaults.tintedButtonColors(),
                    modifier = Modifier.weight(1f),
                ) { CupertinoText("Поделиться") }
            }
        }
    }
}

@Composable
private fun PopupLine(
    label: String,
    value: String,
    copiedField: String?,
    onCopy: (label: String, value: String) -> Unit,
) {
    if (value.isBlank()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        CupertinoText(
            text = label,
            style = CupertinoTheme.typography.footnote,
            color = CupertinoTheme.colorScheme.secondaryLabel,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CupertinoText(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
            )
            PopupCopyIcon(
                copied = copiedField == label,
                onCopy = { onCopy(label, value) },
            )
        }
    }
}

@Composable
private fun PopupCopyIcon(
    copied: Boolean,
    onCopy: () -> Unit,
) {
    CupertinoIcon(
        imageVector = CupertinoIcons.Default.DocOnDoc,
        contentDescription = "Копировать",
        tint = if (copied) {
            CupertinoTheme.colorScheme.accent
        } else {
            CupertinoTheme.colorScheme.secondaryLabel
        },
        modifier = Modifier
            .pointerInput(Unit) { detectTapGestures { onCopy() } }
            .size(CupertinoIconDefaults.MediumSize),
    )
}

@Composable
fun MapMaintenanceCommentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    CupertinoAlertDialog(
        onDismissRequest = onDismiss,
        title = { CupertinoText("Техработы") },
        message = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CupertinoText("Комментарий")
                CupertinoTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        default(onClick = { onConfirm(text) }) { CupertinoText("Ok") }
        destructive(onClick = onDismiss) { CupertinoText("Отмена") }
    }
}
