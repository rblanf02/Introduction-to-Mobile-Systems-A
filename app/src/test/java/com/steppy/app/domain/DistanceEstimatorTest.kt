package com.steppy.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceEstimatorTest {

    private val delta = 1e-9

    @Test
    fun withoutHeight_usesTheDefaultStride() {
        val km = DistanceEstimator.distanceKm(steps = 10_000, heightCm = null)

        assertEquals(7.5, km, delta)
    }

    @Test
    fun withHeight_usesStrideOfFourHundredFifteenThousandthsOfHeight() {
        val km = DistanceEstimator.distanceKm(steps = 10_000, heightCm = 175)

        assertEquals(7.2625, km, delta)
    }

    @Test
    fun strideMetres_followsTheHeightOrTheDefault() {
        val strides = listOf(null, 100, 175, 250).map { DistanceEstimator.strideMetres(it) }

        assertEquals(listOf(0.75, 0.415, 0.72625, 1.0375), strides)
    }

    @Test
    fun zeroSteps_giveZeroDistance() {
        val km = DistanceEstimator.distanceKm(steps = 0, heightCm = 180)

        assertEquals(0.0, km, delta)
    }

    @Test
    fun negativeSteps_giveZeroDistance() {
        val km = DistanceEstimator.distanceKm(steps = -500, heightCm = null)

        assertEquals(0.0, km, delta)
    }

    @Test
    fun heightBounds_areOneHundredToTwoHundredFiftyInclusive() {
        val results = listOf(99, 100, 250, 251).map { DistanceEstimator.isValidHeight(it) }

        assertEquals(listOf(false, true, true, false), results)
    }

    @Test
    fun noHeight_isValid() {
        assertTrue(DistanceEstimator.isValidHeight(null))
    }

    @Test
    fun zeroAndNegativeHeights_areNotValid() {
        assertFalse(DistanceEstimator.isValidHeight(0))
        assertFalse(DistanceEstimator.isValidHeight(-170))
    }

    @Test
    fun outOfRangeHeight_fallsBackToTheDefaultStride() {
        val km = DistanceEstimator.distanceKm(steps = 1000, heightCm = 50)

        assertEquals(0.75, km, delta)
    }
}
