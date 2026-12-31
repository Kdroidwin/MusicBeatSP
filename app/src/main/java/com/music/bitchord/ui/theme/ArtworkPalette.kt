package com.music.bitchord.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.widget.MediaWidgetPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.sqrt

/** Present only while the user has enabled player-coloured action menus. */
val LocalPlayerMenuPalette = compositionLocalOf<ArtworkPalette?> { null }

/**
 * The colours an album, playlist or artist page paints itself in.
 *
 * Apple Music's release pages are not one design tinted five ways — the whole
 * page is derived from the sleeve, down to which grey the metadata line is. So
 * rather than hand callers a raw swatch and let each of them guess, this is the
 * finished set: a page tint, an accent that is legible *on that tint*, and the
 * two text colours and hairline that go with them.
 *
 * Every value is theme-aware. The same sleeve yields a near-black tint in dark
 * mode and a pale wash of the same hue in light mode, which is the only way the
 * pages stay readable when the app's theme disagrees with the artwork's.
 */
@Immutable
data class ArtworkPalette(
    /** The page's background wash. */
    val background: Color,
    /**
     * The colour the artwork's own bottom edge blurs down to.
     *
     * A blur wide enough to lose the picture leaves the mean of what it
     * sampled, so a page that starts from this colour where the artwork stops
     * reads as that blur carrying on rather than as a second surface beginning.
     * Lighter than [background], which the page still settles into further
     * down — the artwork's colour is strongest right under the artwork.
     */
    val wash: Color,
    /** Fill for the glass buttons and chips that sit on [background]. */
    val elevated: Color,
    /** The artwork's own colour, contrast-corrected — titles, icons, Play. */
    val accent: Color,
    val onBackground: Color,
    val onBackgroundVariant: Color,
    val divider: Color,
    /** Whether the artwork was decoded; false means the caller is still seeing theme fallback colours. */
    val isResolved: Boolean = true,
    /** Exact artwork-derived colors used by the Now Playing 4×1 widget. */
    val widget4x1Surface: Color = Color(MediaWidgetPalette.DEFAULT_SURFACE),
    val widget4x1Accent: Color = Color(MediaWidgetPalette.DEFAULT_ACCENT),
    val widget4x1Foreground: Color = Color(MediaWidgetPalette.DEFAULT_FOREGROUND),
)

/**
 * Pulls [ArtworkPalette] out of the artwork at [imageUrl].
 *
 * Artwork that has already been read once is tinted on the very first frame,
 * off [seedCache] — a sheet opened from a page it shares a cover with, or a
 * page opened twice, has nothing to wait for and nothing to fade. Only a sleeve
 * genuinely being seen for the first time starts from the theme's own colours
 * and warms into the artwork's, so it never flashes a placeholder tint.
 * "Reduce animation" turns that crossfade into a cut.
 */
@Composable
fun rememberArtworkPalette(
    imageUrl: String?,
    dark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    /**
     * The artwork size to read, which should be whichever one the surface
     * already has on screen, matching the backdrop drawn from it.
     *
     * A quantiser cares about a thumbnail's resolution no more than a blur
     * does, so the only thing this choice decides is whether the read comes
     * out of the cache or off the network.
     */
    artPx: Int = CARD_ART_PX,
    /** Skip the generic theme-colour crossfade when a caller draws its own transition. */
    animateOnLoad: Boolean = true,
): ArtworkPalette {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val artworkCacheKey = remember(imageUrl, folderArtworkFallbackMode) {
        "$imageUrl|folder-art-mode=${folderArtworkFallbackMode.persistedValue}"
    }

    // The two swatches everything else is derived from, or null until read.
    var seed by remember(artworkCacheKey) {
        mutableStateOf(
            artworkCacheKey.takeIf { imageUrl != null }?.let { key ->
                seedCache[key] ?: readPersistentSeed(context, key)?.also { seedCache[key] = it }
            },
        )
    }
    // Whether the colours were there from the first frame. If they were, there
    // is nothing to crossfade *from* and animating would only put a delay in
    // front of a surface that could already be right.
    val knownUpFront = remember(artworkCacheKey) { seed != null }

    LaunchedEffect(imageUrl, artPx, folderArtworkFallbackMode) {
        if (imageUrl == null || seed != null) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            // The size the artwork is *displayed* at, deliberately: the fetch
            // then shares a disk-cache entry with the row, card or backdrop
            // drawing the same artwork, instead of pulling its own copy over
            // the wire — which is the difference between a surface that is
            // tinted as it opens and one that turns colour a second later.
            .data(imageUrl.artworkAt(artPx))
            .size(PALETTE_PX) // palette quality holds up here, and it's far faster
            .diskCacheKey("artwork-palette-v1:${stableArtworkHash(imageUrl)}:$PALETTE_PX")
            .allowHardware(false) // Palette needs pixel access
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return@LaunchedEffect
        // Quantising 128² pixels is not free, and this coroutine is on the main
        // dispatcher — left there it stutters whatever is animating the surface in.
        val extracted = withContext(Dispatchers.Default) {
            bitmap.artworkFingerprint() to seedOf(bitmap)
        }
        val found = extracted.second ?: return@LaunchedEffect
        // MediaStore can expose one identical album cover through several
        // track-specific URIs. Reuse the first palette for identical decoded
        // pixels so those rows cannot switch the page colour just because
        // their source URI or album id differs.
        val resolved = pixelSeedCache[extracted.first] ?: found.also {
            pixelSeedCache[extracted.first] = it
        }
        seedCache[artworkCacheKey] = resolved
        withContext(Dispatchers.IO) { writePersistentSeed(context, artworkCacheKey, resolved) }
        seed = resolved
    }

    val target = seed?.toPalette(dark) ?: ArtworkPalette(
        background = scheme.background,
        wash = scheme.background,
        elevated = scheme.surfaceVariant,
        accent = scheme.primary,
        onBackground = scheme.onBackground,
        onBackgroundVariant = scheme.onSurfaceVariant,
        divider = scheme.outline,
    )

    val spec: AnimationSpec<Color> = if (!animateOnLoad || reduceAnimation || knownUpFront) {
        snap()
    } else {
        tween(TINT_FADE_MS)
    }
    return ArtworkPalette(
        background = animateColorAsState(target.background, spec, label = "tintBackground").value,
        wash = animateColorAsState(target.wash, spec, label = "tintWash").value,
        elevated = animateColorAsState(target.elevated, spec, label = "tintElevated").value,
        accent = animateColorAsState(target.accent, spec, label = "tintAccent").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "tintOn").value,
        onBackgroundVariant = animateColorAsState(
            target.onBackgroundVariant, spec, label = "tintOnVariant",
        ).value,
        divider = animateColorAsState(target.divider, spec, label = "tintDivider").value,
        isResolved = seed != null,
        widget4x1Surface = animateColorAsState(target.widget4x1Surface, spec, label = "widgetSurface").value,
        widget4x1Accent = animateColorAsState(target.widget4x1Accent, spec, label = "widgetAccent").value,
        widget4x1Foreground = animateColorAsState(target.widget4x1Foreground, spec, label = "widgetForeground").value,
    )
}

/** Adapts the exact mesh-derived player backdrop colours to the shared menu palette. */
@Composable
fun rememberPlayerMenuPalette(imageUrl: String?): ArtworkPalette {
    val scheme: ColorScheme = rememberPlayerBackdropColorScheme(imageUrl) ?: MaterialTheme.colorScheme
    return remember(scheme) {
        ArtworkPalette(
            background = scheme.background,
            wash = scheme.surfaceVariant,
            elevated = scheme.surfaceContainerHigh,
            accent = scheme.primary,
            onBackground = scheme.onBackground,
            onBackgroundVariant = scheme.onSurfaceVariant,
            divider = scheme.outlineVariant,
        )
    }
}

/**
 * Resolve one artwork source for song-based popup surfaces.
 *
 * Start with the same local-aware source used by track artwork. Some local
 * songs have a valid online thumbnail but no readable embedded image, so test
 * that source and fall back to the remote thumbnail only when it cannot load.
 * Callers use the returned URL for both palette extraction and the blurred
 * backdrop, keeping the visible track art and the sheet colours in sync.
 */
@Composable
fun rememberSongArtworkUrl(song: Song?, artPx: Int = CARD_ART_PX): String? {
    val context = LocalContext.current
    val folderArtworkFallbackMode by AppSettings.folderArtworkFallbackMode.collectAsStateWithLifecycle()
    val primary = remember(song, artPx, folderArtworkFallbackMode) { song?.artworkAt(artPx) }
    val remote = remember(song?.thumbnailUrl, artPx) {
        song?.thumbnailUrl
            ?.takeIf { source ->
                runCatching { android.net.Uri.parse(source).scheme in setOf("http", "https") }
                    .getOrDefault(false)
            }
            ?.artworkAt(artPx)
    }
    var resolvedUrl by remember(primary, remote) { mutableStateOf(primary ?: remote) }

    LaunchedEffect(primary, remote) {
        if (primary == null || remote == null || primary == remote) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(primary)
            .size(PALETTE_PX)
            .build()
        if (SingletonImageLoader.get(context).execute(request) !is SuccessResult) {
            resolvedUrl = remote
        }
    }

    return resolvedUrl
}

/**
 * Colours already read, keyed by artwork URL.
 *
 * Reading them again costs a decode and a quantise for an answer that cannot
 * have changed — the artwork at a URL is the artwork at that URL. Access is
 * from composition and from the resumption of [rememberArtworkPalette]'s
 * effect, both on the main thread, so it needs no locking of its own.
 */
private val seedCache = object : LinkedHashMap<String, Seed>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, Seed>) = size > SEED_CACHE_ENTRIES
}

/** Deduplicates palette results when identical artwork is addressed by different track URIs. */
private val pixelSeedCache = object : LinkedHashMap<String, Seed>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, Seed>) = size > SEED_CACHE_ENTRIES
}

/** Compact, mildly quantised pixel signature for artwork returned at different URLs. */
private fun Bitmap.artworkFingerprint(): String = buildString(8 * 8 * 3) {
    val hex = "0123456789abcdef"
    for (sampleY in 0 until 8) {
        val y = ((sampleY + 0.5f) * height / 8f).toInt().coerceIn(0, height - 1)
        for (sampleX in 0 until 8) {
            val x = ((sampleX + 0.5f) * width / 8f).toInt().coerceIn(0, width - 1)
            val pixel = getPixel(x, y)
            append(hex[((pixel shr 16) and 0xFF) ushr 4])
            append(hex[((pixel shr 8) and 0xFF) ushr 4])
            append(hex[(pixel and 0xFF) ushr 4])
        }
    }
}

/** Deep enough to cover a session's browsing without holding a screenful of colours. */
private const val SEED_CACHE_ENTRIES = 128

private const val PALETTE_PX = 128

/** Short: this is a surface settling into its colour, not an effect in itself. */
private const val TINT_FADE_MS = 260

private const val PERSISTENT_SEED_CACHE_ENTRIES = 512
private const val PALETTE_SEED_PREFERENCES = "artwork_palette_cache"
private const val PALETTE_SEED_PREFIX = "seed_"
private val persistentSeedLock = Any()

private fun stableArtworkHash(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }

/** Persist only extracted colours; source URLs can expire while the colours remain useful. */
private fun readPersistentSeed(context: android.content.Context, key: String): Seed? = synchronized(persistentSeedLock) {
    val serialized = context.getSharedPreferences(PALETTE_SEED_PREFERENCES, android.content.Context.MODE_PRIVATE)
        .getString(PALETTE_SEED_PREFIX + stableArtworkHash(key), null)
        ?: return@synchronized null
    val parts = serialized.split(',')
    if (parts.size != 7 || parts[6] != "1") return@synchronized null
    fun color(index: Int): Color? = parts[index].toLongOrNull(16)?.let(::Color)
    val dominant = color(0) ?: return@synchronized null
    val vibrant = parts[1].takeUnless { it == "-" }?.toLongOrNull(16)?.let(::Color)
    val edge = color(2) ?: return@synchronized null
    val widgetSurface = parts[3].toLongOrNull(16)?.toInt() ?: return@synchronized null
    val widgetForeground = parts[4].toLongOrNull(16)?.toInt() ?: return@synchronized null
    val widgetAccent = parts[5].toLongOrNull(16)?.toInt() ?: return@synchronized null
    Seed(dominant, vibrant, edge, MediaWidgetPalette.Colors(widgetSurface, widgetForeground, widgetAccent))
}

private fun writePersistentSeed(context: android.content.Context, key: String, seed: Seed) {
    synchronized(persistentSeedLock) {
        val preferences = context.getSharedPreferences(PALETTE_SEED_PREFERENCES, android.content.Context.MODE_PRIVATE)
        val serialized = listOf(
            seed.dominant.toArgb().toUInt().toString(16),
            seed.vibrant?.toArgb()?.toUInt()?.toString(16) ?: "-",
            seed.edge.toArgb().toUInt().toString(16),
            seed.widget4x1Colors.surface.toUInt().toString(16),
            seed.widget4x1Colors.foreground.toUInt().toString(16),
            seed.widget4x1Colors.accent.toUInt().toString(16),
            "1",
        ).joinToString(",")
        val cacheKey = PALETTE_SEED_PREFIX + stableArtworkHash(key)
        val editor = preferences.edit().putString(cacheKey, serialized)
        val existing = preferences.all.keys.filter { it.startsWith(PALETTE_SEED_PREFIX) && it != cacheKey }
        if (existing.size >= PERSISTENT_SEED_CACHE_ENTRIES) {
            existing.take(existing.size - PERSISTENT_SEED_CACHE_ENTRIES + 1).forEach(editor::remove)
        }
        editor.apply()
    }
}

/**
 * The raw artwork colours: what the page is mostly made of, its brightest
 * note, and what its bottom edge averages out to.
 */
private data class Seed(
    val dominant: Color,
    val vibrant: Color?,
    val edge: Color,
    val widget4x1Colors: MediaWidgetPalette.Colors,
)

private fun seedOf(bitmap: Bitmap): Seed? {
    fun swatches(builder: Palette.Builder) =
        builder.maximumColorCount(SWATCH_COUNT).generate().swatches

    // The default filter throws away near-black and near-white, which on a
    // monochrome sleeve is the entire image — see MeshGradientBackground, which
    // hit the same wall.
    val found = swatches(Palette.from(bitmap)).ifEmpty {
        swatches(Palette.from(bitmap).clearFilters())
    }
    if (found.isEmpty()) return null

    val dominant = found.maxBy { it.population }
    // Ignore small saturated specks before ranking. Scoring every swatch by
    // saturation alone lets a tiny pink logo or ribbon tint an entire screen.
    // Near-grays are excluded too: their hue is arbitrary (often zero/red),
    // and forcing saturation on those swatches produced unexplained pink for
    // monochrome and muted album covers.
    val strongestPopulation = found.maxOf { it.population }
    val vibrant = found.asSequence()
        .filter { it.population >= strongestPopulation * MIN_ACCENT_POPULATION_RATIO }
        .mapNotNull { swatch ->
            val hsl = FloatArray(3).also { ColorUtils.colorToHSL(swatch.rgb, it) }
            if (hsl[1] < MIN_ACCENT_SATURATION) null
            else swatch to (hsl[1] * sqrt(swatch.population.toFloat()))
        }
        .maxByOrNull { it.second }
        ?.first
        ?.let { Color(it.rgb) }
        ?: Color(dominant.rgb).takeIf { color ->
            FloatArray(3).also { hsl -> ColorUtils.colorToHSL(color.toArgb(), hsl) }[1] >= MIN_ACCENT_SATURATION
        }
    return Seed(
        dominant = Color(dominant.rgb),
        vibrant = vibrant,
        edge = bitmap.bottomEdgeColor(),
        widget4x1Colors = MediaWidgetPalette.from(bitmap),
    )
}

private const val SWATCH_COUNT = 24
private const val MIN_ACCENT_POPULATION_RATIO = 0.12f
private const val MIN_ACCENT_SATURATION = 0.18f

/**
 * The mean of the artwork's bottom band — what a blur wide enough to lose the
 * picture leaves behind at that edge.
 *
 * A flat mean rather than a quantised swatch on purpose: a blur has no notion
 * of which colour is *important*, and the page under the artwork has to match
 * what the blur actually produced, not what the picture is about.
 */
private fun Bitmap.bottomEdgeColor(): Color {
    val band = (height * EDGE_BAND).toInt().coerceIn(1, height)
    val pixels = IntArray(width * band)
    getPixels(pixels, 0, width, 0, height - band, width, band)

    var red = 0L
    var green = 0L
    var blue = 0L
    pixels.forEach { pixel ->
        red += (pixel shr 16) and 0xFF
        green += (pixel shr 8) and 0xFF
        blue += pixel and 0xFF
    }
    val count = pixels.size.coerceAtLeast(1)
    return Color(
        red = (red / count).toInt(),
        green = (green / count).toInt(),
        blue = (blue / count).toInt(),
    )
}

/** How much of the artwork's height the edge colour is read from. */
private const val EDGE_BAND = 0.18f

private fun Seed.toPalette(dark: Boolean): ArtworkPalette = if (dark) {
    val accent = vibrant ?: Color(0xFFE0E0E0)
    ArtworkPalette(
        // Deep enough that white body text clears contrast on any sleeve, but
        // not so deep the hue is gone — the whole point is that the page is
        // recognisably *this* record's colour.
        background = dominant.withHsl(saturation = { it.coerceIn(0.20f, 0.62f) }, lightness = { 0.13f }),
        // Follows the edge's own brightness within a band that stays clear of
        // white body text at the top and of [background] at the bottom: a
        // sleeve that ends dark hands over almost invisibly, one that ends
        // bright leaves a page that is visibly lit from under the artwork.
        wash = edge.withHsl(
            saturation = { if (it < 0.18f) it else it.coerceIn(0.18f, 0.58f) },
            lightness = { it.coerceIn(0.14f, 0.24f) },
        ),
        elevated = dominant.withHsl(saturation = { it.coerceIn(0.20f, 0.62f) }, lightness = { 0.22f }),
        accent = accent.withHsl(
            saturation = { it.coerceIn(MIN_ACCENT_SATURATION, 0.78f) },
            lightness = { it.coerceIn(0.62f, 0.78f) },
        ),
        onBackground = Color.White,
        // Well above the grey the untinted screens use for secondary text. A
        // tint is a *coloured* background, not a black one, so the contrast a
        // dim grey has against black is not the contrast it has here — artist
        // names were sinking into the wash on mid-toned sleeves.
        onBackgroundVariant = Color.White.copy(alpha = 0.80f),
        divider = Color.White.copy(alpha = 0.12f),
        widget4x1Surface = Color(widget4x1Colors.surface),
        widget4x1Accent = Color(widget4x1Colors.accent),
        widget4x1Foreground = Color(widget4x1Colors.foreground),
    )
} else {
    val accent = vibrant ?: Color(0xFF424242)
    ArtworkPalette(
        background = dominant.withHsl(saturation = { it.coerceIn(0.14f, 0.50f) }, lightness = { 0.91f }),
        wash = edge.withHsl(
            saturation = { if (it < 0.12f) it else it.coerceIn(0.12f, 0.46f) },
            lightness = { it.coerceIn(0.78f, 0.90f) },
        ),
        elevated = dominant.withHsl(saturation = { it.coerceIn(0.14f, 0.50f) }, lightness = { 0.83f }),
        accent = accent.withHsl(
            saturation = { it.coerceIn(MIN_ACCENT_SATURATION, 0.78f) },
            lightness = { it.coerceIn(0.30f, 0.44f) },
        ),
        onBackground = Color.Black,
        onBackgroundVariant = Color.Black.copy(alpha = 0.70f),
        divider = Color.Black.copy(alpha = 0.10f),
        widget4x1Surface = Color(widget4x1Colors.surface),
        widget4x1Accent = Color(widget4x1Colors.accent),
        widget4x1Foreground = Color(widget4x1Colors.foreground),
    )
}

private fun Color.withHsl(
    saturation: (Float) -> Float = { it },
    lightness: (Float) -> Float = { it },
): Color {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(toArgb(), it) }
    hsl[1] = saturation(hsl[1]).coerceIn(0f, 1f)
    hsl[2] = lightness(hsl[2]).coerceIn(0f, 1f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/** Perceived brightness, used only to tell a dark theme from a light one. */
private fun Color.luminance(): Float = ColorUtils.calculateLuminance(toArgb()).toFloat()
