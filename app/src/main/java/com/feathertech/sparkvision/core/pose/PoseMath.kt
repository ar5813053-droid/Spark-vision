package com.feathertech.sparkvision.core.pose

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Pure math helpers for pose (no Android / ARCore dependency).
 *
 * ## Euler convention (Tait–Bryan, intrinsic ZYX = extrinsic XYZ)
 *
 * Applied in order: yaw (Z) → pitch (Y) → roll (X).
 *
 * | Angle | Axis | Meaning (body / camera frame) |
 * |-------|------|--------------------------------|
 * | roll  | **X** | bank |
 * | pitch | **Y** | elevation |
 * | yaw   | **Z** | heading |
 *
 * Conversion from unit quaternion **(x, y, z, w)**:
 * ```
 * roll  = atan2( 2(w·x + y·z), 1 − 2(x² + y²) )
 * pitch = asin(  clamp( 2(w·y − z·x), −1, 1 ) )
 * yaw   = atan2( 2(w·z + x·y), 1 − 2(y² + z²) )
 * ```
 *
 * Quaternion is the authoritative rotation; Euler angles are diagnostic only
 * and singular near pitch = ±90° (gimbal lock).
 *
 * ARCore display-oriented poses use OpenGL right-handed axes
 * (+X right, +Y up, −Z forward). This helper does not reinterpret axes.
 */
object PoseMath {

    private const val EPSILON = 1e-6f

    data class EulerDegrees(
        /** Degrees about X (roll). */
        val rollDeg: Float,
        /** Degrees about Y (pitch). */
        val pitchDeg: Float,
        /** Degrees about Z (yaw). */
        val yawDeg: Float
    )

    /** True if any component is NaN or infinite. */
    fun isFiniteQuaternion(qx: Float, qy: Float, qz: Float, qw: Float): Boolean =
        qx.isFinite() && qy.isFinite() && qz.isFinite() && qw.isFinite()

    /**
     * Normalize [x,y,z,w] in place.
     * @return false if non-finite or near-zero length.
     */
    fun normalizeQuaternion(q: FloatArray): Boolean {
        require(q.size >= 4)
        if (!isFiniteQuaternion(q[0], q[1], q[2], q[3])) return false
        val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (len < EPSILON) return false
        val inv = 1f / len
        q[0] *= inv
        q[1] *= inv
        q[2] *= inv
        q[3] *= inv
        return true
    }

    /** Returns a new normalized (x,y,z,w) or null if invalid. */
    fun copyNormalized(qx: Float, qy: Float, qz: Float, qw: Float): FloatArray? {
        if (!isFiniteQuaternion(qx, qy, qz, qw)) return null
        val q = floatArrayOf(qx, qy, qz, qw)
        return if (normalizeQuaternion(q)) q else null
    }

    private fun clampAsinArg(v: Float): Float = when {
        v > 1f -> 1f
        v < -1f -> -1f
        else -> v
    }

    /**
     * Quaternion (x,y,z,w) → Euler degrees with roll about X, pitch about Y, yaw about Z.
     *
     * Non-finite or near-zero quaternions yield (0,0,0).
     * Near pitch ±90°, roll/yaw are still computed but are not unique (gimbal lock).
     */
    fun quaternionToEulerDegrees(qx: Float, qy: Float, qz: Float, qw: Float): EulerDegrees {
        val norm = copyNormalized(qx, qy, qz, qw) ?: return EulerDegrees(0f, 0f, 0f)
        val x = norm[0]
        val y = norm[1]
        val z = norm[2]
        val w = norm[3]

        // roll (X)
        val sinrCosp = 2f * (w * x + y * z)
        val cosrCosp = 1f - 2f * (x * x + y * y)
        val rollRad = atan2(sinrCosp, cosrCosp)

        // pitch (Y) — clamp for numerical safety
        val sinp = clampAsinArg(2f * (w * y - z * x))
        val pitchRad = asin(sinp)

        // yaw (Z)
        val sinyCosp = 2f * (w * z + x * y)
        val cosyCosp = 1f - 2f * (y * y + z * z)
        val yawRad = atan2(sinyCosp, cosyCosp)

        return EulerDegrees(
            rollDeg = Math.toDegrees(rollRad.toDouble()).toFloat(),
            pitchDeg = Math.toDegrees(pitchRad.toDouble()).toFloat(),
            yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
        )
    }
}
