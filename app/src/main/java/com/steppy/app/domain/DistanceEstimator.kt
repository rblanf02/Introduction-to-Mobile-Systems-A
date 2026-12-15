package com.steppy.app.domain

/**
 * Estimated walking distance, `steps × stride` (PROJECT_PLAN §5 "Estimated distance").
 *
 * It is an estimate for motivation, not a measurement: the stride comes from the optional
 * height, or a typical adult stride when no height is set.
 */
object DistanceEstimator {

    /** Stride used when the user hasn't set a height. */
    const val DEFAULT_STRIDE_METRES = 0.75

    /** Walking stride as a fraction of height. */
    const val STRIDE_PER_HEIGHT = 0.415

    /** Heights outside this range are refused (input and backup files). */
    const val MIN_HEIGHT_CM = 100
    const val MAX_HEIGHT_CM = 250

    private const val CM_PER_METRE = 100.0
    private const val METRES_PER_KM = 1000.0

    /** True when [heightCm] can be stored; null (no height) is always valid. */
    fun isValidHeight(heightCm: Int?): Boolean =
        heightCm == null || heightCm in MIN_HEIGHT_CM..MAX_HEIGHT_CM

    /**
     * One step's length in metres: `0.415 × height`, or [DEFAULT_STRIDE_METRES] when
     * [heightCm] is null or outside the valid range.
     */
    fun strideMetres(heightCm: Int?): Double =
        if (heightCm != null && isValidHeight(heightCm)) {
            STRIDE_PER_HEIGHT * heightCm / CM_PER_METRE
        } else {
            DEFAULT_STRIDE_METRES
        }

    /** Estimated distance of [steps] in kilometres; negative steps count as 0. */
    fun distanceKm(steps: Int, heightCm: Int?): Double =
        steps.coerceAtLeast(0) * strideMetres(heightCm) / METRES_PER_KM
}
