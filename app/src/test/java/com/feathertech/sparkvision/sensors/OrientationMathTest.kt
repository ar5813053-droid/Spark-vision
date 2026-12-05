package com.feathertech.sparkvision.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class OrientationMathTest {

    @Test
    fun identityQuaternionHasUnitLength() {
        val q = floatArrayOf(0f, 0f, 0f, 1f)
        val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        assertEquals(1.0f, len, 1e-6f)
    }

    @Test
    fun normalizedQuaternionRemainsUnit() {
        var q = floatArrayOf(1f, 2f, 3f, 4f)
        val n = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        q = floatArrayOf(q[0] / n, q[1] / n, q[2] / n, q[3] / n)
        val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        assertEquals(1.0f, len, 1e-5f)
    }

    @Test
    fun rotationMatrixIdentityHasOnesOnDiagonal() {
        val m = FloatArray(16)
        m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
        assertEquals(1f, m[0], 0f)
        assertEquals(1f, m[5], 0f)
        assertEquals(1f, m[10], 0f)
        assertEquals(1f, m[15], 0f)
        // Off-diagonals of pure identity rotation part should be 0
        assertEquals(0f, m[1], 0f)
        assertEquals(0f, m[4], 0f)
    }
}
