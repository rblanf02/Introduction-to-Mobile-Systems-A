package com.steppy.app.ui

import java.util.Locale

/**
 * Text for the estimated distance on Today and the optional height field in Profile
 * (PROJECT_PLAN §5 "Estimated distance", §6 accessibility).
 *
 * Pure Kotlin with the [Locale] passed in, so it can be unit tested on the JVM.
 */
object DistanceText {

    /** The height field only takes digits; no valid height has more than 3. */
    const val MAX_HEIGHT_DIGITS = 3

    private const val ONE_KM = 1.0

    /** One decimal, e.g. "5.2" (or "5,2" in locales that use a decimal comma). */
    private fun oneDecimal(km: Double, locale: Locale): String =
        String.format(locale, "%.1f", km.coerceAtLeast(0.0))

    /** Visible label, e.g. "≈ 5.2 km". */
    fun shortLabel(km: Double, locale: Locale): String = "≈ ${oneDecimal(km, locale)} km"

    /** TalkBack description, e.g. "about 5.2 kilometres" ("about 1.0 kilometre" for exactly 1.0). */
    fun spokenLabel(km: Double, locale: Locale): String {
        val number = oneDecimal(km, locale)
        val unit = if (number == oneDecimal(ONE_KM, locale)) "kilometre" else "kilometres"
        return "about $number $unit"
    }

    /** Keeps only digits, at most [MAX_HEIGHT_DIGITS], so the field never holds a non-number. */
    fun sanitizeHeightInput(text: String): String =
        text.filter { it in '0'..'9' }.take(MAX_HEIGHT_DIGITS)

    /**
     * Height to save from the field: null (clears the height) when it is empty, otherwise the
     * number. The range (100–250 cm) is checked by `SteppyViewModel.updateHeight`.
     */
    fun parseHeightInput(text: String): Int? =
        sanitizeHeightInput(text).takeIf { it.isNotEmpty() }?.toInt()
}
