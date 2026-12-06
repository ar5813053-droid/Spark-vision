package com.feathertech.sparkvision.core.arcore

import android.app.Activity
import android.opengl.Matrix
import android.util.Log
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableException
import com.feathertech.sparkvision.core.pose.ArCorePoseProvider
import com.feathertech.sparkvision.core.pose.PoseData
import com.feathertech.sparkvision.core.pose.PoseTracker

/**
 * Phase 2.0: ARCore session lifecycle and per-frame update.
 * Owns the camera while active — do not start CameraX in parallel.
 */
class ArCoreSessionController(
    private val activity: Activity
) {
    companion object {
        private const val TAG = "ArCoreSession"
    }

    enum class State {
        IDLE,
        CHECKING,
        NEEDS_INSTALL,
        READY,
        RUNNING,
        PAUSED,
        ERROR
    }

    @Volatile
    var state: State = State.IDLE
        private set

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var trackingState: TrackingState? = null
        private set

    @Volatile
    var lastFrameTimestampNs: Long = 0L
        private set

    private var session: Session? = null
    private var installRequested = false

    /** Latest pose from the same Frame used for camera texture (GL thread write). */
    val poseTracker = PoseTracker()

    /** 4x4 texture transform for display-aligned UVs (column-major). */
    private val displayGeometryMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val uvScratch = FloatArray(8)

    /**
     * Check whether ARCore can run. May trigger Play Services for AR install UI.
     * Call from UI thread before creating a session.
     */
    fun ensureInstallAndAvailability(): State {
        state = State.CHECKING
        return try {
            when (val avail = ArCoreApk.getInstance().requestInstall(activity, !installRequested)) {
                ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                    installRequested = true
                    state = State.NEEDS_INSTALL
                    Log.i(TAG, "ARCore install requested")
                    state
                }
                ArCoreApk.InstallStatus.INSTALLED -> {
                    state = State.READY
                    state
                }
                else -> {
                    state = State.READY
                    state
                }
            }
        } catch (e: UnavailableException) {
            lastError = e.message ?: e.javaClass.simpleName
            state = State.ERROR
            Log.e(TAG, "ARCore unavailable", e)
            state
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            state = State.ERROR
            Log.e(TAG, "ARCore check failed", e)
            state
        }
    }

    /**
     * Create session after [ensureInstallAndAvailability] returns READY.
     * Does not resume the camera until [resume].
     */
    fun createSession(): Boolean {
        if (session != null) return true
        return try {
            val s = Session(activity)
            val config = Config(s).apply {
                // Default texture mode: BIND_TO_TEXTURE_EXTERNAL_OES
                focusMode = Config.FocusMode.AUTO
                updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                planeFindingMode = Config.PlaneFindingMode.DISABLED
                lightEstimationMode = Config.LightEstimationMode.DISABLED
                depthMode = Config.DepthMode.DISABLED
            }
            s.configure(config)
            session = s
            state = State.READY
            Log.i(TAG, "ARCore Session created")
            true
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            state = State.ERROR
            Log.e(TAG, "Session create failed", e)
            false
        }
    }

    fun resume() {
        val s = session ?: run {
            lastError = "Session null on resume"
            state = State.ERROR
            return
        }
        try {
            s.resume()
            state = State.RUNNING
            Log.i(TAG, "Session resumed")
        } catch (e: CameraNotAvailableException) {
            lastError = "Camera not available: ${e.message}"
            state = State.ERROR
            Log.e(TAG, "Camera not available", e)
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            state = State.ERROR
            Log.e(TAG, "Resume failed", e)
        }
    }

    fun pause() {
        try {
            session?.pause()
            if (state == State.RUNNING) state = State.PAUSED
            Log.i(TAG, "Session paused")
        } catch (e: Exception) {
            Log.w(TAG, "Pause error", e)
        }
    }

    fun close() {
        try {
            session?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Close error", e)
        }
        session = null
        state = State.IDLE
        trackingState = null
        poseTracker.clear()
    }

    /**
     * GL-thread: bind [oesTextureId] and pull a new frame.
     * @return frame or null if not running / error
     */
    fun updateOnGlThread(oesTextureId: Int): Frame? {
        val s = session ?: return null
        if (state != State.RUNNING && state != State.PAUSED) return null
        return try {
            s.setCameraTextureName(oesTextureId)
            val frame = s.update()
            lastFrameTimestampNs = frame.timestamp
            trackingState = frame.camera.trackingState
            // Pose from the same Frame as the camera texture (no second session).
            poseTracker.publish(ArCorePoseProvider.fromFrame(frame))
            // Build a simple UV transform: ARCore default OES content is display-oriented
            // when using setDisplayGeometry. Keep identity; renderer can refine later.
            // Display geometry: use activity resources; rotation from default display
            @Suppress("DEPRECATION")
            val rotation = activity.windowManager.defaultDisplay.rotation
            s.setDisplayGeometry(
                rotation,
                activity.resources.displayMetrics.widthPixels.coerceAtLeast(1),
                activity.resources.displayMetrics.heightPixels.coerceAtLeast(1)
            )
            frame
        } catch (e: CameraNotAvailableException) {
            lastError = "Camera not available during update"
            state = State.ERROR
            poseTracker.publish(PoseData.invalid(
                com.feathertech.sparkvision.core.pose.TrackingStateLabel.UNAVAILABLE,
                lastError
            ))
            Log.e(TAG, "update camera missing", e)
            null
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            Log.e(TAG, "update failed", e)
            null
        }
    }

    fun getTextureTransformCopy(out: FloatArray) {
        System.arraycopy(displayGeometryMatrix, 0, out, 0, 16)
    }

    fun isRunning(): Boolean = state == State.RUNNING

    fun latestPose(): PoseData = poseTracker.latest()

    fun sessionOrNull(): Session? = session
}
