package com.feathertech.sparkvision.core.pose

/**
 * Holds the latest pose snapshot published from the ARCore GL update path.
 * Thread-safe read; write from GL thread only.
 *
 * Does not invent poses: invalid / paused frames clear [isValid].
 */
class PoseTracker {

    @Volatile
    private var latest: PoseData = PoseData.invalid()

    @Volatile
    private var lastValidTimestampNs: Long = 0L

    fun publish(pose: PoseData) {
        latest = pose
        if (pose.isValid) {
            lastValidTimestampNs = pose.timestampNs
        }
    }

    fun latest(): PoseData = latest

    fun lastValidTimestampNs(): Long = lastValidTimestampNs

    /**
     * Age of the latest snapshot relative to [nowNs] (System.nanoTime or frame time).
     * Uses pose timestamp when available; 0 if unknown.
     */
    fun ageNs(nowNs: Long, pose: PoseData = latest): Long {
        if (pose.timestampNs <= 0L) return -1L
        // ARCore timestamps are boot-time nanos; comparable within session
        return (nowNs - pose.timestampNs).coerceAtLeast(0L)
    }

    fun clear() {
        latest = PoseData.invalid()
        lastValidTimestampNs = 0L
    }
}
