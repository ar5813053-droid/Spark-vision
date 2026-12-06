package com.feathertech.sparkvision.core.pose

import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.PI

/**
 * Pure math helpers for pose (no Android / ARCore dependency).
 *
 * Euler convention (Tait–Bryan intrinsic ZYX / extrinsic XYZ common in graphics):
 * - yaw   = rotation about Y (heading)
 * - pitch = rotation about X (elevation)
 * - roll  = rotation about Z (bank)
 *
 * Quaternion is the authoritative rotation; Euler is diagnostic only.
 * ARCore poses use OpenGL-style right-handed coordinates (+X right, +Y up, -Z forward).
 */
object PoseMath {

    private const val EPSILON = 1e-6f

    /** Normalize [x,y,z,w] in place; returns false if near-zero length. */
    fun normalizeQuaternion(q: FloatArray): Boolean {
        require(q.size >= 4)
        val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (len < EPSILON) return false
        val inv = 1f / len
        q[0] *= inv
        q[1] *= inv
        q[2] *= inv
        q[3] *= inv
        return true
    }

    fun copyNormalized(qx: Float, qy: Float, qz: Float, qw: Float): FloatArray? {
        val q = floatArrayOf(qx, qy, qz, qw)
        return if (normalizeQuaternion(q)) q else null
    }

    /**
     * Quaternion (x,y,z,w) → Euler degrees (pitch, yaw, roll) using ZYX intrinsic.
     * Handles gimbal lock near pitch ±90°.
     */
    fun quaternionToEulerDegrees(qx: Float, qy: Float, qz: Float, qw: Float): EulerDegrees {
        val norm = copyNormalized(qx, qy, qz, qw) ?: return EulerDegrees(0f, 0f, 0f)
        val x = norm[0]
        val y = norm[1]
        val z = norm[2]
        val w = norm[3]

        // pitch (x-axis rotation)
        val sinp = 2f * (w * x + y * z)
        val pitchRad = if (abs(sinp) >= 1f) {
            (PI.toFloat() / 2f) * if (sinp > 0) 1f else -1f
        } else {
            asin(sinp)
        }

        // yaw (y-axis) and roll (z-axis)
        val sinyCosy = 2f * (w * y - z * x)
        val cosyCosy = 1f - 2f * (x * x + y * y)
        val yawRad = atan2(sinyCosy, cosyCosy)

        val sinrCosr = 2f * (w * z + x * y)
        val cosrCosr = 1f - 2f * (x * x + z * z)
        val rollRad = atan2(sinrCosr, cosrCosr)

        return EulerDegrees(
            pitchDeg = Math.toDegrees(pitchRad.toDouble()).toFloat(),
            yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat(),
            rollDeg = Math.toDegrees(rollRad.toDouble()).toFloat()
        )
    }

    data class EulerDegrees(val pitchDeg: Float, val yawDeg: Float, val rollDeg: Float)
}
