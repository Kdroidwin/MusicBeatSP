package com.music.bitchord.data.sources

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.music.bitchord.data.Http
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.sources.addon.AddonClient
import com.music.bitchord.data.sources.addon.AddonException
import com.music.bitchord.data.sources.addon.DetectedFormat
import com.music.bitchord.data.sources.addon.SourceFormats
import com.music.bitchord.data.sources.lossless.LosslessMusicSource
import com.music.bitchord.data.settings.AudioQuality
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import java.util.UUID
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * One configured source: which protocol, which index.
 *
 * Stored in encrypted prefs — [baseUrl] is a module index the user called
 * "for my private use", not something to leave sitting in plain-text
 * SharedPreferences on a device someone else might get into.
 */
@Serializable
data class SourceConfig(
    val id: String = UUID.randomUUID().toString(),
    val kind: SourceKind,
    /** What the user called it. Blank falls back to the server's host, or the kind's own label. */
    val label: String = "",
    val baseUrl: String = "",
    val enabled: Boolean = true,
) {
    /** What the sources screen and the player show. Never blank. */
    val displayName: String
        get() = label.ifBlank {
            baseUrl.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it).host }.getOrNull() }
                ?: kind.label
        }

    /** Whether this has enough filled in to be worth contacting at all. */
    val isComplete: Boolean
        get() = when {
            kind.isZarzProvider -> com.music.bitchord.data.sources.lossless.ZarzSession.sessionFor(kind)
                ?.verified?.value == true
            !kind.needsServer -> true
            baseUrl.isBlank() -> false
            kind.isRemoteMusicServer -> RemoteServerCredentialsStore.read(id, baseUrl)
                ?.let { it.username.isNotBlank() && it.password.isNotBlank() } == true
            else -> true
        }
}

/**
 * The user's sources, always tried in the fixed order [SourceKind] declares:
 * their own addons first, then JioSaavn, then YouTube Music.
 *
 * [SourceKind.YOUTUBE] is seeded on first run and cannot be deleted, only
 * disabled — it needs no configuration, so a "remove" would delete something
 * the user could not then re-create by typing anything in, it would just be a
 * switch that hides itself. Addons are entirely optional: with none
 * configured, YouTube and JioSaavn are all there is, and that is now the
 * default state of a fresh install rather than a build secret's absence.
 */
object SourceRegistry {

    private const val TAG = "BitChord"
    private const val KEY_MODULE_SCRIPT_PIN_PREFIX = "module_script_pin_"
    private const val KEY_MODULE_SIGNER_PIN_PREFIX = "module_signer_pin_"

    private var prefs: SharedPreferences? = null
    private val moduleScriptPinLock = Any()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Every configured source, enabled or not. */
    val configs = MutableStateFlow<List<SourceConfig>>(emptyList())

    /**
     * Built instances, keyed by config id, rebuilt whenever [configs] changes.
     *
     * Held rather than constructed per call so that a source with any warmed
     * state — a module whose index has already been fetched — keeps it across
     * tracks instead of re-probing on every resolve.
     */
    private var instances: Map<String, MusicSource> = emptyMap()
    private val temporaryRemoteServerOrigins = ConcurrentHashMap<String, AtomicInteger>()

    fun init(context: Context) {
        RemoteServerCredentialsStore.init(context.applicationContext)
        val securePrefs = runCatching {
            EncryptedSharedPreferences.create(
                context,
                "bitchord_sources",
                MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.onFailure {
            // Source URLs can carry bearer tokens in path segments, so never
            // move these preferences to unencrypted storage.
            TrackLog.w(TAG, "Encrypted source storage unavailable; custom sources are unavailable")
        }.getOrNull()
        prefs = securePrefs
        // Zarz sessions are loaded only after encrypted preferences are ready; lossless media
        // manifests are transient cache files and are deliberately discarded on process startup.
        com.music.bitchord.data.sources.lossless.LosslessProvider.reloadAll()
        com.music.bitchord.data.sources.lossless.LosslessMusicSource.init(context.applicationContext)
        if (securePrefs != null) {
            migrateLegacyPlainSources(context.applicationContext, securePrefs)
        } else {
            discardLegacyPlainSources(context.applicationContext)
        }

        val stored = securePrefs?.getString(KEY_SOURCES, null)?.let(::decodeStored) ?: emptyList()

        // Seeded rather than persisted-on-first-write, so that a build that
        // adds a new built-in kind picks it up for existing installs too.
        val seeded = stored + BUILT_IN_KINDS
            .filter { kind -> stored.none { it.kind == kind } }
            .map { SourceConfig(kind = it, enabled = it !in setOf(SourceKind.KHINSIDER, SourceKind.TIDAL, SourceKind.QOBUZ)) }

        // The built-in module index is gone. It was never the user's to
        // configure — it arrived from a build secret, was named on their behalf
        // and could not be edited — and the catalogue behind it is no longer
        // maintained, so what an install upgrading into this build holds is a
        // switch pointing at a server that will not answer. Dropped rather than
        // left switched off: leaving it would put a permanently unreachable row
        // at the top of the sources screen with nothing anyone could do about
        // it, and the sources a user adds themselves are now the whole story.
        //
        // Deliberately only [SourceKind.MODULE], which nothing but that seeding
        // ever created. A [SourceKind.CUSTOM_MODULE] index is one somebody typed
        // in and may still be working; it is no longer offered, but it is not
        // this code's to delete.
        val withModule = seeded.filterNot { it.kind == SourceKind.MODULE }

        // YouTube is not switchable — see [setEnabled] — so a config persisted
        // as disabled by an earlier build would strand the app with no source
        // it is allowed to turn back on.
        val after = withModule.map {
            if (it.kind == SourceKind.YOUTUBE && !it.enabled) it.copy(enabled = true) else it
        }

        publish(after, persist = after != stored)
    }

    /**
     * Decodes a stored source list one entry at a time rather than as a
     * single list, so one entry naming a kind this build no longer has —
     * left over from before a kind was retired — doesn't take every other
     * entry down with it. A strict `List<SourceConfig>` decode fails whole:
     * one bad enum value and the user's real, working module config is
     * silently gone along with it.
     */
    private fun decodeStored(raw: String): List<SourceConfig> {
        val elements = runCatching { json.parseToJsonElement(raw).jsonArray }
            .getOrElse { return emptyList() }
        return elements.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement(SourceConfig.serializer(), element) }
                // Source URLs may contain bearer tokens in their path. A
                // serialization exception can include the offending value,
                // so log only its type rather than its message.
                .onFailure { TrackLog.w(TAG, "dropping unreadable stored source (${it::class.simpleName})") }
                .getOrNull()
        }
    }

    /**
     * The enabled sources, module first and YouTube last, however they're stored.
     *
     * The user's standing choice and nothing else. A stream is budgeted on top
     * of this by [activeForPlayback]; a download is not budgeted here at all —
     * see [SourceResolver.forDownload].
     */
    fun active(): List<MusicSource> =
        configs.value
            .filter {
                it.enabled && it.isComplete &&
                    (!it.kind.isRemoteMusicServer || !AppSettings.offlineMode.value) &&
                    (it.kind != SourceKind.YOUTUBE || AppSettings.youtubeMusicNetworkAllowed)
            }
            .sortedBy { it.kind.rank }
            .mapNotNull { instances[it.id] }

    /**
     * [active], minus the sources the ceiling on the connection in hand does
     * not pay for — see [AudioQuality.permits].
     *
     * Every path that starts or plans a *stream* asks this rather than
     * [active], so the Wi-Fi and mobile-data rungs stay two independent
     * answers to "what does this minute cost" and switching networks switches
     * between them. Downloads deliberately keep asking [active]: what a saved
     * file is worth is [DownloadQuality][com.music.bitchord.data.settings.DownloadQuality]'s
     * question, and when it may be fetched is
     * [AppSettings.wifiOnlyDownloads][com.music.bitchord.data.settings.AppSettings.wifiOnlyDownloads]'s.
     */
    fun activeForPlayback(): List<MusicSource> {
        val ceiling = AppSettings.effectiveAudioQuality
        return active().filter { ceiling.permits(it.kind) }
    }

    /**
     * Lists tracks from configured server libraries for the optional unified
     * Songs / Albums / Artists views. Each server is isolated: an unreachable
     * server leaves the other libraries usable, and cancellation still stops
     * the whole refresh promptly.
     */
    suspend fun remoteLibraryTracks(): List<com.music.bitchord.data.model.Song> = buildList {
        active().filter { it.kind.isRemoteMusicServer }.forEach { source ->
            try {
                addAll(source.libraryTracks())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Server exceptions can contain the configured URL, including
                // secret query values. Keep diagnostics useful without logging
                // response text or endpoint details.
                TrackLog.w(TAG, "Could not list ${source.displayName} library (${error.javaClass.simpleName})")
            }
        }
    }

    fun instance(configId: String): MusicSource? = instances[configId]

    fun config(configId: String): SourceConfig? = configs.value.firstOrNull { it.id == configId }

    /** Zarz session records share the encrypted source store but are kept outside the exportable source list. */
    internal fun readProtectedValue(key: String): String? = prefs?.getString("protected_$key", null)

    internal fun writeProtectedValue(key: String, value: String): Boolean =
        prefs?.edit()?.putString("protected_$key", value)?.commit() == true

    fun serverCredentials(configId: String): RemoteServerCredentials? =
        config(configId)?.let { RemoteServerCredentialsStore.read(configId, it.baseUrl) }

    fun hasConfiguredRemoteServer(): Boolean = configs.value.any { config ->
        config.enabled && config.kind.isRemoteMusicServer && config.isComplete
    }

    /** Limits authenticated Jellyfin/OpenSubsonic requests to their configured origin. */
    fun isRemoteServerOriginAllowed(url: okhttp3.HttpUrl): Boolean {
        val origin = remoteServerOrigin(url)
        if ((temporaryRemoteServerOrigins[origin]?.get() ?: 0) > 0) return true
        return configs.value.any { config ->
            if (!config.enabled || !config.kind.isRemoteMusicServer || !config.isComplete) return@any false
            val base = config.baseUrl.trim().toHttpUrlOrNull() ?: return@any false
            base.scheme == url.scheme && base.host == url.host && base.port == url.port
        }
    }

    private fun remoteServerOrigin(url: okhttp3.HttpUrl) = "${url.scheme}://${url.host}:${url.port}"

    /** Saves secrets separately from exported preferences and the source list. */
    fun saveRemoteServer(config: SourceConfig, credentials: RemoteServerCredentials): Result<Unit> {
        if (!config.kind.isRemoteMusicServer) return Result.failure(IllegalArgumentException("Unsupported server type"))
        if (config.baseUrl.isBlank()) return Result.failure(IllegalArgumentException("Server URL is required"))
        val parsedUrl = config.baseUrl.trim().toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid server URL"))
        if (parsedUrl.host.isBlank() || parsedUrl.username.isNotEmpty() || parsedUrl.password.isNotEmpty() ||
            parsedUrl.query != null || parsedUrl.fragment != null || config.baseUrl.length > 2048
        ) {
            return Result.failure(IllegalArgumentException("Use a server URL without credentials, query, or fragment"))
        }
        if (!parsedUrl.isHttps) {
            return Result.failure(IllegalArgumentException("Server URL must use HTTPS"))
        }
        if (credentials.username.isBlank() || credentials.password.isBlank()) {
            return Result.failure(IllegalArgumentException("Username and password are required"))
        }
        this.config(config.id)?.takeIf { it.kind.isRemoteMusicServer }?.let {
            Http.cancelRequestsForOrigin(it.baseUrl)
        }
        if (!RemoteServerCredentialsStore.save(config.id, parsedUrl.toString(), credentials)) {
            return Result.failure(IllegalStateException("Secure credential storage is unavailable on this device"))
        }
        val tidied = config.tidied()
        if (configs.value.any { it.id == tidied.id }) update(tidied) else add(tidied)
        return Result.success(Unit)
    }

    fun remoteServerArtworkUri(configId: String, imageId: String): String =
        Uri.Builder()
            .scheme("bitchord")
            .authority("server-art")
            .appendQueryParameter("s", configId)
            .appendQueryParameter("i", imageId)
            .build()
            .toString()

    suspend fun loadRemoteServerArtwork(uri: Uri): ByteArray? {
        if (uri.scheme != "bitchord" || uri.authority != "server-art") return null
        val configId = uri.getQueryParameter("s") ?: return null
        val imageId = uri.getQueryParameter("i") ?: return null
        return instances[configId]?.artwork(imageId)
    }

    // ── Editing ─────────────────────────────────────────────────────────

    fun add(config: SourceConfig) = publish(configs.value + config.tidied())

    fun update(config: SourceConfig) =
        config.tidied().let { tidied ->
            publish(configs.value.map { if (it.id == tidied.id) tidied else it })
        }

    /**
     * The config as it should be stored, rather than as it was typed.
     *
     * Only addons have anything to tidy, and only their URL: the two forms
     * people paste — the addon's root and its `manifest.json` — address the
     * same server, and storing them as typed makes two configs that behave
     * identically look different on screen and compare unequal in
     * [configuredBy], which would rebuild a warm source over a cosmetic edit.
     * Normalising here rather than in the editor keeps it true for every caller
     * and not just the one with a text field.
     */
    private fun SourceConfig.tidied(): SourceConfig =
        if (kind == SourceKind.ADDON) copy(baseUrl = AddonClient.normalizeBase(baseUrl)) else this

    fun remove(configId: String) {
        val target = config(configId) ?: return
        if (target.kind in BUILT_IN_KINDS) return
        if (target.kind.isRemoteMusicServer) RemoteServerCredentialsStore.delete(configId)
        publish(configs.value.filterNot { it.id == configId })
    }

    /** TOFU integrity pin for scripts fetched from a user-configured module source. */
    fun verifyAndPinModuleScript(
        sourceId: String,
        moduleId: String,
        actualSha256: String,
        declaredSha256: String?,
        signerFingerprint: String? = null,
    ): Boolean {
        if (!sourceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || moduleId.isBlank() || moduleId.length > 256) return false
        if (!actualSha256.matches(Regex("[0-9a-f]{64}"))) return false
        val declared = declaredSha256?.trim()?.lowercase(Locale.ROOT)
        if (declared != null && (!declared.matches(Regex("[0-9a-f]{64}")) || declared != actualSha256)) return false
        return synchronized(moduleScriptPinLock) {
            val store = prefs ?: return@synchronized false
            val moduleKey = java.security.MessageDigest.getInstance("SHA-256")
                .digest(moduleId.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(Locale.ROOT, it) }
            val key = "$KEY_MODULE_SCRIPT_PIN_PREFIX${sourceId}_$moduleKey"
            val pinned = store.getString(key, null)
            if (pinned != null && pinned != actualSha256) return@synchronized false

            val signerKey = "$KEY_MODULE_SIGNER_PIN_PREFIX${sourceId}_$moduleKey"
            val pinnedSigner = store.getString(signerKey, null)
            // A module that has established a signing key cannot silently fall
            // back to an unsigned script or rotate to a different key.
            if (pinnedSigner != null && pinnedSigner != signerFingerprint) return@synchronized false
            if (signerFingerprint != null && !signerFingerprint.matches(Regex("[0-9a-f]{64}"))) {
                return@synchronized false
            }

            if (pinned != null && (signerFingerprint == null || pinnedSigner == signerFingerprint)) return@synchronized true
            val edit = store.edit()
            if (pinned == null) edit.putString(key, actualSha256)
            if (signerFingerprint != null && pinnedSigner == null) edit.putString(signerKey, signerFingerprint)
            edit.commit()
        }
    }

    /**
     * Turns one source on or off.
     *
     * YouTube is not switchable and silently ignores a request to disable it.
     * It is the only source that can supply a home feed, radio or related
     * tracks, and nothing else holds the full catalogue — switching it off
     * doesn't even stop it being played, because a YouTube-queued track whose
     * substitutes all miss still falls back to it. A switch that cannot honour
     * its own off position is worse than no switch, so it isn't offered one:
     * see [SourcesScreen][com.music.bitchord.ui.screens.SourcesScreen].
     */
    fun setEnabled(configId: String, enabled: Boolean) {
        if (!enabled && config(configId)?.kind == SourceKind.YOUTUBE) return
        publish(configs.value.map { if (it.id == configId) it.copy(enabled = enabled) else it })
    }

    /**
     * Puts the addons in [orderedIds], which is the order they will be asked in.
     *
     * The stored list *is* the priority order and needs no rank field to carry
     * it: [active] sorts by [SourceKind.ordinal] and Kotlin's sort is stable,
     * so two sources of the same kind keep the order they are held in here.
     * Writing a rank alongside would be a second source of truth for a fact the
     * list already states, and the two would drift the first time one was
     * written without the other.
     *
     * Ids that name nothing are dropped and addons the caller forgot to mention
     * are appended, so a list that has moved on since the drag started — an
     * addon removed on another screen, say — reorders what it can rather than
     * deleting the rest. Everything that is not an addon keeps its place, since
     * its rank is decided by its kind and is not the user's to set.
     */
    fun reorderAddons(orderedIds: List<String>) {
        val addons = configs.value.filter { it.kind.isUserAdded }
        if (addons.size < 2) return
        val byId = addons.associateBy { it.id }
        val moved = orderedIds.mapNotNull(byId::get)
        val missed = addons.filterNot { config -> moved.any { it.id == config.id } }
        val reordered = moved + missed
        if (reordered.map { it.id } == addons.map { it.id }) return
        publish(reordered + configs.value.filterNot { it.kind.isUserAdded })
    }

    private fun publish(next: List<SourceConfig>, persist: Boolean = true) {
        val previousConfigs = configs.value
        previousConfigs.forEach { previousConfig ->
            val currentConfig = next.firstOrNull { it.id == previousConfig.id }
            if (currentConfig == null || currentConfig.baseUrl != previousConfig.baseUrl) {
                clearModuleScriptPins(previousConfig.id)
            }
        }
        configs.value = next
        previousConfigs.filter { it.kind.isRemoteMusicServer }.forEach { previous ->
            val current = next.firstOrNull { it.id == previous.id }
            if (current == null || !current.enabled || current.baseUrl != previous.baseUrl
            ) {
                Http.cancelRequestsForOrigin(previous.baseUrl)
            }
        }
        // Rebuilt against the previous map so that an untouched source keeps
        // the instance it already had, rather than being replaced by an
        // identical-but-cold one every time an unrelated row is toggled.
        val previous = instances
        instances = next.associate { config ->
            val existing = previous[config.id]?.takeIf { it.configuredBy(config) }
            config.id to (existing ?: build(config))
        }
        // Whatever the rebuild above left behind, told so. An addon that was
        // edited or removed is holding a manifest, a set of search answers and
        // a handful of stream URLs that all describe the server it used to
        // point at, and its client's own scope keeps them alive whether or not
        // anything still references the source. Serving one of those afterwards
        // would be answering a question about the old address with the new one
        // selected.
        previous.values.filterNot { it in instances.values }
            .filterIsInstance<AddonSource>()
            .forEach { it.release() }
        if (persist) prefs?.edit()?.apply {
            putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), next))
        }?.apply()
    }

    private fun clearModuleScriptPins(sourceId: String) {
        synchronized(moduleScriptPinLock) {
            val store = prefs ?: return
            val prefixes = listOf(
                "$KEY_MODULE_SCRIPT_PIN_PREFIX${sourceId}_",
                "$KEY_MODULE_SIGNER_PIN_PREFIX${sourceId}_",
            )
            val keys = store.all.keys.filter { key -> prefixes.any(key::startsWith) }
            if (keys.isNotEmpty()) store.edit().apply { keys.forEach { remove(it) } }.commit()
        }
    }

    private fun migrateLegacyPlainSources(context: Context, encrypted: SharedPreferences) {
        val legacy = runCatching {
            context.getSharedPreferences("bitchord_sources_plain", Context.MODE_PRIVATE)
        }.getOrNull() ?: return
        val legacyValue = runCatching { legacy.getString(KEY_SOURCES, null) }.getOrNull()
        val secureValueExists = runCatching { encrypted.getString(KEY_SOURCES, null) != null }.getOrDefault(true)
        if (!legacyValue.isNullOrBlank() && !secureValueExists) {
            runCatching { encrypted.edit().putString(KEY_SOURCES, legacyValue).commit() }
        }
        discardLegacyPlainSources(context, legacy)
    }

    private fun discardLegacyPlainSources(context: Context, existing: SharedPreferences? = null) {
        runCatching {
            val legacy = existing ?: context.getSharedPreferences("bitchord_sources_plain", Context.MODE_PRIVATE)
            legacy.edit().clear().commit()
            context.deleteSharedPreferences("bitchord_sources_plain")
        }
    }

    /**
     * Works out what is at [url] and returns a config that speaks to it, or a
     * refusal saying what was found instead.
     *
     * This is what makes the editor accept "any JSON" rather than one shape.
     * The kind is *detected* rather than chosen up front: pasting an addon's
     * root, an addon's `manifest.json`, or a module index all end here, and
     * which [MusicSource] gets built is decided by what the server actually
     * returned. Anything recognised but unplayable — an extension registry, a
     * manifest that cannot stream — comes back as a failure carrying a line
     * written for the person reading it.
     *
     * [existing] is carried through so editing a saved source keeps its id and
     * its on/off state; a new source gets a fresh config.
     */
    suspend fun identify(url: String, existing: SourceConfig? = null): Result<SourceConfig> {
        val detected = SourceFormats.identify(url).getOrElse { return Result.failure(it) }
        return when (detected) {
            is DetectedFormat.Addon -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.ADDON)).copy(
                    kind = SourceKind.ADDON,
                    baseUrl = detected.baseUrl,
                    label = detected.manifest.displayName,
                ),
            )
            is DetectedFormat.ModuleIndex -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.CUSTOM_MODULE)).copy(
                    kind = SourceKind.CUSTOM_MODULE,
                    // The index URL itself, not a base: a module index is the
                    // document, where an addon's manifest only points at one.
                    baseUrl = detected.url,
                    label = existing?.label.orEmpty(),
                ),
            )
            is DetectedFormat.Unsupported -> Result.failure(AddonException(detected.reason))
        }
    }

    /**
     * The already-configured source pointing at [url], if there is one.
     *
     * Compared after [identify] has run rather than on the raw text, which is
     * what makes this catch the cases worth catching: an addon's root and its
     * `manifest.json` are the same server typed two ways, and both normalise to
     * one base before they reach here. A trailing slash, a `MANIFEST.JSON`, and
     * a host in a different case are all the same source too.
     *
     * [exceptId] is the source being edited, which is not its own duplicate —
     * without it, saving an existing addon without touching its URL would
     * refuse itself.
     */
    fun duplicateOf(url: String, exceptId: String? = null): SourceConfig? {
        val wanted = canonicalUrl(url)
        if (wanted.isEmpty()) return null
        return configs.value.firstOrNull { it.id != exceptId && canonicalUrl(it.baseUrl) == wanted }
    }

    /**
     * A URL reduced to the form two spellings of the same address share.
     *
     * Scheme and host are lowercased because they are case-insensitive; the
     * path deliberately is not, because on this protocol the path can carry a
     * user's token and two tokens differing only in case are two different
     * credentials. Falls back to the trimmed text when the URL will not parse,
     * so a malformed entry still compares equal to itself.
     */
    private fun canonicalUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        val path = parsed.encodedPath.trimEnd('/')
        val query = parsed.encodedQuery?.let { "?$it" }.orEmpty()
        return "${parsed.scheme}://${parsed.host}${if (parsed.port != defaultPort(parsed.scheme)) ":${parsed.port}" else ""}$path$query"
    }

    private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

    /**
     * Health-checks a config that hasn't been saved — what the editor's Test
     * button asks.
     *
     * Built fresh and thrown away rather than routed through [instances],
     * which hold the *stored* config: testing one of those would report on the
     * old address, which is precisely the state the user is in the middle of
     * correcting.
     */
    suspend fun probeCandidate(
        config: SourceConfig,
        credentials: RemoteServerCredentials? = null,
    ): SourceHealth {
        val parsed = config.baseUrl.toHttpUrlOrNull()
        val temporaryRemoteOrigin = parsed
            ?.takeIf { config.kind.isRemoteMusicServer }
            ?.let(::remoteServerOrigin)
        temporaryRemoteOrigin?.let { origin ->
            temporaryRemoteServerOrigins.computeIfAbsent(origin) { AtomicInteger() }.incrementAndGet()
        }
        return try {
            build(config, credentials).health()
        } finally {
            temporaryRemoteOrigin?.let { origin ->
                temporaryRemoteServerOrigins.computeIfPresent(origin) { _, count ->
                    if (count.decrementAndGet() <= 0) null else count
                }
            }
        }
    }

    private fun build(config: SourceConfig, credentials: RemoteServerCredentials? = null): MusicSource = when (config.kind) {
        SourceKind.ADDON -> AddonSource(config)
        // Same protocol, same implementation — the kinds differ only in rank.
        SourceKind.CUSTOM_MODULE -> ModuleSource(config)
        SourceKind.MODULE -> ModuleSource(config)
        SourceKind.JELLYFIN -> JellyfinMusicSource(config) {
            credentials ?: RemoteServerCredentialsStore.read(config.id, config.baseUrl)
        }
        SourceKind.NAVIDROME -> NavidromeMusicSource(config) {
            credentials ?: RemoteServerCredentialsStore.read(config.id, config.baseUrl)
        }
        SourceKind.KHINSIDER -> KhinsiderSource(config)
        SourceKind.TIDAL, SourceKind.QOBUZ -> LosslessMusicSource(config)
        SourceKind.YOUTUBE -> YouTubeSource(config)
    }

    /**
     * Whether an already-built instance still matches its stored config —
     * false after an edit that changes where it points, which is exactly when
     * the warm instance must be thrown away.
     */
    private fun MusicSource.configuredBy(config: SourceConfig): Boolean =
        this is ConfigBacked && this.config == config

    /** Implemented by sources that carry their [SourceConfig], so [publish] can tell a real edit from a no-op. */
    internal interface ConfigBacked {
        val config: SourceConfig
    }

    // ── Track identity ──────────────────────────────────────────────────

    /**
     * A source-backed track's id, as it travels through the queue.
     *
     * Packed into the existing [Song.videoId][com.music.bitchord.data.model.Song.videoId]
     * rather than added beside it: that field is the app's media id everywhere —
     * the queue, the notification, the history, the like state — and a second
     * identity field would have to be threaded through every one of them, with
     * each place that forgot silently falling back to treating the track as
     * YouTube's.
     */
    fun trackKey(configId: String, trackId: String) = "$PREFIX$configId$SEPARATOR$trackId"

    /** The `(configId, trackId)` inside a [trackKey], or null if this is an ordinary YouTube id. */
    fun parseTrackKey(key: String): Pair<String, String>? {
        if (!key.startsWith(PREFIX)) return null
        val body = key.removePrefix(PREFIX)
        val cut = body.indexOf(SEPARATOR)
        if (cut <= 0) return null
        return body.substring(0, cut) to body.substring(cut + SEPARATOR.length)
    }

    /** The playback URI for a source-backed track; [PlaybackService] resolves it at open time. */
    fun trackUri(configId: String, trackId: String): String =
        Uri.Builder()
            .scheme("bitchord")
            .authority("source")
            .appendQueryParameter("s", configId)
            .appendQueryParameter("t", trackId)
            .build()
            .toString()

    private val BUILT_IN_KINDS = listOf(SourceKind.KHINSIDER, SourceKind.TIDAL, SourceKind.QOBUZ, SourceKind.YOUTUBE)

    private const val KEY_SOURCES = "sources"
    private const val PREFIX = "src:"
    private const val SEPARATOR = "::"
}
