package com.feathertech.sparkvision.camera

import android.view.Surface
import com.feathertech.sparkvision.core.camera.CameraOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests for pure orientation math.
 * Does not call android.opengl.Matrix (unavailable on the unit-test JVM).
 */
class CameraOrientationTest {

    @Test
    fun displayRotationDegrees() {
        assertEquals(0, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_0))
        assertEquals(90, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_90))
        assertEquals(180, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_180))
        assertEquals(270, CameraOrientation.displayRotationToDegrees(Surface.ROTATION_270))
    }

    @Test
    fun glOrientationIsNegativeDisplayDegrees() {
        assertEquals(0, -CameraOrientation.displayRotationToDegrees(Surface.ROTATION_0))
        assertEquals(-90, -CameraOrientation.displayRotationToDegrees(Surface.ROTATION_90))
        assertEquals(-270, -CameraOrientation.displayRotationToDegrees(Surface.ROTATION_270))
        assertEquals(-180, -CameraOrientation.displayRotationToDegrees(Surface.ROTATION_180))
    }

    @Test
    fun backCameraOrientationPortraitAndLandscape() {
        assertEquals(90, CameraOrientation.backCameraOrientationDegrees(90, Surface.ROTATION_0))
        assertEquals(0, CameraOrientation.backCameraOrientationDegrees(90, Surface.ROTATION_90))
        assertEquals(180, CameraOrientation.backCameraOrientationDegrees(90, Surface.ROTATION_270))
        assertEquals(270, CameraOrientation.backCameraOrientationDegrees(90, Surface.ROTATION_180))
    }

    @Test
    fun textureViewStyleMatchesCamera2Basic() {
        assertEquals(0, CameraOrientation.textureViewStyleDisplayRotation(Surface.ROTATION_0))
        assertEquals(-90, CameraOrientation.textureViewStyleDisplayRotation(Surface.ROTATION_90))
        assertEquals(90, CameraOrientation.textureViewStyleDisplayRotation(Surface.ROTATION_270))
        assertEquals(180, CameraOrientation.textureViewStyleDisplayRotation(Surface.ROTATION_180))
    }

    @Test
    fun uprightAspectSwapsOn90() {
        assertEquals(1280f / 960f, CameraOrientation.uprightAspectRatio(1280, 960, 0), 0.001f)
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, 90), 0.001f)
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, -90), 0.001f)
        assertEquals(1280f / 960f, CameraOrientation.uprightAspectRatio(1280, 960, 180), 0.001f)
    }

    @Test
    fun coverScale() {
        val (a, b) = CameraOrientation.coverScale(1f, 1f)
        assertEquals(1f, a, 0.001f)
        assertEquals(1f, b, 0.001f)
        val (c, d) = CameraOrientation.coverScale(2f, 1f)
        assertTrue(c > 1f)
        assertEquals(1f, d, 0.001f)
        val (e, f) = CameraOrientation.coverScale(0.5f, 1f)
        assertEquals(1f, e, 0.001f)
        assertTrue(f > 1f)
    }

    @Test
    fun fitScale() {
        val (sx, sy) = CameraOrientation.fitScale(2f, 1f)
        assertEquals(1f, sx, 0.001f)
        assertTrue(sy < 1f)
    }

    @Test
    fun portraitLandscapeAndUpsideDownCovered() {
        val rotations = listOf(
            Surface.ROTATION_0,
            Surface.ROTATION_90,
            Surface.ROTATION_180,
            Surface.ROTATION_270
        )
        rotations.forEach { r ->
            val deg = CameraOrientation.displayRotationToDegrees(r)
            assertTrue(deg in listOf(0, 90, 180, 270))
            val gl = -deg
            assertEquals(gl, -CameraOrientation.displayRotationToDegrees(r))
        }
    }
}
