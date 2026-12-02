package com.music.bitchord.data.canvas

import com.music.bitchord.data.AppleCatalogue
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.lyrics.PaxSenix
import com.music.bitchord.data.lyrics.appleCatalogGet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Apple Music's editorial name logo and its catalog-provided background colour. */
data class AppleArtistLogo(
    val imageUrl: String,
    val aspect: Float,
    val backgroundArgb: Int?,
)

/**
 * Reads artist logos from Apple's public catalog API, the same endpoint and
 * `editorialArtwork.musicContentColorLogoTrimmed` field used by SimpMusic.
 * Exact artist-name matches can be used directly when Apple returns only one
 * candidate. Localized/transliterated names and ambiguous candidates need a
 * shared catalogue title before an image is shown.
 */
object AppleArtistLogoRepository {

    private const val TAG = "AppleArtistLogo"
    private const val CACHE_SIZE = 64
    private const val TARGET_WIDTH = 1000
    private const val SEARCH_LIMIT = 25
    private val storefronts: List<String>
        get() = listOf(
            Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.matches(Regex("[a-z]{2}")) } ?: "us",
            "us",
        ).distinct()

    private data class Entry(val logo: AppleArtistLogo?)

    private val cache = object : LinkedHashMap<String, Entry>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) = size > CACHE_SIZE
    }
    private val _updates = MutableStateFlow(0)
    val updates: StateFlow<Int> = _updates

    fun cached(artistName: String): AppleArtistLogo? {
        val key = cacheKey(artistName) ?: return null
        return synchronized(cache) { cache[key] }?.logo
    }

    /** Returns null for no logo or an unavailable service; network failures are not cached. */
    suspend fun logoFor(artistName: String, titles: Collection<String>): AppleArtistLogo? {
        val key = cacheKey(artistName) ?: return null
        synchronized(cache) { cache[key] }?.let { return it.logo }
        val titleKeys = AppleCatalogue.keys(titles)

        val entry = withContext(Dispatchers.IO) {
            runCatching { lookup(artistName, AppleCatalogue.matchKey(artistName), titleKeys) }
                .onFailure { Log.d(TAG, "catalog lookup failed for artist") }
                .getOrNull()
        } ?: return null
        synchronized(cache) { cache[key] = entry }
        _updates.value++
        return entry.logo
    }

    private suspend fun lookup(name: String, normalizedName: String, titleKeys: Set<String>): Entry? {
        var confirmedNoLogo = false
        for (storefront in storefronts) {
            val searchUrl = "https://amp-api-edge.music.apple.com/v1/catalog/$storefront/search".toHttpUrl()
                .newBuilder()
                .addQueryParameter("term", name)
                .addQueryParameter("types", "artists")
                .addQueryParameter("fields[artists]", "url,name,artwork")
                .addQueryParameter("art[url]", "f")
                .addQueryParameter("format[resources]", "map")
                .addQueryParameter("extend", "artistUrl")
                .addQueryParameter("l", storefrontLanguage(storefront))
                .addQueryParameter("limit", SEARCH_LIMIT.toString())
                .addQueryParameter("platform", "web")
                .build()
            // Storefronts can transiently reject or omit this endpoint. Keep
            // trying the next storefront instead of treating the first miss as
            // a global failure (the app locale is not always the artist's
            // catalogue storefront).
            val searchBody = catalogGet(searchUrl.toString()) ?: continue
            val root = runCatching { JSONObject(searchBody) }.getOrNull() ?: continue
            val candidates = artistCandidates(root).filter { (id, candidateName) ->
                id.toLongOrNull()?.let { it > 0 } == true && candidateName.isNotBlank()
            }
            val exactCandidates = candidates.filter { (_, candidateName) ->
                AppleCatalogue.matchKey(candidateName) == normalizedName
            }
            if (candidates.isEmpty()) continue

            // Requiring an iTunes title lookup for every artist blocked the
            // common case: a unique, exact Apple artist result was discarded
            // whenever this device's song tags used a different release title
            // (live/version suffixes, alternate editions, or incomplete tags).
            // Use title proof only where the name itself is ambiguous.
            val selected = if (
                exactCandidates.size == 1 &&
                identityNameKey(exactCandidates.single().second) == identityNameKey(name)
            ) {
                exactCandidates.single()
            } else {
                // Apple localizes some artist names by storefront. For example,
                // a Japanese YouTube page may say スキマスイッチ while the
                // en-US Apple catalog returns Sukimaswitch. Requiring the
                // localized names to be text-identical discarded that valid
                // result before the safer shared-title check could run.
                // Do not turn an early page load with no songs/releases into a
                // cached "no logo" answer. A localized name needs title proof;
                // if the page has not supplied titles yet, let the caller retry
                // when its shelves finish loading.
                if (titleKeys.isEmpty()) return null
                val titleCandidates = (exactCandidates.ifEmpty { candidates.take(5) })
                val titleProofs = titleCandidates.map { candidate ->
                    candidate to AppleCatalogue.sharesTitlesResult(candidate.first.toLong(), titleKeys)
                }
                // A failed catalogue lookup is inconclusive. In particular,
                // never cache it as a negative identity match.
                if (titleProofs.any { it.second == null }) return null
                val titleMatches = titleProofs.filter { it.second == true }.map { it.first }
                titleMatches.singleOrNull()
            }
            if (selected == null) {
                // Never guess when same-name artists cannot be verified, but
                // a different storefront can still provide title evidence.
                continue
            }

            val numericId = selected.first.toLong()
            val detailUrl = "https://amp-api.music.apple.com/v1/catalog/$storefront/artists/$numericId".toHttpUrl()
                .newBuilder()
                .addQueryParameter("art[url]", "c,f")
                .addQueryParameter("extend", "editorialArtwork,editorialVideo,hero,keyColor")
                .addQueryParameter("format[resources]", "map")
                .addQueryParameter("l", storefrontLanguage(storefront))
                .addQueryParameter("platform", "web")
                .build()
            val detailBody = catalogGet(detailUrl.toString()) ?: continue
            when (val result = parseLogo(detailBody, numericId.toString(), selected.second)) {
                LogoResult.NoLogo -> confirmedNoLogo = true
                LogoResult.Invalid -> continue
                is LogoResult.Available -> return Entry(result.logo)
            }
        }
        // Only cache a negative answer after Apple confirmed this artist and
        // returned a valid detail document that explicitly lacks a logo.
        return Entry(null).takeIf { confirmedNoLogo }
    }

    /** Keeps dollar-sign substitutions distinct so they still require title proof. */
    private fun identityNameKey(name: String): String =
        java.text.Normalizer.normalize(name.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .filter { it.isLetterOrDigit() || it == '$' }

    /** Shared SimpMusic response shape: ordered refs in results, attributes in resources. */
    private fun artistCandidates(root: JSONObject): List<Pair<String, String>> {
        val resources = root.optJSONObject("resources")?.optJSONObject("artists")
        val refs = root.optJSONObject("results")?.optJSONObject("artists")?.optJSONArray("data")
        val ordered = mutableListOf<Pair<String, String>>()
        if (refs != null) {
            for (index in 0 until refs.length()) {
                val ref = refs.optJSONObject(index) ?: continue
                val id = ref.optString("id").takeIf(String::isNotBlank) ?: continue
                val entity = resources?.optJSONObject(id) ?: ref
                val attributes = entity.optJSONObject("attributes") ?: entity
                ordered += id to attributes.optString("name")
            }
        }
        if (ordered.isEmpty() && resources != null) {
            val ids = resources.keys()
            while (ids.hasNext()) {
                val id = ids.next()
                val entity = resources.optJSONObject(id) ?: continue
                val attributes = entity.optJSONObject("attributes") ?: entity
                ordered += id to attributes.optString("name")
            }
        }
        return ordered
    }

    private sealed interface LogoResult {
        data object NoLogo : LogoResult
        data class Available(val logo: AppleArtistLogo) : LogoResult
        data object Invalid : LogoResult
    }

    private fun parseLogo(body: String, artistId: String, expectedName: String): LogoResult {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return LogoResult.Invalid
        val resource = root.optJSONObject("resources")?.optJSONObject("artists")?.optJSONObject(artistId)
            ?: root.optJSONArray("data")?.findArtist(artistId)
            ?: return LogoResult.Invalid
        val attributes = resource.optJSONObject("attributes") ?: return LogoResult.Invalid
        val returnedName = attributes.optString("name")
        if (returnedName.isNotBlank() && AppleCatalogue.matchKey(returnedName) != expectedName) return LogoResult.Invalid
        if (!attributes.has("editorialArtwork")) return LogoResult.Invalid
        val editorial = attributes.optJSONObject("editorialArtwork") ?: return LogoResult.NoLogo
        val artwork = editorial.optJSONObject("musicContentColorLogoTrimmed") ?: return LogoResult.NoLogo
        val originalWidth = artwork.optInt("width")
        val originalHeight = artwork.optInt("height")
        val template = artwork.optString("url")
        if (originalWidth <= 0 || originalHeight <= 0 || template.isBlank()) return LogoResult.Invalid
        val targetHeight = (originalHeight.toLong() * TARGET_WIDTH / originalWidth).toInt().coerceIn(1, 4096)
        val imageUrl = fillImageUrl(template, TARGET_WIDTH, targetHeight) ?: return LogoResult.Invalid
        val bgColor = artwork.optString("bgColor").toArgb()
        return LogoResult.Available(
            AppleArtistLogo(imageUrl, originalWidth.toFloat() / originalHeight, bgColor),
        )
    }

    private fun JSONArray.findArtist(id: String): JSONObject? {
        for (index in 0 until length()) {
            val entity = optJSONObject(index) ?: continue
            if (entity.optString("id") == id) return entity
        }
        return null
    }

    private suspend fun catalogGet(url: String): String? {
        val token = PaxSenix.appleMusicWebToken() ?: run {
            Log.d(TAG, "Apple Music web token unavailable")
            return null
        }
        val first = appleCatalogGet(url, token) ?: run {
            Log.d(TAG, "Apple catalog request transport failed")
            return null
        }
        if (first.statusCode == 401 || first.statusCode == 403) {
            val refreshed = PaxSenix.refreshAppleMusicWebToken(token) ?: run {
                Log.d(TAG, "Apple Music web token refresh unavailable")
                return null
            }
            val retry = appleCatalogGet(url, refreshed) ?: return null
            if (retry.statusCode !in 200..299) Log.d(TAG, "Apple catalog retry returned ${retry.statusCode}")
            return retry.body.takeIf { retry.statusCode in 200..299 }
        }
        if (first.statusCode !in 200..299) Log.d(TAG, "Apple catalog returned ${first.statusCode}")
        return first.body.takeIf { first.statusCode in 200..299 }
    }

    private fun storefrontLanguage(storefront: String): String = when (storefront) {
        "jp" -> "ja-JP"
        "us" -> "en-US"
        else -> Locale.getDefault().toLanguageTag().takeIf { it.isNotBlank() } ?: "en-US"
    }

    private fun fillImageUrl(template: String, width: Int, height: Int): String? {
        val filled = template
            .replace("{w}", width.toString())
            .replace("{h}", height.toString())
            // Keep Apple's logo crop transparent, as in SimpMusic's image URL builder.
            .replace("{c}", "")
            .replace("{f}", "png")
        val parsed = runCatching { filled.toHttpUrl() }.getOrNull() ?: return null
        if (!parsed.isHttps || !(parsed.host == "mzstatic.com" || parsed.host.endsWith(".mzstatic.com"))) return null
        return parsed.toString()
    }

    private fun String.toArgb(): Int? =
        removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.toInt()?.let { 0xFF000000.toInt() or it }

    private fun cacheKey(artistName: String): String? {
        val name = AppleCatalogue.matchKey(artistName)
        if (name.isBlank()) return null
        val storefront = storefronts.first()
        return "$storefront\n$name"
    }
}
