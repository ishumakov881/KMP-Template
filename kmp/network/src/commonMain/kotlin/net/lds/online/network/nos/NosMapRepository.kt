package net.lds.online.network.nos

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import net.lds.online.network.ApiException

/**
 * NOS map data over the same CookieJar as [NosAuthRepository].
 * Loads markgen **per type** (enabled set only — never silent full dump of all web types/MFT).
 */
class NosMapRepository(
    private val client: HttpClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun markgen(type: String): List<LeanMapMarker> {
        val response = client.submitForm(
            url = NosEndpoints.AJAX_MAP,
            formParameters = Parameters.build {
                append("mode", "markgen")
                append("type", type)
            },
        )
        val body = response.bodyAsText()
        if (isLoginHtml(body)) {
            throw ApiException.clientError(401, "Сессия истекла")
        }
        return parseLeanMarkers(body, type)
    }

    /** Web markgen `type=line` / `mft_line` — flat `lat1,lng1,lat2,lng2` segments (not points). */
    suspend fun markgenLines(type: String): List<LeanMapLine> {
        val response = client.submitForm(
            url = NosEndpoints.AJAX_MAP,
            formParameters = Parameters.build {
                append("mode", "markgen")
                append("type", type)
            },
        )
        val body = response.bodyAsText()
        if (isLoginHtml(body)) {
            throw ApiException.clientError(401, "Сессия истекла")
        }
        return parseLeanLines(body, type)
    }

    /** Parallel markgen for an explicit enabled set of types. */
    suspend fun markgenMany(types: Collection<String>): List<LeanMapMarker> {
        if (types.isEmpty()) return emptyList()
        return coroutineScope {
            types.distinct().map { type ->
                async { markgen(type) }
            }.awaitAll().flatten()
        }
    }

    /** Web `.ajax_ping` → `mode=ajaxping`. */
    suspend fun ajaxPing(ip: String, pingType: String): String {
        val response = client.submitForm(
            url = NosEndpoints.AJAX_MAP,
            formParameters = Parameters.build {
                append("mode", "ajaxping")
                append("ip", ip)
                append("t", pingType)
            },
        )
        val body = response.bodyAsText()
        if (isLoginHtml(body)) {
            throw ApiException.clientError(401, "Сессия истекла")
        }
        return formatAjaxPingResult(body)
    }

    /** Web `.maintenance_button` → `mode=maintenance`. */
    suspend fun setMaintenance(id: String, enabled: Boolean, message: String = "") {
        val response = client.submitForm(
            url = NosEndpoints.AJAX_MAP,
            formParameters = Parameters.build {
                append("mode", "maintenance")
                append("id", id)
                append("state", if (enabled) "1" else "0")
                append("message", message)
            },
        )
        val body = response.bodyAsText()
        if (isLoginHtml(body)) {
            throw ApiException.clientError(401, "Сессия истекла")
        }
    }

    private fun parseLeanMarkers(body: String, type: String): List<LeanMapMarker> {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()
        val element = try {
            json.parseToJsonElement(trimmed)
        } catch (e: Exception) {
            throw ApiException.parsingError(e)
        }
        val array = element as? JsonArray
            ?: throw ApiException.parsingError(
                IllegalStateException("markgen expected JSON array, got ${element::class.simpleName}"),
            )
        return array.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            // Blank/null → 0,0 like Leaflet (Null Island). Old: skip marker without coords.
            // val lat = obj.coordOrNull("lat") ?: return@mapNotNull null
            // val lng = obj.coordOrNull("lng") ?: return@mapNotNull null
            val lat = obj.coord("lat")
            val lng = obj.coord("lng")
            val popup = parsePopupFields(obj.string("popupContent"))
            val jsonIp = obj.string("ip")
            LeanMapMarker(
                name = obj.string("name").orEmpty(),
                lat = lat,
                lng = lng,
                state = obj.int("state") ?: 0,
                layer = obj.string("layer").orEmpty(),
                icon = obj.string("icon"),
                type = type,
                ip = popup.ip ?: jsonIp,
                pingType = popup.pingType,
                siteId = popup.siteId,
                siteLabel = popup.siteLabel,
                place = popup.place ?: obj.string("plc"),
                deviceModel = popup.deviceModel,
                serial = popup.serial,
                mac = popup.mac,
                linkDownPorts = popup.linkDownPorts,
                zabbixUrl = popup.zabbixUrl,
                maintenanceId = popup.maintenanceId,
                maintenanceActive = popup.maintenanceActive,
                maintenanceText = popup.maintenanceText,
                entityId = obj.string("id") ?: obj.int("id")?.toString(),
            )
        }
    }

    private fun parseLeanLines(body: String, type: String): List<LeanMapLine> {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()
        val element = try {
            json.parseToJsonElement(trimmed)
        } catch (e: Exception) {
            throw ApiException.parsingError(e)
        }
        val array = element as? JsonArray
            ?: throw ApiException.parsingError(
                IllegalStateException("markgen expected JSON array, got ${element::class.simpleName}"),
            )
        val layer = lineLayerForType(type)
        return array.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            // Old: drop segment if any endpoint missing.
            // val lat1 = obj.coordOrNull("lat1") ?: return@mapNotNull null
            // val lng1 = obj.coordOrNull("lng1") ?: return@mapNotNull null
            // val lat2 = obj.coordOrNull("lat2") ?: return@mapNotNull null
            // val lng2 = obj.coordOrNull("lng2") ?: return@mapNotNull null
            val lat1 = obj.coord("lat1")
            val lng1 = obj.coord("lng1")
            val lat2 = obj.coord("lat2")
            val lng2 = obj.coord("lng2")
            // Web sends a few zero-length segments (p1 == p2) — nothing to draw.
            if (lat1 == lat2 && lng1 == lng2) return@mapNotNull null
            LeanMapLine(
                lat1 = lat1,
                lng1 = lng1,
                lat2 = lat2,
                lng2 = lng2,
                layer = layer,
                type = type,
            )
        }
    }

    private fun formatAjaxPingResult(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return "Пустой ответ"
        return try {
            when (val el = json.parseToJsonElement(trimmed)) {
                is JsonPrimitive -> el.contentOrNull ?: trimmed
                is JsonObject -> el["message"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                    ?: el.toString()
                is JsonArray -> el.joinToString("\n") { item ->
                    (item as? JsonPrimitive)?.contentOrNull ?: item.toString()
                }
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? {
        val p = this[key] as? JsonPrimitive ?: return null
        return p.intOrNull ?: p.contentOrNull?.toIntOrNull()
    }

    // Old: missing/blank/null → skip (caller used `?: return@mapNotNull null`).
    // private fun JsonObject.coordOrNull(key: String): Double? {
    //     val p = this[key] as? JsonPrimitive ?: return null
    //     return p.doubleOrNull ?: p.contentOrNull?.toDoubleOrNull()
    // }

    /**
     * Leaflet parity: missing / JSON null / blank string → **0.0** (Null Island).
     * Explicit `0` stays `0`. Non-numeric junk → `0.0` (same as JS `+` coercion for "").
     */
    private fun JsonObject.coord(key: String): Double {
        val el = this[key] ?: return 0.0
        if (el is JsonNull) return 0.0
        val p = el as? JsonPrimitive ?: return 0.0
        val raw = p.contentOrNull
        if (raw.isNullOrBlank()) return 0.0
        return p.doubleOrNull ?: raw.toDoubleOrNull() ?: 0.0
    }

    private fun isLoginHtml(body: String): Boolean =
        body.contains("Форма авторизации") ||
            body.contains("id=\"signin\"") ||
            body.contains("id='signin'")

    companion object {
        /** markgen `type` values from web `map_osm.js` (returnSw/Uzel/Pon/Mft/Wifi/Usil + line/mft_line). */
        const val TYPE_SW = "sw"
        const val TYPE_UZEL = "uzel"
        const val TYPE_PON = "pon_new"
        const val TYPE_MFT = "mft"
        const val TYPE_WIFI = "wifi"
        const val TYPE_USIL = "usil"
        const val TYPE_KTV_AMP = "ktv_amp"
        const val TYPE_LINE = "line"
        const val TYPE_MFT_LINE = "mft_line"

        /** markgen types that return polyline segments (not point markers). */
        val LINE_TYPES: Set<String> = setOf(TYPE_LINE, TYPE_MFT_LINE)

        fun isLineType(type: String): Boolean = type in LINE_TYPES

        /** Leaflet layer for a line markgen type (server sends no `layer` on segments). */
        fun lineLayerForType(type: String): String = when (type) {
            TYPE_LINE -> "layer_line"
            TYPE_MFT_LINE -> "layer_mft_line"
            else -> type
        }

        /**
         * Full web markgen set — keep in sync with `/js/map_osm.js` loaders, not a hand-picked subset.
         */
        val DEFAULT_MAP_TYPES: List<String> = listOf(
            TYPE_SW,
            TYPE_UZEL,
            TYPE_PON,
            TYPE_MFT,
            TYPE_WIFI,
            TYPE_USIL,
            TYPE_KTV_AMP,
            TYPE_LINE,
            TYPE_MFT_LINE,
        )

        /**
         * Point devices for catalog search (U35): no `mft` (~14k) and no line types.
         * Tab «Узлы» (`/sw`) is a different world — not markgen.
         */
        val SEARCHABLE_POINT_TYPES: List<String> = listOf(
            TYPE_SW,
            TYPE_UZEL,
            TYPE_PON,
            TYPE_WIFI,
            TYPE_USIL,
            TYPE_KTV_AMP,
        )
    }
}
