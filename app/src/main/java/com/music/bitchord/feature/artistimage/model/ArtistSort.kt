package com.music.bitchord.feature.artistimage.model

/**
 * Sorting modes specific to the Artists library page.
 */
enum class ArtistSort {
    /** Preserve the library's original order: most tracks first, then name. */
    DEFAULT,

    /** Sort by number of tracks descending, tie-breaking alphabetically. */
    MOST_SONGS,

    /** Sort by aggregate play count descending. */
    MOST_PLAYED,

    /** Sort by the latest play among this artist's tracks. */
    RECENTLY_PLAYED,

    /** Sort by the most recently added track. */
    DATE_ADDED,

    /** Sort by the most recently updated track. */
    DATE_MODIFIED,

    /** Sort alphabetically ascending (A to Z). */
    NAME_ASC,

    /** Sort alphabetically descending (Z to A). */
    NAME_DESC,

    /** Keep the order chosen by dragging library entries. */
    MANUAL;

    fun label(): String = when (this) {
        DEFAULT -> "Default order"
        MOST_SONGS -> "Most Songs"
        MOST_PLAYED -> "Most Played"
        RECENTLY_PLAYED -> "Recently Played"
        DATE_ADDED -> "Date Added"
        DATE_MODIFIED -> "Date Modified"
        NAME_ASC -> "A to Z"
        NAME_DESC -> "Z to A"
        MANUAL -> "Custom order"
    }
}
