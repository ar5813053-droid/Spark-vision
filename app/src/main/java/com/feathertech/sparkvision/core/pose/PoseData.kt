package com.feathertech.sparkvision.core.pose

/**
 * Immutable 6DoF pose snapshot from ARCore (or empty invalid).
 *
 * Position: meters in ARCore world space.
 * Rotation: quaternion is authoritative; Euler is for diagnostics only.
 *
 * ARCore OpenGL convention: +X right, +Y up, −Z look direction (display-oriented pose).
 */
data class PoseData(
    val px: Float,
    val py: Float,
    val pz: Float,
    val qx: Float,
    val qy: Float,
    val qz: Float,
    val qw: Float,
    /** Pitch degrees about Y (diagnostic). */
    val pitchDeg: Float,
    /** Yaw degrees about Z (diagnostic). */
    val yawDeg: Float,
    /** Roll degrees about X (diagnostic). */
    val rollDeg: Float,
    val timestampNs: Long,
    val trackingState: TrackingStateLabel,
    val failureReason: String?,
    val isValid: Boolean
) {
    companion object {
        fun invalid(
            trackingState: TrackingStateLabel = TrackingStateLabel.UNAVAILABLE,
            failureReason: String? = null,
            timestampNs: Long = 0L
        ): PoseData = PoseData(
            px = 0f, py = 0f, pz = 0f,
            qx = 0f, qy = 0f, qz = 0f, qw = 1f,
            pitchDeg = 0f, yawDeg = 0f, rollDeg = 0f,
            timestampNs = timestampNs,
            trackingState = trackingState,
            failureReason = failureReason,
            isValid = false
        )
    }

    fun positionString(): String =
        "X ${"%.3f".format(px)}  Y ${"%.3f".format(py)}  Z ${"%.3f".format(pz)}"

    fun quaternionString(): String =
        "qx ${"%.3f".format(qx)} qy ${"%.3f".format(qy)} qz ${"%.3f".format(qz)} qw ${"%.3f".format(qw)}"

    fun eulerString(): String =
        // Convention: roll=X, pitch=Y, yaw=Z (see PoseMath)
        "rollX ${"%.1f".format(rollDeg)}°  pitchY ${"%.1f".format(pitchDeg)}°  yawZ ${"%.1f".format(yawDeg)}°"
}

enum class TrackingStateLabel {
    TRACKING,
    PAUSED,
    STOPPED,
    UNAVAILABLE
}
