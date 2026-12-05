package com.feathertech.sparkvision.common.model

/**
 * Persistent calibration values for stereo display and virtual object placement.
 * All offsets are in normalized screen units or degrees as documented.
 */
data class CalibrationSettings(
    /** Inter-pupillary distance software offset. Range: -0.15 .. 0.15 (fraction of half-width). */
    val ipdOffset: Float = 0.0f,
    /** Horizontal shift applied to left eye (positive = right). Range: -0.2 .. 0.2 */
    val horizontalAlign: Float = 0.0f,
    /** Vertical shift for both eyes. Range: -0.2 .. 0.2 */
    val verticalAlign: Float = 0.0f,
    /** Virtual object distance in meters (affects projection). Range: 0.5 .. 10.0 */
    val virtualDistance: Float = 2.0f,
    /** Camera image scale factor. Range: 0.7 .. 1.5 */
    val imageScale: Float = 1.0f
) {
    companion object {
        val DEFAULT = CalibrationSettings()

        fun clamp(settings: CalibrationSettings): CalibrationSettings = settings.copy(
            ipdOffset = settings.ipdOffset.coerceIn(-0.15f, 0.15f),
            horizontalAlign = settings.horizontalAlign.coerceIn(-0.2f, 0.2f),
            verticalAlign = settings.verticalAlign.coerceIn(-0.2f, 0.2f),
            virtualDistance = settings.virtualDistance.coerceIn(0.5f, 10.0f),
            imageScale = settings.imageScale.coerceIn(0.7f, 1.5f)
        )
    }
}
