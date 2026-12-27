package com.music.bitchord.data.settings

import kotlinx.coroutines.flow.MutableStateFlow

/** Layout identifiers and appearance defaults used by ReChord's original Now Playing skins. */
enum class NowPlayingLayout { DEFAULT, VINYL, POSTER, TAPE_DECK, SPEAKER }

enum class VinylColorMode { BLACK, ALBUM, CUSTOM }

enum class VinylFinish {
    PLAIN, TRANSLUCENT, SMOKED, MARBLED, SWIRL, GALAXY, SPLATTER, SPLIT, COLOR_IN_COLOR,
    SHIMMER, METALLIC, GLITTER, PICTURE_DISC, PINWHEEL, TRI_COLOR, GOLD_RECORD,
}

data class VinylAppearance(
    val colorMode: VinylColorMode = VinylColorMode.BLACK,
    val finish: VinylFinish = VinylFinish.PLAIN,
    val customColor: Int = 0xFF275C79.toInt(),
    val secondaryColor: Int? = null,
)

enum class ReelFinish { ALUMINUM, BLACK, GOLD, CHROME, SMOKED }
enum class ReelColorMode { NATURAL, ALBUM, CUSTOM }
enum class TapeColor { BROWN, BLACK }
enum class ReelCover { CENTER, WHOLE_REEL, FULL }

data class TapeDeckAppearance(
    val finish: ReelFinish = ReelFinish.ALUMINUM,
    val colorMode: ReelColorMode = ReelColorMode.NATURAL,
    val customColor: Int = 0xFF33668D.toInt(),
    val tape: TapeColor = TapeColor.BROWN,
    val cover: ReelCover = ReelCover.CENTER,
)

enum class SpeakerConeFinish { PAPER, WOVEN, ALUMINUM }
enum class SpeakerColorMode { GRAPHITE, ALBUM, CUSTOM }

data class SpeakerAppearance(
    val finish: SpeakerConeFinish = SpeakerConeFinish.PAPER,
    val colorMode: SpeakerColorMode = SpeakerColorMode.GRAPHITE,
    val customColor: Int = 0xFF4B4E6D.toInt(),
    val fullSpeaker: Boolean = false,
    val moveWithMusic: Boolean = true,
)

/** Defaults from ReChord's upstream settings; the skin selector remains the only exposed control here. */
object PlayerSettings {
    val reduceAnimation = AppSettings.reduceAnimation
    val reduceDynamicBlur = AppSettings.reduceDynamicBlur
    // ReChord exposes this preference separately. MusicBeatSP has no equivalent
    // in its settings model, so preserve the upstream default (remaining time).
    val showTotalDuration = MutableStateFlow(false)
    val vinylAppearance = MutableStateFlow(VinylAppearance())
    val tapeDeckAppearance = MutableStateFlow(TapeDeckAppearance())
    val tapeDeckWholeReels = MutableStateFlow(true)
    val tapeDeckReelsLevel = MutableStateFlow(false)
    val speakerAppearance = MutableStateFlow(SpeakerAppearance())
}
