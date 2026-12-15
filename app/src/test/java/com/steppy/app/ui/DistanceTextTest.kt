package com.steppy.app.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTextTest {

    private val english = Locale.US
    private val portuguese = Locale.forLanguageTag("pt-BR")

    @Test
    fun shortLabel_roundsToOneDecimalWithApproxSign() {
        val labels = listOf(5.2, 5.24, 5.26, 0.0, 12.0).map { DistanceText.shortLabel(it, english) }

        assertEquals(listOf("≈ 5.2 km", "≈ 5.2 km", "≈ 5.3 km", "≈ 0.0 km", "≈ 12.0 km"), labels)
    }

    @Test
    fun shortLabel_usesDecimalCommaInPortuguese() {
        val label = DistanceText.shortLabel(5.2, portuguese)

        assertEquals("≈ 5,2 km", label)
    }

    @Test
    fun shortLabel_negativeDistanceShowsZero() {
        val label = DistanceText.shortLabel(-3.0, english)

        assertEquals("≈ 0.0 km", label)
    }

    @Test
    fun spokenLabel_pluralForMostValues() {
        val labels = listOf(5.2, 0.0, 0.5, 2.0).map { DistanceText.spokenLabel(it, english) }

        assertEquals(
            listOf(
                "about 5.2 kilometres",
                "about 0.0 kilometres",
                "about 0.5 kilometres",
                "about 2.0 kilometres",
            ),
            labels,
        )
    }

    @Test
    fun spokenLabel_singularForExactlyOne() {
        val label = DistanceText.spokenLabel(1.0, english)

        assertEquals("about 1.0 kilometre", label)
    }

    @Test
    fun spokenLabel_singularWhenRoundsToOnePointZero() {
        val label = DistanceText.spokenLabel(1.04, english)

        assertEquals("about 1.0 kilometre", label)
    }

    @Test
    fun spokenLabel_pluralJustAboveOnePointOne() {
        val label = DistanceText.spokenLabel(1.1, english)

        assertEquals("about 1.1 kilometres", label)
    }

    @Test
    fun spokenLabel_singularInPortugueseLocaleForOne() {
        val label = DistanceText.spokenLabel(1.0, portuguese)

        assertEquals("about 1,0 kilometre", label)
    }

    @Test
    fun sanitizeHeightInput_dropsNonDigits() {
        val results = listOf("1a7b5", "17.5", "-170", " 170 ", "abc", "").map(DistanceText::sanitizeHeightInput)

        assertEquals(listOf("175", "175", "170", "170", "", ""), results)
    }

    @Test
    fun sanitizeHeightInput_keepsAtMostThreeDigits() {
        val result = DistanceText.sanitizeHeightInput("17055")

        assertEquals("170", result)
    }

    @Test
    fun parseHeightInput_emptyOrNonNumericIsNull() {
        val results = listOf("", "abc", "  ").map(DistanceText::parseHeightInput)

        assertEquals(listOf(null, null, null), results)
    }

    @Test
    fun parseHeightInput_validNumberIsParsed() {
        val results = listOf("175", "100", "250", "17x5").map(DistanceText::parseHeightInput)

        assertEquals(listOf(175, 100, 250, 175), results)
    }

    @Test
    fun parseHeightInput_outOfRangeNumbersAreLeftForTheViewModel() {
        val results = listOf("99", "999", "0", "007").map(DistanceText::parseHeightInput)

        assertEquals(listOf(99, 999, 0, 7), results)
    }
}
