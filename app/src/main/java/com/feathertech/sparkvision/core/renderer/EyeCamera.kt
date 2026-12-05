package com.feathertech.sparkvision.core.renderer

import android.opengl.Matrix
import com.feathertech.sparkvision.common.model.CalibrationSettings

/**
 * Per-eye projection and view helpers for stereo rendering.
 * Phase 1 uses a simple asymmetric frustum offset by IPD.
 */
object EyeCamera {

    enum class Eye { LEFT, RIGHT }

    /**
     * Builds a perspective projection matrix for the given eye.
     * @param distance Virtual object distance (affects near/far balance slightly)
     * @param ipdOffset Software IPD offset in normalized units
     * @param aspect Viewport aspect ratio (width/height of one eye)
     */
    fun projectionMatrix(
        eye: Eye,
        aspect: Float,
        fovYDegrees: Float = 60f,
        near: Float = 0.1f,
        far: Float = 100f,
        ipdOffset: Float = 0f,
        settings: CalibrationSettings = CalibrationSettings.DEFAULT
    ): FloatArray {
        val out = FloatArray(16)
        // Simple perspective; horizontal shift applied in view matrix for Phase 1
        Matrix.perspectiveM(out, 0, fovYDegrees, aspect, near, far)
        return out
    }

    /**
     * View matrix: head orientation * eye offset.
     * @param headRotation 4x4 rotation matrix from OrientationTracker
     * @param eyeOffsetX Positive for right eye, negative for left (world units)
     */
    fun viewMatrix(
        headRotation: FloatArray,
        eyeOffsetX: Float,
        verticalOffset: Float = 0f
    ): FloatArray {
        val eyeTranslate = FloatArray(16)
        Matrix.setIdentityM(eyeTranslate, 0)
        Matrix.translateM(eyeTranslate, 0, -eyeOffsetX, -verticalOffset, 0f)

        val out = FloatArray(16)
        // view = eyeTranslate * headRotation^T  (inverse of head pose for camera)
        // For a pure rotation matrix, inverse = transpose
        val headInv = FloatArray(16)
        Matrix.transposeM(headInv, 0, headRotation, 0)
        Matrix.multiplyMM(out, 0, eyeTranslate, 0, headInv, 0)
        return out
    }

    /**
     * Model matrix placing the virtual cube at [distance] meters in front of the user.
     */
    fun cubeModelMatrix(distance: Float, scale: Float = 0.25f): FloatArray {
        val out = FloatArray(16)
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, 0f, 0f, -distance)
        Matrix.scaleM(out, 0, scale, scale, scale)
        return out
    }

    /**
     * Computes eye horizontal offset in world units from calibration.
     * Base IPD ~0.064 m; software offset modulates it.
     */
    fun eyeWorldOffset(eye: Eye, settings: CalibrationSettings): Float {
        val baseIpd = 0.064f
        val effective = baseIpd * (1f + settings.ipdOffset * 2f)
        return when (eye) {
            Eye.LEFT -> -effective / 2f + settings.horizontalAlign * 0.1f
            Eye.RIGHT -> effective / 2f + settings.horizontalAlign * 0.1f
        }
    }
}
