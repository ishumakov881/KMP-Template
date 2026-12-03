package online.lds.nos.ui.search

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import net.lds.online.network.ApiException
import net.lds.online.network.nos.LeanMapMarker
import net.lds.online.network.nos.NosMapRepository
import net.lds.online.network.nos.legend.NosMapLegendCatalog
import net.lds.online.ui.base.BaseEvent
import net.lds.online.ui.base.BaseViewModel
import net.lds.online.ui.base.UiState
import online.lds.nos.ui.switches.statusTitle

/**
 * Catalog search across markgen point types (not `/sw` sites, not mft/lines).
 * Tab «Свичи» stays separate (U9).
 */
enum class DeviceSearchTypeFilter(
    val title: String,
    val markgenTypes: Set<String>?,
) {
    All("Все", null),
    Switches("Свичи", setOf(NosMapRepository.TYPE_SW)),
    Pon("PON", setOf(NosMapRepository.TYPE_PON)),
    Uzel("Узлы", setOf(NosMapRepository.TYPE_UZEL)),
    Wifi("Wi‑Fi", setOf(NosMapRepository.TYPE_WIFI)),
    Ktv("КТВ", setOf(NosMapRepository.TYPE_USIL, NosMapRepository.TYPE_KTV_AMP)),
}

data class DeviceSearchUiData(
    val items: List<LeanMapMarker> = emptyList(),
    val query: String = "",
    val filter: DeviceSearchTypeFilter = DeviceSearchTypeFilter.All,
    val selectedMarker: LeanMapMarker? = null,
    val pingLoading: Boolean = false,
    val pingResult: String? = null,
    val actionError: String? = null,
    val maintenancePromptVisible: Boolean = false,
) {
    val visible: List<LeanMapMarker>
        get() {
            val q = query.trim()
            // Avoid dumping ~5k rows: require a query when filter is All.
            if (q.isEmpty() && filter == DeviceSearchTypeFilter.All) return emptyList()
            return items.asSequence()
                .filter { item ->
                    val byType = filter.markgenTypes == null || item.type in filter.markgenTypes
                    if (!byType) return@filter false
                    if (q.isEmpty()) return@filter true
                    item.name.contains(q, ignoreCase = true) ||
                        item.ip?.contains(q, ignoreCase = true) == true ||
                        item.place?.contains(q, ignoreCase = true) == true ||
                        item.deviceModel?.contains(q, ignoreCase = true) == true ||
                        item.siteLabel?.contains(q, ignoreCase = true) == true ||
                        item.type.contains(q, ignoreCase = true) ||
                        statusTitle(item.layer).contains(q, ignoreCase = true) ||
                        markgenTypeTitle(item.type).contains(q, ignoreCase = true)
                }
                .sortedBy { it.name.lowercase() }
                .toList()
        }
}

sealed interface DeviceSearchEvent : BaseEvent {
    data object Refresh : DeviceSearchEvent
    data class QueryChanged(val value: String) : DeviceSearchEvent
    data class FilterChanged(val filter: DeviceSearchTypeFilter) : DeviceSearchEvent
    data class SelectMarker(val marker: LeanMapMarker) : DeviceSearchEvent
    data object DismissPopup : DeviceSearchEvent
    data object PingSelected : DeviceSearchEvent
    data object DismissPingResult : DeviceSearchEvent
    data object DismissActionError : DeviceSearchEvent
    data object RequestEnableMaintenance : DeviceSearchEvent
    data object DismissMaintenancePrompt : DeviceSearchEvent
    data class ConfirmEnableMaintenance(val message: String) : DeviceSearchEvent
    data object DisableMaintenance : DeviceSearchEvent
}

class DeviceSearchViewModel(
    private val mapRepository: NosMapRepository,
) : BaseViewModel<DeviceSearchUiData, DeviceSearchEvent>() {

    init {
        loadData()
    }

    override suspend fun onFetchData(): DeviceSearchUiData {
        val previous = (_state.value.contentState as? UiState.Success)?.data
        val items = mapRepository.markgenMany(NosMapRepository.SEARCHABLE_POINT_TYPES)
        val selected = previous?.selectedMarker?.let { prev ->
            items.firstOrNull { it.samePointAs(prev) }
        }
        return DeviceSearchUiData(
            items = items,
            query = previous?.query.orEmpty(),
            filter = previous?.filter ?: DeviceSearchTypeFilter.All,
            selectedMarker = selected,
        )
    }

    override fun onBusinessEvent(event: DeviceSearchEvent) {
        when (event) {
            DeviceSearchEvent.Refresh -> loadData(isRefreshing = true)
            is DeviceSearchEvent.QueryChanged -> updateData { it.copy(query = event.value) }
            is DeviceSearchEvent.FilterChanged -> updateData { it.copy(filter = event.filter) }
            is DeviceSearchEvent.SelectMarker -> updateData {
                it.copy(
                    selectedMarker = event.marker,
                    pingResult = null,
                    actionError = null,
                    maintenancePromptVisible = false,
                )
            }
            DeviceSearchEvent.DismissPopup -> updateData {
                it.copy(
                    selectedMarker = null,
                    pingResult = null,
                    actionError = null,
                    maintenancePromptVisible = false,
                    pingLoading = false,
                )
            }
            DeviceSearchEvent.PingSelected -> pingSelected()
            DeviceSearchEvent.DismissPingResult -> updateData { it.copy(pingResult = null) }
            DeviceSearchEvent.DismissActionError -> updateData { it.copy(actionError = null) }
            DeviceSearchEvent.RequestEnableMaintenance -> updateData {
                it.copy(maintenancePromptVisible = true)
            }
            DeviceSearchEvent.DismissMaintenancePrompt -> updateData {
                it.copy(maintenancePromptVisible = false)
            }
            is DeviceSearchEvent.ConfirmEnableMaintenance ->
                setMaintenance(enabled = true, message = event.message)
            DeviceSearchEvent.DisableMaintenance -> setMaintenance(enabled = false, message = "")
        }
    }

    override fun onConfirmActionWithPassword(pendingEvent: BaseEvent?) = Unit

    private fun pingSelected() {
        val marker = currentDataOrNull()?.selectedMarker ?: return
        val ip = marker.ip ?: return
        val t = marker.pingType ?: "s"
        updateData { it.copy(pingLoading = true, actionError = null, pingResult = null) }
        viewModelScope.launch {
            runCatching { mapRepository.ajaxPing(ip, t) }
                .onSuccess { result ->
                    updateData { it.copy(pingLoading = false, pingResult = result) }
                }
                .onFailure { e ->
                    updateData {
                        it.copy(
                            pingLoading = false,
                            actionError = (e as? ApiException)?.getUserMessage()
                                ?: e.message
                                ?: "Ошибка ping",
                        )
                    }
                }
        }
    }

    private fun setMaintenance(enabled: Boolean, message: String) {
        val marker = currentDataOrNull()?.selectedMarker ?: return
        val id = marker.maintenanceId ?: return
        updateData { it.copy(maintenancePromptVisible = false, actionError = null) }
        viewModelScope.launch {
            runCatching { mapRepository.setMaintenance(id, enabled, message) }
                .onSuccess {
                    updateData { data ->
                        val updated = marker.copy(
                            maintenanceActive = enabled,
                            maintenanceText = message.takeIf { enabled && it.isNotBlank() },
                        )
                        data.copy(
                            items = data.items.map { if (it.samePointAs(marker)) updated else it },
                            selectedMarker = updated,
                        )
                    }
                }
                .onFailure { e ->
                    updateData {
                        it.copy(
                            actionError = (e as? ApiException)?.getUserMessage()
                                ?: e.message
                                ?: "Ошибка техработ",
                        )
                    }
                }
        }
    }

    private fun currentDataOrNull(): DeviceSearchUiData? =
        (_state.value.contentState as? UiState.Success)?.data

    private fun updateData(transform: (DeviceSearchUiData) -> DeviceSearchUiData) {
        val content = _state.value.contentState
        if (content is UiState.Success) {
            _state.value = _state.value.copy(contentState = content.copy(data = transform(content.data)))
        }
    }
}

fun markgenTypeTitle(type: String): String = when (type) {
    NosMapRepository.TYPE_SW -> "Свич"
    NosMapRepository.TYPE_UZEL -> "Узел"
    NosMapRepository.TYPE_PON -> "PON"
    NosMapRepository.TYPE_WIFI -> "Wi‑Fi"
    NosMapRepository.TYPE_USIL -> "Усилитель"
    NosMapRepository.TYPE_KTV_AMP -> "Amp"
    NosMapRepository.TYPE_MFT -> "Муфта"
    else -> type
}

fun deviceSearchSubtitle(marker: LeanMapMarker): String = buildString {
    append(markgenTypeTitle(marker.type))
    val status = NosMapLegendCatalog.findItem(marker.layer)?.title
        ?: marker.layer.removePrefix("layer_").replace('_', ' ')
    if (status.isNotBlank()) append(" · ").append(status)
    marker.ip?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
}
