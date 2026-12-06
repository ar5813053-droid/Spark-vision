package com.feathertech.sparkvision.core.pose

/**
 * Holds the latest pose snapshot published from the ARCore GL update path.
 * Thread-safe read; write from GL thread only.
 *
 * Latency diagnostics use [System.nanoTime] only (monotonic, same domain for
 * publish → UI). ARCore [PoseData.timestampNs] is a different clock and must
 * not be subtracted from nanoTime without conversion.
 */
class PoseTracker {

    @Volatile
    private var latest: PoseData = PoseData.invalid()

    @Volatile
    private var lastValidTimestampNs: Long = 0L

    /** System.nanoTime() when [publish] last ran (GL thread). */
    @Volatile
    var lastPublishMonoNs: Long = 0L
        private set

    @Volatile
    var publishCount: Long = 0L
        private set

    /** Interval between consecutive publish calls (ns), last sample. */
    @Volatile
    var lastPublishIntervalNs: Long = 0L
        private set

    private var prevPublishMonoNs: Long = 0L

    fun publish(pose: PoseData) {
        val now = System.nanoTime()
        if (prevPublishMonoNs > 0L) {
            lastPublishIntervalNs = now - prevPublishMonoNs
        }
        prevPublishMonoNs = now
        lastPublishMonoNs = now
        publishCount++
        latest = pose
        if (pose.isValid) {
            lastValidTimestampNs = pose.timestampNs
        }
    }

    fun latest(): PoseData = latest

    fun lastValidTimestampNs(): Long = lastValidTimestampNs

    /**
     * Age of the published snapshot relative to [nowMonoNs] (System.nanoTime).
     * This is publish→consumer latency on the same monotonic clock, not ARCore
     * camera exposure age.
     */
    fun publishAgeNs(nowMonoNs: Long = System.nanoTime()): Long {
        val pub = lastPublishMonoNs
        if (pub <= 0L) return -1L
        return (nowMonoNs - pub).coerceAtLeast(0L)
    }

    fun clear() {
        latest = PoseData.invalid()
        lastValidTimestampNs = 0L
        lastPublishMonoNs = 0L
        publishCount = 0L
        lastPublishIntervalNs = 0L
        prevPublishMonoNs = 0L
    }
}
