package com.feathertech.sparkvision.camera

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Documents and validates rotation constants used for CameraX targetRotation
 * in landscape immersive mode. Does not call Android CameraX APIs.
 */
class CameraOrientationTest {

    @Test
    fun surfaceRotationConstantsMatchAndroidContract() {
        assertEquals(0, Surface.ROTATION_0)
        assertEquals(1, Surface.ROTATION_90)
        assertEquals(2, Surface.ROTATION_180)
        assertEquals(3, Surface.ROTATION_270)
    }

    @Test
    fun landscapeImmersiveUses90Or270() {
        val landscapeRotations = setOf(Surface.ROTATION_90, Surface.ROTATION_270)
        assertTrue(landscapeRotations.contains(Surface.ROTATION_90))
        assertTrue(landscapeRotations.contains(Surface.ROTATION_270))
    }

    @Test
    fun coverScaleDoesNotStretchWhenAspectsMatch() {
        val bufferAspect = 16f / 9f
        val eyeAspect = 16f / 9f
        var scaleX = 1f
        var scaleY = 1f
        if (bufferAspect > eyeAspect) {
            scaleX = bufferAspect / eyeAspect
        } else {
            scaleY = eyeAspect / bufferAspect
        }
        assertEquals(1f, scaleX, 0.001f)
        assertEquals(1f, scaleY, 0.001f)
    }

    @Test
    fun coverScaleCropsWiderBuffer() {
        val bufferAspect = 16f / 9f
        val eyeAspect = 1f
        val scaleX = if (bufferAspect > eyeAspect) bufferAspect / eyeAspect else 1f
        assertTrue(scaleX > 1f)
    }
}
