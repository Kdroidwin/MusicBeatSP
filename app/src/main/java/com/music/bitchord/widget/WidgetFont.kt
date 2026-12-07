package com.music.bitchord.widget

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan

/** Applies an optional font-family span to widget text without changing app typography. */
internal object WidgetFont {
    private const val PREFS = "bitchord_settings"
    private const val ENABLED = "widget_custom_font_enabled"
    private const val FAMILY = "widget_font_family"
    private val allowedFamilies = setOf("sans-serif", "serif", "monospace")

    fun apply(context: Context, text: CharSequence): CharSequence {
        if (text.isEmpty()) return text
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!preferences.getBoolean(ENABLED, false)) return text
        val family = preferences.getString(FAMILY, "sans-serif")
            ?.takeIf { it in allowedFamilies } ?: "sans-serif"
        return SpannableString(text).apply {
            setSpan(TypefaceSpan(family), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
