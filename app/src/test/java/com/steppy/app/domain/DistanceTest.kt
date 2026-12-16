package com.steppy.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTest {

    @Test
    fun noSteps_isZero() {
        assertEquals(0.0, Distance.kilometres(0), 0.0)
        assertEquals(0.0, Distance.kilometres(-50), 0.0)
        assertEquals("0.0 km", Distance.label(0))
    }

    @Test
    fun tenThousandSteps_isAboutSevenAndAHalfKilometres() {
        assertEquals(7.5, Distance.kilometres(10000), 0.001)
        assertEquals("7.5 km", Distance.label(10000))
    }

    @Test
    fun label_roundsToOneDecimal() {
        // 5123 steps * 0.75 m = 3842.25 m
        assertEquals("3.8 km", Distance.label(5123))
    }
}
