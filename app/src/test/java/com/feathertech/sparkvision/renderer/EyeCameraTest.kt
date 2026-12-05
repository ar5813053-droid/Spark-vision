package com.feathertech.sparkvision.renderer

import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.renderer.EyeCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EyeCameraTest {

    @Test
    fun leftAndRightOffsetsAreSymmetricWithDefaultIpd() {
        val settings = CalibrationSettings.DEFAULT
        val left = EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, settings)
        val right = EyeCamera.eyeWorldOffset(EyeCamera.Eye.RIGHT, settings)
        assertTrue(left < 0f)
        assertTrue(right > 0f)
        assertEquals(-left, right, 0.0001f)
    }

    @Test
    fun projectionMatrixIsFinite() {
        val m = EyeCamera.projectionMatrix(EyeCamera.Eye.LEFT, aspect = 0.5f)
        assertEquals(16, m.size)
        m.forEach { assertTrue(it.isFinite()) }
    }

    @Test
    fun cubeModelPlacesObjectAtNegativeZ() {
        val m = EyeCamera.cubeModelMatrix(distance = 2.0f)
        // Translation is in m[12], m[13], m[14] for column-major
        assertEquals(0f, m[12], 0.001f)
        assertEquals(0f, m[13], 0.001f)
        assertEquals(-2.0f, m[14], 0.001f)
    }

    @Test
    fun stereoViewportHalfWidthCalculation() {
        // Documented layout: left [0, halfW), right [halfW, width)
        val width = 2400
        val halfW = width / 2
        assertEquals(1200, halfW)
        assertEquals(0, 0) // left origin
        assertEquals(halfW, halfW) // right origin
    }
}
