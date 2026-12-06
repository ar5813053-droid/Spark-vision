package com.feathertech.sparkvision.arcore

import com.feathertech.sparkvision.core.arcore.CameraPipelineMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CameraPipelineModeTest {
    @Test
    fun modesAreDistinct() {
        assertNotEquals(CameraPipelineMode.CAMERAX, CameraPipelineMode.ARCORE)
    }

    @Test
    fun roundTripName() {
        assertEquals(
            CameraPipelineMode.ARCORE,
            CameraPipelineMode.valueOf(CameraPipelineMode.ARCORE.name)
        )
        assertEquals(
            CameraPipelineMode.CAMERAX,
            CameraPipelineMode.valueOf(CameraPipelineMode.CAMERAX.name)
        )
    }
}
