package com.feathertech.sparkvision.ui.spatial

import android.graphics.SurfaceTexture
import android.os.Bundle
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
import com.feathertech.sparkvision.core.camera.CameraController
import com.feathertech.sparkvision.core.renderer.SpatialGlSurfaceView
import com.feathertech.sparkvision.core.sensors.SensorController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Full-screen landscape immersive activity hosting the stereo GL surface,
 * camera pipeline, and orientation sensors.
 */
class SpatialActivity : ComponentActivity() {

    private lateinit var glView: SpatialGlSurfaceView
    private lateinit var cameraController: CameraController
    private lateinit var sensorController: SensorController
    private lateinit var statusOverlay: TextView
    private lateinit var errorOverlay: TextView

    private var surfaceTextureReady: SurfaceTexture? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            textSize = 11f
            setPadding(24, 24, 24, 24)
            text = "Starting…"
        }
        root.addView(
            statusOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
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
            ).apply { topMargin = 120 }
        )

        // Long-press status to exit
        statusOverlay.setOnLongClickListener {
            finish()
            true
        }
        // Double-tap area: simple exit via back is enough; add a small exit hint
        statusOverlay.setOnClickListener {
            // Recenter on single tap
            sensorController.recenter()
            statusOverlay.text = statusOverlay.text.toString().replace(Regex("\\| Recentered.*"), "") + " | Recentered"
        }

        setContentView(root)

        cameraController = CameraController(this)
        sensorController = SensorController(this)

        val app = application as SparkVisionApp

        glView.initRenderer(
            orientationTracker = sensorController.orientationTracker,
            onSurfaceTextureReady = { st ->
                surfaceTextureReady = st
                runOnUiThread {
                    cameraController.start(this, st) { state ->
                        runOnUiThread { updateCameraStatus(state) }
                    }
                }
            },
            onFpsUpdate = { fps ->
                runOnUiThread {
                    val camState = cameraController.state.name
                    val res = cameraController.activeResolution
                    val resStr = res?.let { "${it.width}x${it.height}" } ?: "—"
                    statusOverlay.text =
                        "FPS ${"%.0f".format(fps)} | Cam $camState $resStr | Tap=recenter · Long-press=exit"
                }
            },
            onGlInfo = { info ->
                runOnUiThread {
                    statusOverlay.text = "GL: $info"
                }
            }
        )

        // Stream calibration into renderer
        lifecycleScope.launch {
            app.calibrationRepository.settingsFlow.collectLatest { settings ->
                glView.updateCalibration(settings)
            }
        }
    }

    private fun updateCameraStatus(state: CameraController.State) {
        when (state) {
            CameraController.State.ERROR -> {
                errorOverlay.visibility = View.VISIBLE
                errorOverlay.text = "Camera error: ${cameraController.lastError}\nTap status to retry or long-press to exit."
                errorOverlay.setOnClickListener {
                    surfaceTextureReady?.let { st ->
                        cameraController.restart(this, st) { s ->
                            runOnUiThread { updateCameraStatus(s) }
                        }
                    }
                }
            }
            CameraController.State.RUNNING -> {
                errorOverlay.visibility = View.GONE
            }
            else -> { /* STARTING / IDLE / STOPPED */ }
        }
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        sensorController.start()
        surfaceTextureReady?.let { st ->
            if (cameraController.state != CameraController.State.RUNNING) {
                cameraController.start(this, st) { state ->
                    runOnUiThread { updateCameraStatus(state) }
                }
            }
        }
    }

    override fun onPause() {
        sensorController.stop()
        cameraController.stop()
        glView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        cameraController.stop()
        glView.releaseRenderer()
        super.onDestroy()
    }
}
