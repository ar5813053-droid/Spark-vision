package com.feathertech.sparkvision.core.camera

import android.view.Surface

/**
 * Helpers for display rotation labels and aspect cover/fit math.
 * Camera orientation itself is owned by CameraX via Preview.targetRotation
 * and SurfaceTexture.getTransformMatrix() — no manual sensor rotation here.
 */
object CameraOrientation {

    fun displayRotationToDegrees(rotation: Int): Int = when (rotation) {
        Surface.ROTATION_0 -> 0
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    /**
     * Aspect of the upright preview after CameraX has applied targetRotation.
     * TransformationInfo.rotationDegrees is relative to the target; for a
     * correctly configured Preview it is typically 0. If non-zero, swap.
     */
    fun uprightAspectRatio(bufferWidth: Int, bufferHeight: Int, transformRotationDegrees: Int): Float {
        if (bufferWidth <= 0 || bufferHeight <= 0) return 1f
        val swapped = (transformRotationDegrees % 180 != 0)
        return if (swapped) {
            bufferHeight.toFloat() / bufferWidth.toFloat()
        } else {
            bufferWidth.toFloat() / bufferHeight.toFloat()
        }
    }

    fun coverScale(imageAspect: Float, viewportAspect: Float): Pair<Float, Float> {
        if (imageAspect <= 0f || viewportAspect <= 0f) return 1f to 1f
        return if (imageAspect > viewportAspect) {
            (imageAspect / viewportAspect) to 1f
        } else {
            1f to (viewportAspect / imageAspect)
        }
    }

    fun fitScale(imageAspect: Float, viewportAspect: Float): Pair<Float, Float> {
        if (imageAspect <= 0f || viewportAspect <= 0f) return 1f to 1f
        return if (imageAspect > viewportAspect) {
            1f to (viewportAspect / imageAspect)
        } else {
            (imageAspect / viewportAspect) to 1f
        }
    }
}
