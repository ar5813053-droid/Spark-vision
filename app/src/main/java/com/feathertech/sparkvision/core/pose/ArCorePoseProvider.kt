package com.feathertech.sparkvision.core.pose

import com.google.ar.core.Camera
import com.google.ar.core.Frame
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState

/**
 * Extracts [PoseData] from an ARCore [Frame] / [Camera].
 * Uses display-oriented pose (suitable for rendering alignment with the camera image).
 *
 * Does not own a Session or camera.
 */
object ArCorePoseProvider {

    fun fromFrame(frame: Frame): PoseData {
        val camera = frame.camera
        val state = mapTrackingState(camera.trackingState)
        val reason = failureReasonString(camera)
        val timestamp = frame.timestamp

        if (camera.trackingState != TrackingState.TRACKING) {
            return PoseData.invalid(
                trackingState = state,
                failureReason = reason,
                timestampNs = timestamp
            )
        }

        // Display-oriented pose: virtual camera for current display orientation.
        val pose = camera.displayOrientedPose
        val t = pose.translation
        val q = pose.rotationQuaternion // x, y, z, w
        val qx = q[0]
        val qy = q[1]
        val qz = q[2]
        val qw = q[3]
        val euler = PoseMath.quaternionToEulerDegrees(qx, qy, qz, qw)
        val normalized = PoseMath.copyNormalized(qx, qy, qz, qw)
            ?: return PoseData.invalid(state, "degenerate quaternion", timestamp)

        return PoseData(
            px = t[0],
            py = t[1],
            pz = t[2],
            qx = normalized[0],
            qy = normalized[1],
            qz = normalized[2],
            qw = normalized[3],
            pitchDeg = euler.pitchDeg,
            yawDeg = euler.yawDeg,
            rollDeg = euler.rollDeg,
            timestampNs = timestamp,
            trackingState = TrackingStateLabel.TRACKING,
            failureReason = null,
            isValid = true
        )
    }

    fun mapTrackingState(state: TrackingState): TrackingStateLabel = when (state) {
        TrackingState.TRACKING -> TrackingStateLabel.TRACKING
        TrackingState.PAUSED -> TrackingStateLabel.PAUSED
        TrackingState.STOPPED -> TrackingStateLabel.STOPPED
    }

    private fun failureReasonString(camera: Camera): String? {
        if (camera.trackingState == TrackingState.TRACKING) return null
        return try {
            when (camera.trackingFailureReason) {
                TrackingFailureReason.NONE -> null
                TrackingFailureReason.BAD_STATE -> "BAD_STATE"
                TrackingFailureReason.INSUFFICIENT_LIGHT -> "INSUFFICIENT_LIGHT"
                TrackingFailureReason.EXCESSIVE_MOTION -> "EXCESSIVE_MOTION"
                TrackingFailureReason.INSUFFICIENT_FEATURES -> "INSUFFICIENT_FEATURES"
                TrackingFailureReason.CAMERA_UNAVAILABLE -> "CAMERA_UNAVAILABLE"
                else -> camera.trackingFailureReason.name
            }
        } catch (_: Exception) {
            null
        }
    }
}
