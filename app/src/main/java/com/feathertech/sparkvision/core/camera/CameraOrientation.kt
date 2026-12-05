package com.feathertech.sparkvision.core.camera

import android.view.Surface

/**
 * Pure helpers for mapping display rotation, sensor orientation, and aspect
 * after CameraX + SurfaceTexture transform. Safe for JVM unit tests.
 */
object CameraOrientation {

    /** Surface.ROTATION_* → degrees clockwise from natural orientation. */
    fun displayRotationToDegrees(rotation: Int): Int = when (rotation) {
        Surface.ROTATION_0 -> 0
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    /**
     * Relative rotation from camera sensor to the current display, in degrees.
     * Matches CameraX / Camera2 convention:
     *   (sensorOrientation - displayDegrees + 360) % 360
     * for a back-facing camera when computing JPEG orientation; for preview
     * targetRotation we pass the display rotation directly to CameraX.
     */
    fun sensorToDisplayRotation(sensorOrientation: Int, displayRotation: Int): Int {
        val displayDegrees = displayRotationToDegrees(displayRotation)
        return (sensorOrientation - displayDegrees + 360) % 360
    }

    /**
     * Aspect ratio (width/height) of the upright image after applying a
     * rotation of [rotationDegrees] to a buffer of [bufferWidth] x [bufferHeight].
     */
    fun uprightAspectRatio(
        bufferWidth: Int,
        bufferHeight: Int,
        rotationDegrees: Int
    ): Float {
        if (bufferWidth <= 0 || bufferHeight <= 0) return 1f
        val swapped = (rotationDegrees % 180 != 0)
        return if (swapped) {
            bufferHeight.toFloat() / bufferWidth.toFloat()
        } else {
            bufferWidth.toFloat() / bufferHeight.toFloat()
        }
    }

    /**
     * Center-crop (cover) scale factors for drawing an image of [imageAspect]
     * into a viewport of [viewportAspect]. Returns Pair(scaleX, scaleY) applied
     * to an NDC full-screen quad.
     */
    fun coverScale(imageAspect: Float, viewportAspect: Float): Pair<Float, Float> {
        if (imageAspect <= 0f || viewportAspect <= 0f) return 1f to 1f
        return if (imageAspect > viewportAspect) {
            // Image wider than viewport → crop sides
            (imageAspect / viewportAspect) to 1f
        } else {
            // Image taller than viewport → crop top/bottom
            1f to (viewportAspect / imageAspect)
        }
    }

    /** Fit (letterbox) scale factors — image fully visible, possible bars. */
    fun fitScale(imageAspect: Float, viewportAspect: Float): Pair<Float, Float> {
        if (imageAspect <= 0f || viewportAspect <= 0f) return 1f to 1f
        return if (imageAspect > viewportAspect) {
            1f to (viewportAspect / imageAspect)
        } else {
            (imageAspect / viewportAspect) to 1f
        }
    }
}
