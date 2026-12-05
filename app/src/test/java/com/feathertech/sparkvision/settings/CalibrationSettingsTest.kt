package com.feathertech.sparkvision.settings

import com.feathertech.sparkvision.common.model.CalibrationSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationSettingsTest {

    @Test
    fun defaultsAreWithinSafeRanges() {
        val d = CalibrationSettings.DEFAULT
        assertTrue(d.ipdOffset in -0.15f..0.15f)
        assertTrue(d.horizontalAlign in -0.2f..0.2f)
        assertTrue(d.verticalAlign in -0.2f..0.2f)
        assertTrue(d.virtualDistance in 0.5f..10f)
        assertTrue(d.imageScale in 0.7f..1.5f)
    }

    @Test
    fun clampEnforcesLimits() {
        val extreme = CalibrationSettings(
            ipdOffset = 99f,
            horizontalAlign = -99f,
            verticalAlign = 99f,
            virtualDistance = 0.01f,
            imageScale = 5f
        )
        val clamped = CalibrationSettings.clamp(extreme)
        assertEquals(0.15f, clamped.ipdOffset, 0.0001f)
        assertEquals(-0.2f, clamped.horizontalAlign, 0.0001f)
        assertEquals(0.2f, clamped.verticalAlign, 0.0001f)
        assertEquals(0.5f, clamped.virtualDistance, 0.0001f)
        assertEquals(1.5f, clamped.imageScale, 0.0001f)
    }

    @Test
    fun clampPreservesValidValues() {
        val valid = CalibrationSettings(0.05f, -0.1f, 0.1f, 3.5f, 1.1f)
        val clamped = CalibrationSettings.clamp(valid)
        assertEquals(valid, clamped)
    }
}
