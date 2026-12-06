package com.feathertech.sparkvision.ui.spatial

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.SurfaceTexture
import android.os.Build
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.feathertech.sparkvision.SparkVisionApp
import com.feathertech.sparkvision.core.arcore.ArCoreSessionController
import com.feathertech.sparkvision.core.arcore.CameraPipelineMode
import com.feathertech.sparkvision.core.camera.CameraController
import com.feathertech.sparkvision.core.camera.CameraOrientation
import com.feathertech.sparkvision.core.renderer.SpatialGlSurfaceView
import com.feathertech.sparkvision.core.sensors.SensorController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Immersive stereo activity.
 *
 * Extra [EXTRA_PIPELINE_MODE]:
 * - [CameraPipelineMode.CAMERAX] Phase 1 fallback (default)
 * - [CameraPipelineMode.ARCORE] Phase 2.0 PoC — ARCore owns the camera
 *
 * Never starts CameraX and ARCore together.
 */
class SpatialActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PIPELINE_MODE = "pipeline_mode"

        fun intentCamerax(context: Context): Intent =
            Intent(context, SpatialActivity::class.java)
                .putExtra(EXTRA_PIPELINE_MODE, CameraPipelineMode.CAMERAX.name)

        fun intentArCore(context: Context): Intent =
            Intent(context, SpatialActivity::class.java)
                .putExtra(EXTRA_PIPELINE_MODE, CameraPipelineMode.ARCORE.name)
    }

    private lateinit var pipelineMode: CameraPipelineMode
    private lateinit var glView: SpatialGlSurfaceView
    private lateinit var cameraController: CameraController
    private lateinit var sensorController: SensorController
    private lateinit var statusOverlay: TextView
    private lateinit var errorOverlay: TextView

    private var surfaceTextureReady: SurfaceTexture? = null
    private var arCoreController: ArCoreSessionController? = null
    private var arCoreTextureId: Int = 0
    /** Monotonic time of last overlay setText (UI thread). */
    private var lastOverlayUpdateMonoNs: Long = 0L
    private var lastDisplayedFps: Float = 0f
    private var lastGlFrameIndex: Long = 0L
    private var overlayUpdateCount: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pipelineMode = try {
            CameraPipelineMode.valueOf(
                intent.getStringExtra(EXTRA_PIPELINE_MODE) ?: CameraPipelineMode.CAMERAX.name
            )
        } catch (_: Exception) {
            CameraPipelineMode.CAMERAX
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val root = FrameLayout(this)
        glView = SpatialGlSurfaceView(this)
        root.addView(
            glView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        statusOverlay = TextView(this).apply {
            setTextColor(0xAAE8E8ED.toInt())
            textSize = 10f
            setPadding(16, 16, 16, 16)
            text = "Starting ($pipelineMode)…"
        }
        root.addView(
            statusOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        errorOverlay = TextView(this).apply {
            setTextColor(0xFFFF6B6B.toInt())
            textSize = 14f
            setPadding(32, 32, 32, 32)
            visibility = View.GONE
            setBackgroundColor(0xCC0A0A0C.toInt())
        }
        root.addView(
            errorOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 140 }
        )

        statusOverlay.setOnLongClickListener {
            finish()
            true
        }
        statusOverlay.setOnClickListener {
            sensorController.recenter()
        }

        setContentView(root)

        cameraController = CameraController(this)
        sensorController = SensorController(this)
        val app = application as SparkVisionApp

        if (pipelineMode == CameraPipelineMode.ARCORE) {
            arCoreController = ArCoreSessionController(this)
            val check = arCoreController!!.ensureInstallAndAvailability()
            when (check) {
                ArCoreSessionController.State.NEEDS_INSTALL -> {
                    statusOverlay.text = "Installing Google Play Services for AR…"
                    // onResume will re-check after install returns
                }
                ArCoreSessionController.State.ERROR -> {
                    showFatal(
                        "ARCore unavailable: ${arCoreController!!.lastError}\n" +
                            "Long-press to exit. Use Phase 1 CameraX entry instead."
                    )
                }
                else -> {
                    if (!arCoreController!!.createSession()) {
                        showFatal("ARCore session create failed: ${arCoreController!!.lastError}")
                    }
                }
            }
        }

        glView.initRenderer(
            orientationTracker = sensorController.orientationTracker,
            pipelineMode = pipelineMode,
            onSurfaceTextureReady = { st ->
                if (pipelineMode != CameraPipelineMode.CAMERAX) return@initRenderer
                surfaceTextureReady = st
                runOnUiThread { startCameraX(st) }
            },
            onArCoreTextureReady = { texId ->
                if (pipelineMode != CameraPipelineMode.ARCORE) return@initRenderer
                arCoreTextureId = texId
                runOnUiThread {
                    glView.setArCoreController(arCoreController)
                    // Session already created; resume when activity resumes
                    if (arCoreController?.state == ArCoreSessionController.State.READY ||
                        arCoreController?.state == ArCoreSessionController.State.PAUSED
                    ) {
                        arCoreController?.resume()
                    }
                }
            },
            onFpsUpdate = { fps -> lastDisplayedFps = fps },
            onGlInfo = { info -> runOnUiThread { statusOverlay.text = "GL: $info" } },
            onFrameTick = { frameIdx, fps ->
                lastGlFrameIndex = frameIdx
                if (fps > 0f) lastDisplayedFps = fps
                // Throttle UI to ~20 Hz so pose lag is visible as pose lag, not 1 Hz overlay lag.
                val now = System.nanoTime()
                if (now - lastOverlayUpdateMonoNs >= 50_000_000L) {
                    lastOverlayUpdateMonoNs = now
                    // Sample age on UI thread (same mono clock as publish), not GL-thread now.
                    runOnUiThread { updateDebugOverlay(lastDisplayedFps) }
                }
            }
        )

        lifecycleScope.launch {
            app.calibrationRepository.settingsFlow.collectLatest { settings ->
                glView.updateCalibration(settings)
            }
        }
    }

    private fun showFatal(msg: String) {
        errorOverlay.visibility = View.VISIBLE
        errorOverlay.text = msg
        errorOverlay.setOnClickListener { finish() }
    }

    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    private fun startCameraX(st: SurfaceTexture) {
        // Only CameraX path — never alongside ARCore
        if (pipelineMode != CameraPipelineMode.CAMERAX) return
        val rotation = currentDisplayRotation()
        cameraController.start(this, st, rotation) { state ->
            runOnUiThread {
                updateCameraXStatus(state)
                syncRendererFromCameraX()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (pipelineMode == CameraPipelineMode.CAMERAX) {
            cameraController.updateTargetRotation(currentDisplayRotation())
            syncRendererFromCameraX()
        }
    }

    private fun syncRendererFromCameraX() {
        val dbg = cameraController.debugInfo()
        glView.setCameraBufferSize(
            if (dbg.bufferWidth > 0 && dbg.bufferHeight > 0) {
                android.util.Size(dbg.bufferWidth, dbg.bufferHeight)
            } else null
        )
        glView.setTransformRotationDegrees(dbg.transformationRotationDegrees)
        glView.setDisplayRotation(currentDisplayRotation())
        glView.setSensorOrientation(dbg.sensorOrientation)
    }

    private fun updateDebugOverlay(fps: Float, uiMonoNs: Long = System.nanoTime()) {
        when (pipelineMode) {
            CameraPipelineMode.CAMERAX -> {
                val d = cameraController.debugInfo()
                statusOverlay.text = buildString {
                    append("FPS ${"%.0f".format(fps)} | CAMERAX | ${d.state}")
                    append(" | buf ${d.bufferWidth}x${d.bufferHeight}")
                    append(" | disp ${d.displayDegrees}°")
                    append("\nTap=recenter · Long-press=exit")
                }
                syncRendererFromCameraX()
            }
            CameraPipelineMode.ARCORE -> {
                val c = arCoreController
                val tracker = c?.poseTracker
                val pose = tracker?.latest()
                val publishAgeMs = tracker?.publishAgeNs(uiMonoNs)?.let { it / 1_000_000f } ?: -1f
                val pubIntervalMs = tracker?.lastPublishIntervalNs?.let { it / 1_000_000f } ?: -1f
                overlayUpdateCount++
                statusOverlay.text = buildString {
                    append("FPS ${"%.0f".format(fps)} | ARCORE | ${c?.state}")
                    append(" | track=${pose?.trackingState ?: c?.trackingState}")
                    append(" | valid=${pose?.isValid}")
                    append(" | tex=$arCoreTextureId")
                    append("\nglF=$lastGlFrameIndex poseN=${tracker?.publishCount ?: 0} uiN=$overlayUpdateCount")
                    append("\nage ${"%.1f".format(publishAgeMs)}ms pubΔ ${"%.1f".format(pubIntervalMs)}ms")
                    if (pose != null) {
                        append("\n${pose.positionString()}")
                        append("\n${pose.quaternionString()}")
                        append("\n${pose.eulerString()}")
                        if (pose.failureReason != null) append(" | fail=${pose.failureReason}")
                    }
                    if (c?.lastError != null) append("\nerr=${c.lastError}")
                    append("\nTap=recenter · Long-press=exit")
                }
            }
        }
    }

    private fun updateCameraXStatus(state: CameraController.State) {
        when (state) {
            CameraController.State.ERROR -> {
                errorOverlay.visibility = View.VISIBLE
                errorOverlay.text =
                    "Camera error: ${cameraController.lastError}\nTap to retry · Long-press exit"
                errorOverlay.setOnClickListener {
                    surfaceTextureReady?.let { st ->
                        cameraController.restart(this, st, currentDisplayRotation()) { s ->
                            runOnUiThread {
                                updateCameraXStatus(s)
                                syncRendererFromCameraX()
                            }
                        }
                    }
                }
            }
            CameraController.State.RUNNING -> {
                errorOverlay.visibility = View.GONE
                syncRendererFromCameraX()
            }
            else -> {}
        }
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        sensorController.start()

        when (pipelineMode) {
            CameraPipelineMode.CAMERAX -> {
                cameraController.updateTargetRotation(currentDisplayRotation())
                surfaceTextureReady?.let { st ->
                    if (cameraController.state != CameraController.State.RUNNING) {
                        startCameraX(st)
                    }
                }
            }
            CameraPipelineMode.ARCORE -> {
                val c = arCoreController ?: return
                when (c.state) {
                    ArCoreSessionController.State.NEEDS_INSTALL,
                    ArCoreSessionController.State.CHECKING,
                    ArCoreSessionController.State.IDLE -> {
                        val s = c.ensureInstallAndAvailability()
                        if (s == ArCoreSessionController.State.READY) {
                            if (c.createSession()) c.resume()
                            else showFatal("ARCore session failed: ${c.lastError}")
                        } else if (s == ArCoreSessionController.State.ERROR) {
                            showFatal("ARCore unavailable: ${c.lastError}")
                        }
                    }
                    ArCoreSessionController.State.READY,
                    ArCoreSessionController.State.PAUSED -> c.resume()
                    ArCoreSessionController.State.RUNNING -> {}
                    ArCoreSessionController.State.ERROR ->
                        showFatal("ARCore error: ${c.lastError}")
                }
                glView.setArCoreController(arCoreController)
            }
        }
    }

    override fun onPause() {
        sensorController.stop()
        when (pipelineMode) {
            CameraPipelineMode.CAMERAX -> cameraController.stop()
            CameraPipelineMode.ARCORE -> arCoreController?.pause()
        }
        glView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        when (pipelineMode) {
            CameraPipelineMode.CAMERAX -> cameraController.stop()
            CameraPipelineMode.ARCORE -> arCoreController?.close()
        }
        glView.releaseRenderer()
        super.onDestroy()
    }
}
