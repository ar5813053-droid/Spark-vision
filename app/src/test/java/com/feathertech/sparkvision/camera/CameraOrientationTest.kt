package com.feathertech.sparkvision.camera

import android.opengl.Matrix
import android.view.Surface
import com.feathertech.sparkvision.core.camera.CameraOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
        // Portrait: no extra GL rotation
        assertEquals(0, -CameraOrientation.displayRotationToDegrees(Surface.ROTATION_0))
        // Landscape left/right: ±90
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
    fun composeTextureMatrixIdentityWhenNoRotation() {
        val st = FloatArray(16)
        Matrix.setIdentityM(st, 0)
        val out = FloatArray(16)
        CameraOrientation.composeTextureMatrix(st, 0, out)
        assertEquals(1f, out[0], 0.001f)
        assertEquals(1f, out[5], 0.001f)
        assertEquals(1f, out[10], 0.001f)
        assertEquals(1f, out[15], 0.001f)
    }

    @Test
    fun composeTextureMatrixRotates90() {
        val st = FloatArray(16)
        Matrix.setIdentityM(st, 0)
        val out = FloatArray(16)
        CameraOrientation.composeTextureMatrix(st, 90, out)
        // Not identity
        assertTrue(kotlin.math.abs(out[0] - 1f) > 0.01f || kotlin.math.abs(out[1]) > 0.01f)
    }

    @Test
    fun uprightAspectSwapsOn90() {
        assertEquals(1280f / 960f, CameraOrientation.uprightAspectRatio(1280, 960, 0), 0.001f)
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, 90), 0.001f)
        assertEquals(960f / 1280f, CameraOrientation.uprightAspectRatio(1280, 960, -90), 0.001f)
    }

    @Test
    fun coverScale() {
        val (a, b) = CameraOrientation.coverScale(1f, 1f)
        assertEquals(1f, a, 0.001f)
        assertEquals(1f, b, 0.001f)
        val (c, d) = CameraOrientation.coverScale(2f, 1f)
        assertTrue(c > 1f)
        assertEquals(1f, d, 0.001f)
    }
}
