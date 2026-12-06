package com.feathertech.sparkvision.pose

import com.feathertech.sparkvision.core.pose.PoseMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PoseMathTest {

    @Test
    fun identityQuaternionGivesNearZeroEuler() {
        val e = PoseMath.quaternionToEulerDegrees(0f, 0f, 0f, 1f)
        assertEquals(0f, e.pitchDeg, 0.5f)
        assertEquals(0f, e.yawDeg, 0.5f)
        assertEquals(0f, e.rollDeg, 0.5f)
    }

    @Test
    fun normalizeRejectsZeroQuaternion() {
        assertNull(PoseMath.copyNormalized(0f, 0f, 0f, 0f))
        val q = floatArrayOf(0f, 0f, 0f, 0f)
        assertFalse(PoseMath.normalizeQuaternion(q))
    }

    @Test
    fun normalizeUnitQuaternion() {
        val q = floatArrayOf(0f, 0f, 0f, 1f)
        assertTrue(PoseMath.normalizeQuaternion(q))
        assertEquals(1f, q[3], 1e-5f)
    }

    @Test
    fun normalizeScalesNonUnit() {
        val n = PoseMath.copyNormalized(0f, 0f, 0f, 2f)
        assertNotNull(n)
        assertEquals(1f, n!![3], 1e-5f)
    }

    @Test
    fun yaw90AboutY() {
        // Rotation of 90° about Y: q = (0, sin45, 0, cos45)
        val s = kotlin.math.sin(Math.PI / 4).toFloat()
        val c = kotlin.math.cos(Math.PI / 4).toFloat()
        val e = PoseMath.quaternionToEulerDegrees(0f, s, 0f, c)
        assertTrue("yaw should be near ±90, was ${e.yawDeg}", abs(abs(e.yawDeg) - 90f) < 2f)
    }
}
