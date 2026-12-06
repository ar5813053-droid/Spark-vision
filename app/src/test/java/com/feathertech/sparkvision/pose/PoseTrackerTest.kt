package com.feathertech.sparkvision.pose

import com.feathertech.sparkvision.core.pose.PoseData
import com.feathertech.sparkvision.core.pose.PoseTracker
import com.feathertech.sparkvision.core.pose.TrackingStateLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseTrackerTest {

    @Test
    fun publishValidThenInvalidClearsValidity() {
        val tracker = PoseTracker()
        val valid = PoseData(
            px = 1f, py = 2f, pz = 3f,
            qx = 0f, qy = 0f, qz = 0f, qw = 1f,
            pitchDeg = 0f, yawDeg = 0f, rollDeg = 0f,
            timestampNs = 1000L,
            trackingState = TrackingStateLabel.TRACKING,
            failureReason = null,
            isValid = true
        )
        tracker.publish(valid)
        assertTrue(tracker.latest().isValid)
        assertEquals(1f, tracker.latest().px, 0f)
        assertEquals(1000L, tracker.lastValidTimestampNs())

        tracker.publish(
            PoseData.invalid(TrackingStateLabel.PAUSED, "INSUFFICIENT_FEATURES", 2000L)
        )
        assertFalse(tracker.latest().isValid)
        assertEquals(TrackingStateLabel.PAUSED, tracker.latest().trackingState)
        // last valid timestamp retained for diagnostics
        assertEquals(1000L, tracker.lastValidTimestampNs())
    }

    @Test
    fun clearResets() {
        val tracker = PoseTracker()
        tracker.publish(
            PoseData(
                0.5f, 0f, -1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 5L,
                TrackingStateLabel.TRACKING, null, true
            )
        )
        tracker.clear()
        assertFalse(tracker.latest().isValid)
        assertEquals(0L, tracker.lastValidTimestampNs())
    }

    @Test
    fun doesNotTreatInvalidAsValidPosition() {
        val tracker = PoseTracker()
        tracker.publish(PoseData.invalid())
        val p = tracker.latest()
        assertFalse(p.isValid)
        assertEquals(0f, p.px, 0f)
    }
}
