package com.feathertech.sparkvision.pose

import com.feathertech.sparkvision.core.pose.PoseMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs

/**
 * Tests for ZYX Euler: roll about X, pitch about Y, yaw about Z.
 */
class PoseMathTest {

    private val tol = 1.5f // degrees tolerance for pure-axis cases

    private fun qAxis(axis: Char, degrees: Float): FloatArray {
        val half = Math.toRadians(degrees.toDouble() / 2.0)
        val s = sin(half).toFloat()
        val c = cos(half).toFloat()
        return when (axis) {
            'X' -> floatArrayOf(s, 0f, 0f, c) // roll
            'Y' -> floatArrayOf(0f, s, 0f, c) // pitch
            'Z' -> floatArrayOf(0f, 0f, s, c) // yaw
            else -> error(axis)
        }
    }

    @Test
    fun identityRotation() {
        val e = PoseMath.quaternionToEulerDegrees(0f, 0f, 0f, 1f)
        assertEquals(0f, e.rollDeg, 0.5f)
        assertEquals(0f, e.pitchDeg, 0.5f)
        assertEquals(0f, e.yawDeg, 0.5f)
    }

    @Test
    fun positive90X_roll() {
        val q = qAxis('X', 90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(90f, e.rollDeg, tol)
        assertEquals(0f, e.pitchDeg, tol)
        assertEquals(0f, e.yawDeg, tol)
    }

    @Test
    fun negative90X_roll() {
        val q = qAxis('X', -90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(-90f, e.rollDeg, tol)
        assertEquals(0f, e.pitchDeg, tol)
        assertEquals(0f, e.yawDeg, tol)
    }

    @Test
    fun positive45Y_pitch() {
        // Pure pitch away from singularity (pitch ±90° is gimbal lock for this convention)
        val q = qAxis('Y', 45f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(0f, e.rollDeg, tol)
        assertEquals(45f, e.pitchDeg, tol)
        assertEquals(0f, e.yawDeg, tol)
    }

    @Test
    fun negative45Y_pitch() {
        val q = qAxis('Y', -45f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(0f, e.rollDeg, tol)
        assertEquals(-45f, e.pitchDeg, tol)
        assertEquals(0f, e.yawDeg, tol)
    }

    @Test
    fun positive90Y_pitchSingularity() {
        // At ±90° pitch, roll/yaw are not unique; only pitch must match and stay finite
        val q = qAxis('Y', 90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(90f, e.pitchDeg, tol)
        assertTrue(e.rollDeg.isFinite())
        assertTrue(e.yawDeg.isFinite())
    }

    @Test
    fun negative90Y_pitchSingularity() {
        val q = qAxis('Y', -90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(-90f, e.pitchDeg, tol)
        assertTrue(e.rollDeg.isFinite())
        assertTrue(e.yawDeg.isFinite())
    }

    @Test
    fun positive90Z_yaw() {
        val q = qAxis('Z', 90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(0f, e.rollDeg, tol)
        assertEquals(0f, e.pitchDeg, tol)
        assertEquals(90f, e.yawDeg, tol)
    }

    @Test
    fun negative90Z_yaw() {
        val q = qAxis('Z', -90f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertEquals(0f, e.rollDeg, tol)
        assertEquals(0f, e.pitchDeg, tol)
        assertEquals(-90f, e.yawDeg, tol)
    }

    @Test
    fun combinedYawThenPitch() {
        // Compose: yaw 30° about Z then pitch 20° about Y (intrinsic-ish product)
        val y = qAxis('Z', 30f)
        val p = qAxis('Y', 20f)
        // q = p * y (apply y first, then p) for intrinsic Z then Y partial
        val qx = p[3] * y[0] + p[0] * y[3] + p[1] * y[2] - p[2] * y[1]
        val qy = p[3] * y[1] - p[0] * y[2] + p[1] * y[3] + p[2] * y[0]
        val qz = p[3] * y[2] + p[0] * y[1] - p[1] * y[0] + p[2] * y[3]
        val qw = p[3] * y[3] - p[0] * y[0] - p[1] * y[1] - p[2] * y[2]
        val e = PoseMath.quaternionToEulerDegrees(qx, qy, qz, qw)
        assertEquals(20f, e.pitchDeg, 3f)
        assertEquals(30f, e.yawDeg, 3f)
    }

    @Test
    fun nearGimbalLockPitch90() {
        val q = qAxis('Y', 89.5f)
        val e = PoseMath.quaternionToEulerDegrees(q[0], q[1], q[2], q[3])
        assertTrue("pitch near 90, was ${e.pitchDeg}", abs(e.pitchDeg - 89.5f) < 2f)
        // Should not throw / produce NaN
        assertTrue(e.rollDeg.isFinite())
        assertTrue(e.yawDeg.isFinite())
    }

    @Test
    fun zeroQuaternionRejected() {
        assertNull(PoseMath.copyNormalized(0f, 0f, 0f, 0f))
        val e = PoseMath.quaternionToEulerDegrees(0f, 0f, 0f, 0f)
        assertEquals(0f, e.rollDeg, 0f)
        assertEquals(0f, e.pitchDeg, 0f)
        assertEquals(0f, e.yawDeg, 0f)
    }

    @Test
    fun nonUnitQuaternionNormalized() {
        val n = PoseMath.copyNormalized(0f, 0f, 0f, 2f)
        assertNotNull(n)
        assertEquals(1f, n!![3], 1e-5f)
        val e = PoseMath.quaternionToEulerDegrees(0f, 0f, 0f, 2f)
        assertEquals(0f, e.rollDeg, 0.5f)
        assertEquals(0f, e.pitchDeg, 0.5f)
        assertEquals(0f, e.yawDeg, 0.5f)
    }

    @Test
    fun nanInputRejected() {
        assertFalse(PoseMath.isFiniteQuaternion(Float.NaN, 0f, 0f, 1f))
        assertNull(PoseMath.copyNormalized(Float.NaN, 0f, 0f, 1f))
        val e = PoseMath.quaternionToEulerDegrees(Float.NaN, 0f, 0f, 1f)
        assertEquals(0f, e.rollDeg, 0f)
        assertEquals(0f, e.pitchDeg, 0f)
        assertEquals(0f, e.yawDeg, 0f)
    }

    @Test
    fun infinityInputRejected() {
        assertFalse(PoseMath.isFiniteQuaternion(0f, Float.POSITIVE_INFINITY, 0f, 1f))
        assertNull(PoseMath.copyNormalized(0f, 0f, Float.NEGATIVE_INFINITY, 1f))
        val e = PoseMath.quaternionToEulerDegrees(Float.POSITIVE_INFINITY, 0f, 0f, 0f)
        assertEquals(0f, e.rollDeg, 0f)
    }

    @Test
    fun normalizeUnitSucceeds() {
        val q = floatArrayOf(0f, 0f, 0f, 1f)
        assertTrue(PoseMath.normalizeQuaternion(q))
        assertEquals(1f, q[3], 1e-5f)
    }
}
