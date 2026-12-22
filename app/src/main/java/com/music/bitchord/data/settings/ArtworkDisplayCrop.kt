package com.music.bitchord.data.settings

import org.json.JSONObject

/** Display-only crop. Coordinates are normalized within the available zoom margin. */
data class ArtworkDisplayCrop(
    val zoom: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
) {
    fun toJson() = JSONObject().put("zoom", zoom.toDouble()).put("x", x.toDouble()).put("y", y.toDouble())

    companion object {
        const val MIN_ZOOM = 0.8f
        const val MAX_ZOOM = 4f

        fun fromJson(json: JSONObject) = ArtworkDisplayCrop(
            zoom = json.optDouble("zoom", 1.0).toFloat().takeIf { it.isFinite() }?.coerceIn(MIN_ZOOM, MAX_ZOOM) ?: 1f,
            x = json.optDouble("x", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-1f, 1f) ?: 0f,
            y = json.optDouble("y", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-1f, 1f) ?: 0f,
        )
    }
}
