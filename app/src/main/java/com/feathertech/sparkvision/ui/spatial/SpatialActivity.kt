package com.feathertech.sparkvision.ui.spatial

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
import com.feathertech.sparkvision.core.camera.CameraController
import com.feathertech.sparkvision.core.camera.CameraOrientation
import com.feathertech.sparkvision.core.renderer.SpatialGlSurfaceView
import com.feathertech.sparkvision.core.sensors.SensorController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Immersive stereo activity.
 *
 * Orientation follows the device (fullSensor). CameraX Preview.targetRotation
 * is kept in sync with the window display rotation so the camera behaves like
 * a normal system camera preview. Stereo is only a side-by-side split of that
 * upright feed — no extra GL rotation.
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
            textSize = 10f
            setPadding(16, 16, 16, 16)
            text = "Starting…"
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

        glView.initRenderer(
            orientationTracker = sensorController.orientationTracker,
            onSurfaceTextureReady = { st ->
                surfaceTextureReady = st
                runOnUiThread { startCameraWithDisplayRotation(st) }
            },
            onFpsUpdate = { fps ->
                runOnUiThread { updateDebugOverlay(fps) }
            },
            onGlInfo = { info ->
                runOnUiThread { statusOverlay.text = "GL: $info" }
            }
        )

        lifecycleScope.launch {
            app.calibrationRepository.settingsFlow.collectLatest { settings ->
                glView.updateCalibration(settings)
            }
        }
    }

    /** Window display rotation — same source a normal PreviewView would use. */
    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    private fun startCameraWithDisplayRotation(st: SurfaceTexture) {
        val rotation = currentDisplayRotation()
        cameraController.start(this, st, rotation) { state ->
            runOnUiThread {
                updateCameraStatus(state)
                syncRendererFromCamera()
            }
        }
    }

    /**
     * Keep CameraX targetRotation aligned with the display when the user
     * rotates the phone (portrait ↔ landscape). This is the normal CameraX
     * preview path — no custom sensor math.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val rotation = currentDisplayRotation()
        cameraController.updateTargetRotation(rotation)
        syncRendererFromCamera()
        statusOverlay.text = "Orientation change → targetRotation=$rotation " +
            "(${CameraOrientation.displayRotationToDegrees(rotation)}°)"
    }

    private fun syncRendererFromCamera() {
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

    private fun updateDebugOverlay(fps: Float) {
        val d = cameraController.debugInfo()
        val crop = d.cropRect?.let { "${it.width()}x${it.height()}" } ?: "—"
        val orient = resources.configuration.orientation
        val orientLabel = when (orient) {
            Configuration.ORIENTATION_PORTRAIT -> "portrait"
            Configuration.ORIENTATION_LANDSCAPE -> "landscape"
            else -> "other"
        }
        statusOverlay.text = buildString {
            append("FPS ${"%.0f".format(fps)} | ${d.state}")
            append(" | $orientLabel")
            append(" | buf ${d.bufferWidth}x${d.bufferHeight}")
            append(" | sensor ${d.sensorOrientation}°")
            append(" | disp ${d.displayRotation}(${d.displayDegrees}°)")
            append(" | previewTarget ${d.targetRotation}")
            append(" | xf ${d.transformationRotationDegrees}°")
            append(" | glOrient ${-d.displayDegrees}°")
            append(" | crop $crop")
            append("\nTap=recenter · Long-press=exit")
        }
        syncRendererFromCamera()
    }

    private fun updateCameraStatus(state: CameraController.State) {
        when (state) {
            CameraController.State.ERROR -> {
                errorOverlay.visibility = View.VISIBLE
                errorOverlay.text =
                    "Camera error: ${cameraController.lastError}\nTap status to retry or long-press to exit."
                errorOverlay.setOnClickListener {
                    surfaceTextureReady?.let { st ->
                        cameraController.restart(this, st, currentDisplayRotation()) { s ->
                            runOnUiThread {
                                updateCameraStatus(s)
                                syncRendererFromCamera()
                            }
                        }
                    }
                }
            }
            CameraController.State.RUNNING -> {
                errorOverlay.visibility = View.GONE
                syncRendererFromCamera()
            }
            else -> {}
        }
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        sensorController.start()
        cameraController.updateTargetRotation(currentDisplayRotation())
        surfaceTextureReady?.let { st ->
            if (cameraController.state != CameraController.State.RUNNING) {
                startCameraWithDisplayRotation(st)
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
