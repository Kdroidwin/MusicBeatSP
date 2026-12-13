package com.music.bitchord.data.settings

/** SponsorBlock categories that represent time ranges the player can skip. */
enum class SponsorBlockCategory(val apiValue: String) {
    SPONSOR("sponsor"),
    SELF_PROMOTION("selfpromo"),
    INTERACTION("interaction"),
    INTRO("intro"),
    OUTRO("outro"),
    PREVIEW("preview"),
    MUSIC_OFF_TOPIC("music_offtopic"),
    FILLER("filler"),
    ;

    companion object {
        val defaultSelection = setOf(SPONSOR.apiValue, SELF_PROMOTION.apiValue)
        val apiValues = entries.mapTo(linkedSetOf()) { it.apiValue }
    }
}
