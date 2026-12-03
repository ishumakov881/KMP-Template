@file:OptIn(ExperimentalCupertinoApi::class)

package online.lds.nos.ui.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.alexzhirkevich.cupertino.CupertinoActivityIndicator
import io.github.alexzhirkevich.cupertino.CupertinoAlertDialog
import io.github.alexzhirkevich.cupertino.CupertinoIcon
import io.github.alexzhirkevich.cupertino.CupertinoSearchTextField
import io.github.alexzhirkevich.cupertino.CupertinoSegmentedControl
import io.github.alexzhirkevich.cupertino.CupertinoSegmentedControlTab
import io.github.alexzhirkevich.cupertino.CupertinoText
import io.github.alexzhirkevich.cupertino.ExperimentalCupertinoApi
import io.github.alexzhirkevich.cupertino.default
import io.github.alexzhirkevich.cupertino.icons.CupertinoIcons
import io.github.alexzhirkevich.cupertino.icons.outlined.TextMagnifyingglass
import io.github.alexzhirkevich.cupertino.section.CupertinoSectionDefaults
import io.github.alexzhirkevich.cupertino.section.link
import io.github.alexzhirkevich.cupertino.section.section
import io.github.alexzhirkevich.cupertino.section.sectionTitle
import io.github.alexzhirkevich.cupertino.theme.CupertinoTheme
import net.lds.online.network.nos.NosMapRepository
import net.lds.online.network.nos.resolvedIconUrl
import net.lds.online.ui.base.BaseScreenLayout
import net.lds.online.ui.base.UiState
import online.lds.nos.ui.CupertinoEmptyListStub
import online.lds.nos.ui.ScreenList
import online.lds.nos.ui.TitleWithSubtitle
import online.lds.nos.ui.map.MapMaintenanceCommentDialog
import online.lds.nos.ui.map.MapMarkerPopup

@Composable
fun DeviceSearchRoute(
    mapRepository: NosMapRepository,
    padding: PaddingValues,
    onOpenPic: (ip: String, titleHint: String) -> Unit = { _, _ -> },
    onOpenSite: (siteId: Int, siteName: String) -> Unit = { _, _ -> },
    onOpenSnmp: (ip: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DeviceSearchViewModel = remember(mapRepository) {
        DeviceSearchViewModel(mapRepository)
    },
) {
    DeviceSearchScreen(
        viewModel = viewModel,
        padding = padding,
        onOpenPic = onOpenPic,
        onOpenSite = onOpenSite,
        onOpenSnmp = onOpenSnmp,
        modifier = modifier,
    )
}

@Composable
fun DeviceSearchScreen(
    viewModel: DeviceSearchViewModel,
    padding: PaddingValues,
    onOpenPic: (ip: String, titleHint: String) -> Unit,
    onOpenSite: (siteId: Int, siteName: String) -> Unit,
    onOpenSnmp: (ip: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    Box(modifier = modifier.fillMaxSize()) {
        BaseScreenLayout(
            state = state,
            onRefresh = { viewModel.onEvent(DeviceSearchEvent.Refresh) },
            onRetry = { viewModel.loadData() },
            modifier = Modifier.fillMaxSize(),
        ) { data ->
            val visible = data.visible
            val refreshing = (state.contentState as? UiState.Success)?.isRefreshing == true
            val awaitingQuery =
                data.query.isBlank() && data.filter == DeviceSearchTypeFilter.All
            ScreenList(padding) {
                item {
                    CupertinoSegmentedControl(
                        selectedTabIndex = data.filter.ordinal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CupertinoSectionDefaults.PaddingValues),
                    ) {
                        DeviceSearchTypeFilter.entries.forEach { filter ->
                            CupertinoSegmentedControlTab(
                                onClick = {
                                    viewModel.onEvent(DeviceSearchEvent.FilterChanged(filter))
                                },
                                isSelected = data.filter == filter,
                            ) { CupertinoText(filter.title) }
                        }
                    }
                }

                item {
                    CupertinoSearchTextField(
                        value = data.query,
                        onValueChange = {
                            viewModel.onEvent(DeviceSearchEvent.QueryChanged(it))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        placeholder = {
                            CupertinoText("Имя, IP, место, модель")
                        },
                    )
                }

                if (refreshing) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(CupertinoSectionDefaults.PaddingValues),
                            contentAlignment = Alignment.Center,
                        ) { CupertinoActivityIndicator() }
                    }
                }

                if (visible.isEmpty()) {
                    item {
                        CupertinoEmptyListStub(
                            text = when {
                                awaitingQuery -> "Введите имя, IP, место или модель"
                                data.query.isBlank() -> "Нет устройств"
                                else -> "Ничего не найдено"
                            },
                            icon = CupertinoIcons.Default.TextMagnifyingglass,
                        )
                    }
                } else {
                    section(
                        title = {
                            CupertinoText(
                                "Найдено · ${visible.size}".sectionTitle(),
                            )
                        },
                    ) {
                        visible.forEach { item ->
                            link(
                                key = "${item.type}|${item.name}|${item.lat}|${item.lng}|${item.layer}",
                                onClick = {
                                    viewModel.onEvent(DeviceSearchEvent.SelectMarker(item))
                                },
                                icon = {
                                    val url = item.resolvedIconUrl()
                                    if (url != null) {
                                        AsyncImage(
                                            model = url,
                                            contentDescription = markgenTypeTitle(item.type),
                                            modifier = Modifier.size(28.dp),
                                            contentScale = ContentScale.Fit,
                                        )
                                    } else {
                                        CupertinoIcon(
                                            imageVector = CupertinoIcons.Default.TextMagnifyingglass,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = CupertinoTheme.colorScheme.secondaryLabel,
                                        )
                                    }
                                },
                            ) {
                                TitleWithSubtitle(
                                    title = item.name.ifBlank { "—" },
                                    subtitle = deviceSearchSubtitle(item),
                                )
                            }
                        }
                    }
                }
            }
        }

        val success = state.contentState
        if (success is UiState.Success) {
            val data = success.data
            data.selectedMarker?.let { marker ->
                MapMarkerPopup(
                    marker = marker,
                    pingLoading = data.pingLoading,
                    onDismiss = { viewModel.onEvent(DeviceSearchEvent.DismissPopup) },
                    onPing = { viewModel.onEvent(DeviceSearchEvent.PingSelected) },
                    onOpenPic = {
                        val ip = marker.ip ?: return@MapMarkerPopup
                        viewModel.onEvent(DeviceSearchEvent.DismissPopup)
                        onOpenPic(ip, marker.name.ifBlank { ip })
                    },
                    onOpenSite = {
                        val id = marker.siteId ?: return@MapMarkerPopup
                        viewModel.onEvent(DeviceSearchEvent.DismissPopup)
                        onOpenSite(id, marker.siteLabel ?: "Узел $id")
                    },
                    onOpenSnmp = {
                        val ip = marker.ip ?: return@MapMarkerPopup
                        viewModel.onEvent(DeviceSearchEvent.DismissPopup)
                        onOpenSnmp(ip)
                    },
                    onRequestEnableMaintenance = {
                        viewModel.onEvent(DeviceSearchEvent.RequestEnableMaintenance)
                    },
                    onDisableMaintenance = {
                        viewModel.onEvent(DeviceSearchEvent.DisableMaintenance)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(padding)
                        .padding(12.dp),
                )
            }
            data.pingResult?.let { result ->
                CupertinoAlertDialog(
                    onDismissRequest = { viewModel.onEvent(DeviceSearchEvent.DismissPingResult) },
                    title = { CupertinoText("Ping") },
                    message = { CupertinoText(result) },
                ) {
                    default(onClick = { viewModel.onEvent(DeviceSearchEvent.DismissPingResult) }) {
                        CupertinoText("Ok")
                    }
                }
            }
            data.actionError?.let { message ->
                CupertinoAlertDialog(
                    onDismissRequest = { viewModel.onEvent(DeviceSearchEvent.DismissActionError) },
                    title = { CupertinoText("Ошибка") },
                    message = { CupertinoText(message) },
                ) {
                    default(onClick = { viewModel.onEvent(DeviceSearchEvent.DismissActionError) }) {
                        CupertinoText("Понятно")
                    }
                }
            }
            if (data.maintenancePromptVisible) {
                MapMaintenanceCommentDialog(
                    onDismiss = { viewModel.onEvent(DeviceSearchEvent.DismissMaintenancePrompt) },
                    onConfirm = { comment ->
                        viewModel.onEvent(DeviceSearchEvent.ConfirmEnableMaintenance(comment))
                    },
                )
            }
        }
    }
}
