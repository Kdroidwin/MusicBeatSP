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
}
