package com.music.bitchord.playback

import com.music.bitchord.data.settings.ReplayGainLevelingMode
import kotlin.math.log10

/** Pure ReplayGain tag selection and gain calculation, kept separate from file I/O. */
object ReplayGainValues {
    fun hasGainTags(properties: Map<String, Array<String>>): Boolean = properties.keys.any { key ->
        key.endsWith("REPLAYGAIN_TRACK_GAIN", ignoreCase = true) ||
            key.endsWith("REPLAYGAIN_ALBUM_GAIN", ignoreCase = true)
    }

    fun calculateDb(
        properties: Map<String, Array<String>>,
        useAlbumGain: Boolean,
        preampDb: Float,
        preventClipping: Boolean,
        levelingMode: ReplayGainLevelingMode = ReplayGainLevelingMode.STANDARD,
    ): Float {
        fun value(suffix: String): String? = properties.entries
            .firstOrNull { (key, _) -> key.equals(suffix, ignoreCase = true) || key.endsWith(suffix, ignoreCase = true) }
            ?.value?.firstOrNull()?.trim()

        fun parseGain(raw: String?): Float? = raw
            ?.replace(Regex("(?i)\\s*dB\\s*$"), "")
            ?.trim()
            ?.toFloatOrNull()

        val rawGain = if (useAlbumGain) {
            value("REPLAYGAIN_ALBUM_GAIN") ?: value("REPLAYGAIN_TRACK_GAIN")
        } else {
            value("REPLAYGAIN_TRACK_GAIN") ?: value("REPLAYGAIN_ALBUM_GAIN")
        }
        val taggedGain = parseGain(rawGain) ?: return 0f
        val rawPeak = if (useAlbumGain) {
            value("REPLAYGAIN_ALBUM_PEAK") ?: value("REPLAYGAIN_TRACK_PEAK")
        } else {
            value("REPLAYGAIN_TRACK_PEAK") ?: value("REPLAYGAIN_ALBUM_PEAK")
        }
        val peak = rawPeak?.toFloatOrNull()
        val requestedGain = (taggedGain + preampDb).coerceIn(-24f, 12f)
        val clippingLimit = if (preventClipping && peak != null && peak > 0f) {
            (-20f * log10(peak)).coerceAtLeast(-24f)
        } else {
            12f
        }
        val result = when (levelingMode) {
            ReplayGainLevelingMode.STANDARD ->
                if (requestedGain > 0f) minOf(requestedGain, clippingLimit) else requestedGain
            ReplayGainLevelingMode.ATTENUATE_ONLY ->
                // Never amplify in this mode, but still honor the user's
                // clipping guard when the source peak itself is above 0 dBFS.
                requestedGain.coerceAtMost(minOf(0f, clippingLimit))
            ReplayGainLevelingMode.BOOST_ONLY -> {
                // If the measured peak leaves no positive headroom, keep unity
                // gain rather than applying a negative correction in a mode
                // that promises to boost only.
                if (clippingLimit <= 0f) 0f else minOf(requestedGain, clippingLimit).coerceAtLeast(0f)
            }
        }
        return result.coerceIn(-24f, 12f)
    }

    /**
     * Reads a track's integrated loudness from standard R128 Q7.8 tags or the
     * equivalent ReplayGain reference. ReplayGain's fixed -18 LUFS reference
     * lets the existing local scan cache be reused without running a second
     * decoder pass.
     */
    fun integratedLufs(
        properties: Map<String, Array<String>>,
        useAlbumGain: Boolean = false,
    ): Float? {
        fun value(suffix: String): String? = properties.entries
            .firstOrNull { (key, _) -> key.equals(suffix, ignoreCase = true) || key.endsWith(suffix, ignoreCase = true) }
            ?.value?.firstOrNull()?.trim()

        fun selected(trackSuffix: String, albumSuffix: String): String? = if (useAlbumGain) {
            value(albumSuffix) ?: value(trackSuffix)
        } else {
            value(trackSuffix) ?: value(albumSuffix)
        }

        val r128 = selected("R128_TRACK_GAIN", "R128_ALBUM_GAIN")?.toFloatOrNull()
        if (r128 != null && r128.isFinite()) {
            // R128 gain tags store signed Q7.8 gain relative to -23 LUFS.
            return (-23f - (r128 / 256f)).takeIf(Float::isFinite)
        }

        val replayGain = selected("REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN")
            ?.replace(Regex("(?i)\\s*dB\\s*$"), "")
            ?.trim()
            ?.toFloatOrNull()
            ?.takeIf(Float::isFinite)
        return replayGain?.let { -18f - it }
    }

    fun calculateLufsGainDb(
        properties: Map<String, Array<String>>,
        targetLufs: Float,
        useAlbumGain: Boolean = false,
        preventClipping: Boolean = true,
    ): Float? {
        val lufs = integratedLufs(properties, useAlbumGain) ?: return null
        val requested = (targetLufs - lufs).coerceIn(-24f, 12f)
        if (!preventClipping) return requested

        val peakSuffix = if (useAlbumGain) "REPLAYGAIN_ALBUM_PEAK" else "REPLAYGAIN_TRACK_PEAK"
        val alternatePeakSuffix = if (useAlbumGain) "REPLAYGAIN_TRACK_PEAK" else "REPLAYGAIN_ALBUM_PEAK"
        val peak = sequenceOf(peakSuffix, alternatePeakSuffix)
            .mapNotNull { suffix ->
                properties.entries.firstOrNull { (key, _) ->
                    key.equals(suffix, ignoreCase = true) || key.endsWith(suffix, ignoreCase = true)
                }?.value?.firstOrNull()?.trim()?.toFloatOrNull()
            }
            .firstOrNull { it.isFinite() && it > 0f }
        val clippingLimit = peak?.let { (-20f * log10(it)).coerceAtLeast(-24f) } ?: 12f
        return minOf(requested, clippingLimit).coerceIn(-24f, 12f)
    }
}
