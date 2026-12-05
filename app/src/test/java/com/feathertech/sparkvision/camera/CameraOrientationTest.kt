package com.feathertech.sparkvision.camera

import android.view.Surface
import com.feathertech.sparkvision.core.camera.CameraOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraOrientationTest {

    @Test
    fun allDisplayRotationsMapToExpectedDegrees() {
        assertEquals(0, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_0))
        assertEquals(90, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_90))
        assertEquals(180, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_180))
        assertEquals(270, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_270))
    }

    @Test
    fun sensorToDisplayRotationBackCameraTypical() {
        // Typical phone: sensor 90°, display ROTATION_90 (landscape) → 0 relative
        assertEquals(0, CameraOrientation.sensorToDisplayRotation(90, Surface.ROTATION_90))
        // Portrait natural display
        assertEquals(90, CameraOrientation.sensorToDisplayRotation(90, Surface.ROTATION_0))
        // Reverse landscape
        assertEquals(180, CameraOrientation.sensorToDisplayRotation(90, Surface.ROTATION_270))
        // Upside-down
        assertEquals(270, CameraOrientation.sensorToDisplayRotation(90, Surface.ROTATION_180))
    }

    @Test
    fun uprightAspectUnchangedWhenRotation0Or180() {
        assertEquals(1280f / 960f, CameraOrientation.uprightAspectRatio(1280, 960, 0), 0.001f)
        assertEquals(1280f / 960f, CameraOrientation.uprightAspectRatio(1280, 960, 180), 0.001f)
    }

    @Test
    fun uprightAspectSwapsWhenRotation90Or270() {
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, 90), 0.001f)
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, 270), 0.001f)
    }

    @Test
    fun coverScaleMatchesAspect() {
        val (sx, sy) = CameraOrientation.coverScale(16f / 9f, 16f / 9f)
        assertEquals(1f, sx, 0.001f)
        assertEquals(1f, sy, 0.001f)
    }

    @Test
    fun coverScaleCropsWiderImage() {
        val (sx, sy) = CameraOrientation.coverScale(16f / 9f, 1f)
        assertTrue(sx > 1f)
        assertEquals(1f, sy, 0.001f)
    }

    @Test
    fun coverScaleCropsTallerImage() {
        val (sx, sy) = CameraOrientation.coverScale(0.75f, 1.5f)
        assertEquals(1f, sx, 0.001f)
        assertTrue(sy > 1f)
    }

    @Test
    fun fitScaleShrinksWiderImage() {
        val (sx, sy) = CameraOrientation.fitScale(16f / 9f, 1f)
        assertEquals(1f, sx, 0.001f)
        assertTrue(sy < 1f)
    }

    @Test
    fun landscapeLeftAndRightBothValidTargets() {
        val left = Surface.ROTATION_90
        val right = Surface.ROTATION_270
        assertEquals(90, CameraOrientation.displayRotationToDegrees(left))
        assertEquals(270, CameraOrientation.displayRotationToDegrees(right))
    }
}
