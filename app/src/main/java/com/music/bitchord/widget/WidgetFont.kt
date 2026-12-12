package com.music.bitchord.widget

import android.content.Context
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.LocaleSpan
import android.text.style.TypefaceSpan
import android.widget.RemoteViews
import java.util.Locale

/** Applies an optional font-family span to widget text without changing app typography. */
internal object WidgetFont {
    private const val PREFS = "bitchord_settings"
    private const val ENABLED = "widget_custom_font_enabled"
    private const val FAMILY = "widget_font_family"
    private const val TEXT_COLOR = "widget_text_color_hex"
    private val familyNames = mapOf(
        "sans-serif" to "sans-serif",
        "serif" to "serif",
        "monospace" to "monospace",
        // Android exposes Japanese Noto as a locale fallback, not as a named
        // Typeface family. The sans-serif family therefore selects its native
        // Noto JP glyphs while keeping the widget font portable across devices.
        "noto-sans-jp" to "sans-serif",
    )

    fun apply(context: Context, text: CharSequence): CharSequence {
        if (text.isEmpty()) return text
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!preferences.getBoolean(ENABLED, false)) return text
        val selectedFamily = preferences.getString(FAMILY, "sans-serif") ?: "sans-serif"
        val family = familyNames[selectedFamily] ?: "sans-serif"
        return SpannableString(text).apply {
            setSpan(TypefaceSpan(family), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (selectedFamily == "noto-sans-jp") {
                setSpan(LocaleSpan(Locale.JAPAN), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    /** Leaves each layout's existing automatic/palette colour in place when unset. */
    fun applyTextColor(context: Context, views: RemoteViews, vararg textViewIds: Int) {
        val hex = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(TEXT_COLOR, null)
            ?.takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) }
            ?: return
        val color = runCatching { Color.parseColor(hex) }.getOrNull() ?: return
        textViewIds.forEach { views.setTextColor(it, color) }
    }
}
