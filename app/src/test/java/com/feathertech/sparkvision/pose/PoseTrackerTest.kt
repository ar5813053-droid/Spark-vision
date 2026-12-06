package com.feathertech.sparkvision.pose

import com.feathertech.sparkvision.core.pose.PoseData
import com.feathertech.sparkvision.core.pose.PoseTracker
import com.feathertech.sparkvision.core.pose.TrackingStateLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseTrackerTest {

    private fun validPose(ts: Long = 1000L) = PoseData(
        px = 1f, py = 2f, pz = 3f,
        qx = 0f, qy = 0f, qz = 0f, qw = 1f,
        pitchDeg = 0f, yawDeg = 0f, rollDeg = 0f,
        timestampNs = ts,
        trackingState = TrackingStateLabel.TRACKING,
        failureReason = null,
        isValid = true
    )

    @Test
    fun publishValidThenInvalidClearsValidity() {
        val tracker = PoseTracker()
        tracker.publish(validPose())
        assertTrue(tracker.latest().isValid)
        assertEquals(1f, tracker.latest().px, 0f)
        assertEquals(1000L, tracker.lastValidTimestampNs())

        tracker.publish(
            PoseData.invalid(TrackingStateLabel.PAUSED, "INSUFFICIENT_FEATURES", 2000L)
        )
        assertFalse(tracker.latest().isValid)
        assertEquals(TrackingStateLabel.PAUSED, tracker.latest().trackingState)
        assertEquals(1000L, tracker.lastValidTimestampNs())
    }

    @Test
    fun clearResets() {
        val tracker = PoseTracker()
        tracker.publish(validPose(5L))
        tracker.clear()
        assertFalse(tracker.latest().isValid)
        assertEquals(0L, tracker.lastValidTimestampNs())
        assertEquals(0L, tracker.publishCount)
        assertEquals(-1L, tracker.publishAgeNs())
    }

    @Test
    fun doesNotTreatInvalidAsValidPosition() {
        val tracker = PoseTracker()
        tracker.publish(PoseData.invalid())
        assertFalse(tracker.latest().isValid)
        assertEquals(0f, tracker.latest().px, 0f)
    }

    @Test
    fun publishCountAndAgeMonotonic() {
        val tracker = PoseTracker()
        assertEquals(0L, tracker.publishCount)
        tracker.publish(validPose(1L))
        assertEquals(1L, tracker.publishCount)
        assertTrue(tracker.lastPublishMonoNs > 0L)
        val age = tracker.publishAgeNs()
        assertTrue("age should be >= 0, was $age", age >= 0L)
        Thread.sleep(5)
        val age2 = tracker.publishAgeNs()
        assertTrue(age2 >= age)
        tracker.publish(validPose(2L))
        assertEquals(2L, tracker.publishCount)
        assertTrue(tracker.lastPublishIntervalNs > 0L)
    }
}
