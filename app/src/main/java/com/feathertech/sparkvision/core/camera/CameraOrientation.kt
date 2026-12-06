package com.feathertech.sparkvision.core.camera

import android.opengl.Matrix
import android.view.Surface

/**
 * Orientation helpers matching normal Android camera preview behavior.
 *
 * Strategy (single path — no double rotation):
 * - CameraX Preview.targetRotation tracks the display rotation.
 * - SurfaceTexture.getTransformMatrix() provides base crop / buffer mapping.
 * - We compose the standard back-camera orientation correction
 *   (sensorOrientation - displayDegrees) around the texture center so the
 *   result matches a normal Camera / PreviewView image.
 *
 * Display-only ST matrix has been insufficient on device (landscape still
 * 90° off with xf=0); the composed correction matches Camera2 TextureView.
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
     * Degrees to rotate the buffer so it is upright for a back-facing camera
     * on the current display. Same formula used by Camera2 / CameraX docs:
     *   (sensorOrientation - displayDegrees + 360) % 360
     */
    fun backCameraOrientationDegrees(sensorOrientation: Int, displayRotation: Int): Int {
        if (sensorOrientation < 0) return 0
        val displayDegrees = displayRotationToDegrees(displayRotation)
        return (sensorOrientation - displayDegrees + 360) % 360
    }

    /**
     * Compose [stMatrix] from SurfaceTexture with a centered 2D rotation of
     * [orientationDegrees]. Result is written to [out] (may be the same array).
     */
    fun composeTextureMatrix(
        stMatrix: FloatArray,
        orientationDegrees: Int,
        out: FloatArray
    ) {
        if (orientationDegrees % 360 == 0) {
            if (out !== stMatrix) {
                System.arraycopy(stMatrix, 0, out, 0, 16)
            }
            return
        }
        val rot = FloatArray(16)
        Matrix.setIdentityM(rot, 0)
        // Rotate about texture center (0.5, 0.5) in UV space
        Matrix.translateM(rot, 0, 0.5f, 0.5f, 0f)
        Matrix.rotateM(rot, 0, orientationDegrees.toFloat(), 0f, 0f, 1f)
        Matrix.translateM(rot, 0, -0.5f, -0.5f, 0f)
        // out = stMatrix * rot  (apply rotation in UV space first, then ST)
        Matrix.multiplyMM(out, 0, stMatrix, 0, rot, 0)
    }

    /**
     * When CameraX reports transform rotationDegrees == 0 but the ST matrix
     * still leaves the image wrong, use the Camera2 TextureView display
     * rotation as a fallback orientation (degrees).
     *
     * Matches Camera2Basic configureTransform:
     *   ROTATION_90  → -90
     *   ROTATION_270 → +90
     *   ROTATION_180 → 180
     *   ROTATION_0   → 0
     */
    fun textureViewStyleDisplayRotation(displayRotation: Int): Int = when (displayRotation) {
        Surface.ROTATION_90 -> -90
        Surface.ROTATION_270 -> 90
        Surface.ROTATION_180 -> 180
        else -> 0
    }

    fun uprightAspectRatio(bufferWidth: Int, bufferHeight: Int, rotationDegrees: Int): Float {
        if (bufferWidth <= 0 || bufferHeight <= 0) return 1f
        val swapped = (Math.floorMod(rotationDegrees, 180) != 0)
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
