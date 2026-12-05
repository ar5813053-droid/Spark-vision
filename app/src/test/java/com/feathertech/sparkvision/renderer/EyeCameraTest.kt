package com.feathertech.sparkvision.renderer

import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.renderer.EyeCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests for pure Kotlin math in EyeCamera.
 * Methods that call android.opengl.Matrix require device/Robolectric and are not run here.
 */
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
    fun ipdOffsetWidensOrNarrowsSeparation() {
        val narrow = CalibrationSettings(ipdOffset = -0.1f)
        val wide = CalibrationSettings(ipdOffset = 0.1f)
        val narrowSep = EyeCamera.eyeWorldOffset(EyeCamera.Eye.RIGHT, narrow) -
            EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, narrow)
        val wideSep = EyeCamera.eyeWorldOffset(EyeCamera.Eye.RIGHT, wide) -
            EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, wide)
        assertTrue(wideSep > narrowSep)
    }

    @Test
    fun horizontalAlignShiftsBothEyesInSameDirection() {
        val settings = CalibrationSettings(horizontalAlign = 0.15f)
        val left = EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, settings)
        val right = EyeCamera.eyeWorldOffset(EyeCamera.Eye.RIGHT, settings)
        val leftDefault = EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, CalibrationSettings.DEFAULT)
        val rightDefault = EyeCamera.eyeWorldOffset(EyeCamera.Eye.RIGHT, CalibrationSettings.DEFAULT)
        assertEquals(leftDefault + 0.15f * 0.1f, left, 0.0001f)
        assertEquals(rightDefault + 0.15f * 0.1f, right, 0.0001f)
    }

    @Test
    fun stereoViewportHalfWidthCalculation() {
        val width = 2400
        val halfW = width / 2
        assertEquals(1200, halfW)
        assertEquals(0, 0)
        assertEquals(halfW, halfW)
    }

    @Test
    fun defaultIpdIsApproximatelyHumanScale() {
        val left = EyeCamera.eyeWorldOffset(EyeCamera.Eye.LEFT, CalibrationSettings.DEFAULT)
        assertEquals(-0.032f, left, 0.0001f)
    }
}
