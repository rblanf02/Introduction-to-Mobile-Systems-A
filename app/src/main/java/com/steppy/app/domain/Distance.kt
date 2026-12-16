package com.steppy.app.domain

import java.util.Locale

/**
 * Distance walked, estimated from the steps. Steppy doesn't ask for the user's height,
 * so it uses the step length of an average adult walking.
 */
object Distance {

    /** Average walking step length of an adult, in metres. */
    const val STEP_LENGTH_METRES: Double = 0.75

    fun kilometres(steps: Int): Double {
        if (steps <= 0) return 0.0
        return steps * STEP_LENGTH_METRES / 1000.0
    }

    /** "3.8 km", always with one decimal and a dot. */
    fun label(steps: Int): String = String.format(Locale.ENGLISH, "%.1f km", kilometres(steps))
}
