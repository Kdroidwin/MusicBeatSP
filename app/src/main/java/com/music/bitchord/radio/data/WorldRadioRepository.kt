package com.music.bitchord.radio.data

import android.content.Context
import android.net.Uri
import com.music.bitchord.BuildConfig
import com.music.bitchord.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Geography and live stations for the Radio Browser internet-radio source. */
internal object WorldRadioRepository {
    private const val ASSET = "world_radio.json"
    private const val SERVER_DISCOVERY_API = "https://all.api.radio-browser.info"
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024L
    private const val SERVER_CACHE_MS = 6 * 60 * 60 * 1_000L
    private val fallbackApiHosts = listOf("de1.api.radio-browser.info", "all.api.radio-browser.info")
    private val locationFields = listOf("state", "name", "tag")
    private val client by lazy {
        Http.lyricsClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    @Volatile private var cachedMap: WorldRadioMap? = null
    @Volatile private var cachedApiHosts: List<String> = emptyList()
    @Volatile private var cachedApiHostsAtMs = 0L

    suspend fun geography(context: Context): WorldRadioMap = withContext(Dispatchers.IO) {
        cachedMap?.let { return@withContext it }
        val loaded = context.assets.open(ASSET).bufferedReader().use { reader ->
            val root = JSONObject(reader.readText())
            val scale = root.optInt("scale", 100).takeIf { it > 0 } ?: 100
            val cities = root.optJSONArray("cities").toObjectSequence().mapNotNull { item ->
                val value = item as? JSONObject ?: return@mapNotNull null
                val name = value.optString("name").trim().take(120)
                val code = value.optString("country").trim().uppercase(Locale.ROOT)
                if (name.isBlank() || !code.matches(Regex("[A-Z]{2}"))) return@mapNotNull null
                WorldRadioCity(
                    id = value.optString("id").take(120).ifBlank { "$code-$name" },
                    name = name,
                    ascii = value.optString("ascii", name).trim().take(120),
                    countryCode = code,
                    latitude = value.optInt("lat"),
                    longitude = value.optInt("lon"),
                    stationCount = value.optInt("stations").coerceAtLeast(0),
                )
            }.toList()
            val coastline = root.optJSONArray("coastline").toObjectSequence().mapNotNull { item ->
                val line = item as? JSONArray ?: return@mapNotNull null
                buildList {
                    var index = 0
                    while (index + 1 < line.length()) {
                        val longitude = line.optInt(index).toFloat() / scale
                        val latitude = line.optInt(index + 1).toFloat() / scale
                        if (longitude.isFinite() && latitude.isFinite()) add(WorldRadioPoint(longitude, latitude))
                        index += 2
                    }
                }.takeIf { it.size >= 2 }
            }.toList()
            WorldRadioMap(scale = scale, coastline = coastline, cities = cities)
        }
        synchronized(this@WorldRadioRepository) {
            cachedMap ?: loaded.also { cachedMap = it }
        }
    }

    fun searchCities(map: WorldRadioMap, query: String, limit: Int = 8): List<WorldRadioCity> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.length < 2) return emptyList()
        return map.cities.asSequence()
            .mapNotNull { city ->
                val name = city.name.lowercase(Locale.ROOT)
                val ascii = city.ascii.lowercase(Locale.ROOT)
                val country = countryName(city.countryCode).lowercase(Locale.ROOT)
                val rank = when {
                    name.startsWith(needle) || ascii.startsWith(needle) || city.countryCode.lowercase(Locale.ROOT) == needle -> 0
                    name.contains(needle) || ascii.contains(needle) || country.contains(needle) -> 1
                    else -> return@mapNotNull null
                }
                city to rank
            }
            .sortedWith(compareBy({ it.second }, { -it.first.stationCount }))
            .take(limit)
            .map { it.first }
            .toList()
    }

    suspend fun stations(city: WorldRadioCity): List<WorldRadioStation>? = coroutineScope {
        if (city.name.isBlank()) return@coroutineScope emptyList()
        val queries = buildList {
            locationFields.forEach { field -> add(field to city.name) }
            if (city.ascii.isNotBlank() && !city.ascii.equals(city.name, ignoreCase = true)) {
                locationFields.forEach { field -> add(field to city.ascii) }
            }
        }
        val pages = queries.map { (field, name) ->
            async(Dispatchers.IO) { search(field, name, city.countryCode) }
        }.awaitAll()
        if (pages.all { it == null }) return@coroutineScope null
        val unique = LinkedHashMap<String, WorldRadioStation>()
        pages.filterNotNull().flatten().forEach { unique.putIfAbsent(it.uuid, it) }
        unique.values.sortedWith(compareByDescending<WorldRadioStation> { it.votes }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    suspend fun reportPlay(stationUuid: String) = withContext(Dispatchers.IO) {
        if (!stationUuid.matches(Regex("[A-Fa-f0-9-]{20,80}"))) return@withContext
        for (host in apiHosts()) {
            val url = apiUrl(host).appendPath("url").appendPath(stationUuid).build().toString()
            val delivered = runCatching {
                client.newCall(request(url).build()).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (delivered) return@withContext
        }
    }

    private fun search(field: String, city: String, countryCode: String): List<WorldRadioStation>? {
        for (host in apiHosts()) {
            val builder = apiUrl(host)
                .appendPath("stations").appendPath("search")
                .appendQueryParameter(field, city)
                .appendQueryParameter("countrycode", countryCode)
                .appendQueryParameter("hidebroken", "true")
                // Ask for a wider page before filtering to HTTPS-only streams;
                // popular city results are often predominantly HTTP stations.
                .appendQueryParameter("limit", "200")
                .appendQueryParameter("order", "votes")
                .appendQueryParameter("reverse", "true")
            val page = runCatching {
                client.newCall(request(builder.build().toString()).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body ?: return@use null
                    if (body.contentLength() > MAX_RESPONSE_BYTES) return@use null
                    val source = body.source()
                    if (source.request(MAX_RESPONSE_BYTES + 1L)) return@use null
                    val bytes = source.readByteArray()
                    val payload = String(bytes, Charsets.UTF_8)
                    val array = JSONArray(payload)
                    buildList<WorldRadioStation> {
                        for (index in 0 until array.length()) {
                            array.optJSONObject(index)?.toStation()?.let(::add)
                        }
                    }
                }
            }.getOrNull()
            if (page != null) return page
        }
        return null
    }

    /**
     * Radio Browser asks clients to use a discovered mirror and retry another
     * mirror when one is down. The `all` DNS name can be unreliable with TLS
     * and SNI on Android, so discover HTTPS host names once and keep a direct
     * stable mirror as a fallback. Only API-owned host names are accepted.
     */
    @Synchronized
    private fun apiHosts(): List<String> {
        val now = System.currentTimeMillis()
        if (cachedApiHosts.isNotEmpty() && now - cachedApiHostsAtMs < SERVER_CACHE_MS) {
            return cachedApiHosts
        }
        val discovered = runCatching {
            val url = Uri.parse(SERVER_DISCOVERY_API).buildUpon()
                .appendPath("json").appendPath("servers").build().toString()
            client.newCall(request(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body ?: return@use emptyList()
                if (body.contentLength() > 256 * 1024) return@use emptyList()
                val source = body.source()
                if (source.request(256 * 1024 + 1L)) return@use emptyList()
                val bytes = source.readByteArray()
                val servers = JSONArray(String(bytes, Charsets.UTF_8))
                buildList {
                    for (index in 0 until servers.length()) {
                        val host = servers.optJSONObject(index)?.optString("name")
                            ?.trim()?.lowercase(Locale.ROOT).orEmpty()
                        if (isRadioBrowserHost(host)) add(host)
                    }
                }
            }
        }.getOrDefault(emptyList())
        cachedApiHosts = (discovered + fallbackApiHosts).distinct().shuffled()
        cachedApiHostsAtMs = now
        return cachedApiHosts
    }

    private fun isRadioBrowserHost(host: String): Boolean =
        host.length <= 253 && host.matches(Regex("[a-z0-9-]+\\.api\\.radio-browser\\.info"))

    private fun apiUrl(host: String) = Uri.parse("https://$host")
        .buildUpon()
        .appendPath("json")

    private fun JSONObject.toStation(): WorldRadioStation? {
        val uuid = optString("stationuuid").trim()
        val name = optString("name").trim().take(180)
        if (optInt("lastcheckok") != 1 ||
            !uuid.matches(Regex("[A-Fa-f0-9-]{20,80}")) || name.isBlank()
        ) return null

        val stream = optString("url_resolved").ifBlank { optString("url") }.trim().take(4_096)
        val uri = runCatching { Uri.parse(stream) }.getOrNull() ?: return null
        // App network policy deliberately denies cleartext. Keep station
        // playback inside that TLS-only boundary instead of allowing arbitrary
        // station hosts returned by a public directory.
        if (uri.scheme?.lowercase(Locale.ROOT) != "https" ||
            uri.host.isNullOrBlank() || uri.userInfo != null
        ) return null
        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        if (path.endsWith(".pls") || path.endsWith(".m3u")) return null
        val codec = optString("codec").trim().take(32)
        val hls = optInt("hls") == 1 || path.endsWith(".m3u8")
        val mimeType = if (hls) null else when {
            codec.contains("mp3", ignoreCase = true) || path.endsWith(".mp3") -> "audio/mpeg"
            codec.contains("aac", ignoreCase = true) || path.endsWith(".aac") || path.endsWith(".m4a") -> "audio/aac"
            codec.contains("flac", ignoreCase = true) || path.endsWith(".flac") -> "audio/flac"
            codec.contains("opus", ignoreCase = true) || path.endsWith(".opus") -> "audio/ogg"
            codec.contains("ogg", ignoreCase = true) || path.endsWith(".ogg") -> "audio/ogg"
            codec.contains("vorbis", ignoreCase = true) -> "audio/vorbis"
            codec.contains("wma", ignoreCase = true) || path.endsWith(".wma") -> "audio/x-ms-wma"
            else -> null
        }

        return WorldRadioStation(
            uuid = uuid,
            name = name,
            streamUrl = stream,
            faviconUrl = optString("favicon").takeIf { it.startsWith("https://", true) && !it.endsWith(".ico", true) },
            tags = optString("tags").take(500),
            codec = codec,
            bitrate = optInt("bitrate").coerceIn(0, 2_000),
            votes = optInt("votes").coerceAtLeast(0),
            hls = hls,
            mimeType = mimeType,
        )
    }

    private fun request(url: String) = okhttp3.Request.Builder()
        .url(url)
        .header("User-Agent", "MusicBeatSP/${BuildConfig.VERSION_NAME} (https://github.com/Kdroidwin/MusicBeatSP)")
        .header("Accept", "application/json")

    fun countryName(code: String): String = runCatching {
        Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.getDefault())
    }.getOrNull()?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) } ?: code

    private fun JSONArray?.toObjectSequence(): Sequence<Any?> = sequence {
        val array = this@toObjectSequence ?: return@sequence
        for (index in 0 until array.length()) yield(array.opt(index))
    }
}

internal data class WorldRadioPoint(val longitude: Float, val latitude: Float)

internal data class WorldRadioCity(
    val id: String,
    val name: String,
    val ascii: String,
    val countryCode: String,
    val latitude: Int,
    val longitude: Int,
    val stationCount: Int,
)

internal data class WorldRadioMap(
    val scale: Int,
    val coastline: List<List<WorldRadioPoint>>,
    val cities: List<WorldRadioCity>,
)

internal data class WorldRadioStation(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String?,
    val tags: String,
    val codec: String,
    val bitrate: Int,
    val votes: Int,
    val hls: Boolean,
    val mimeType: String?,
)
