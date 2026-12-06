package com.feathertech.sparkvision.core.camera

import android.content.Context
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Rear-camera acquisition via CameraX → SurfaceTexture (GL_TEXTURE_EXTERNAL_OES).
 *
 * Orientation follows normal CameraX preview rules:
 * - Preview.targetRotation tracks the window display rotation.
 * - OpenGL samples with SurfaceTexture.getTransformMatrix() only.
 * - No manual sensor-to-display rotation is applied in app code.
 */
class CameraController(
    private val context: Context
) {
    companion object {
        private const val TAG = "SparkCamera"
        val TARGET_RESOLUTION = Size(1280, 720)
    }

    enum class State {
        IDLE, STARTING, RUNNING, ERROR, STOPPED
    }

    data class DebugInfo(
        val state: State = State.IDLE,
        val bufferWidth: Int = 0,
        val bufferHeight: Int = 0,
        val displayRotation: Int = Surface.ROTATION_0,
        val displayDegrees: Int = 0,
        val targetRotation: Int = Surface.ROTATION_0,
        val sensorOrientation: Int = -1,
        val transformationRotationDegrees: Int = 0,
        val cropRect: Rect? = null,
        val hasCameraTransform: Boolean = false,
        val lensFacing: String = "back",
        val error: String? = null
    )

    @Volatile var state: State = State.IDLE
        private set
    @Volatile var lastError: String? = null
        private set
    @Volatile var activeResolution: Size? = null
        private set
    @Volatile var transformationInfo: SurfaceRequest.TransformationInfo? = null
        private set
    @Volatile var targetRotation: Int = Surface.ROTATION_0
        private set
    @Volatile var sensorOrientation: Int = -1
        private set

    private var cameraProvider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private val isBound = AtomicBoolean(false)
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)

    fun debugInfo(): DebugInfo {
        val info = transformationInfo
        val res = activeResolution
        return DebugInfo(
            state = state,
            bufferWidth = res?.width ?: 0,
            bufferHeight = res?.height ?: 0,
            displayRotation = targetRotation,
            displayDegrees = CameraOrientation.displayRotationToDegrees(targetRotation),
            targetRotation = Surface.ROTATION_0, // Preview use-case target
            sensorOrientation = sensorOrientation,
            transformationRotationDegrees = info?.rotationDegrees ?: 0,
            cropRect = info?.cropRect,
            hasCameraTransform = info?.hasCameraTransform() ?: false,
            lensFacing = "back",
            error = lastError
        )
    }

    fun start(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        displayRotation: Int = Surface.ROTATION_0,
        onStateChanged: (State) -> Unit = {}
    ) {
        if (isBound.get()) {
            Log.w(TAG, "Camera already bound")
            return
        }
        this.surfaceTexture = surfaceTexture
        this.targetRotation = displayRotation
        state = State.STARTING
        onStateChanged(state)

        ProcessCameraProvider.getInstance(context).addListener({
            try {
                val provider = ProcessCameraProvider.getInstance(context).get()
                cameraProvider = provider
                bindPreview(lifecycleOwner, surfaceTexture, displayRotation, provider, onStateChanged)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get CameraProvider", e)
                lastError = e.message ?: "CameraProvider failure"
                state = State.ERROR
                onStateChanged(state)
            }
        }, mainExecutor)
    }

    private fun bindPreview(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        displayRotation: Int,
        provider: ProcessCameraProvider,
        onStateChanged: (State) -> Unit
    ) {
        try {
            provider.unbindAll()

            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        TARGET_RESOLUTION,
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()

            // Keep CameraX buffer orientation stable (natural / ROTATION_0).
            // Display orientation is applied once in the GL texture matrix so we
            // match a normal camera preview without double-rotation.
            preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(Surface.ROTATION_0)
                .build()
                .also { p ->
                    p.setSurfaceProvider { request ->
                        val resolution = request.resolution
                        activeResolution = resolution
                        Log.i(
                            TAG,
                            "Surface ${resolution.width}x${resolution.height} " +
                                "targetRotation=$displayRotation " +
                                "(${CameraOrientation.displayRotationToDegrees(displayRotation)}°)"
                        )

                        surfaceTexture.setDefaultBufferSize(resolution.width, resolution.height)
                        val s = Surface(surfaceTexture)
                        surface = s

                        request.setTransformationInfoListener(mainExecutor) { info ->
                            transformationInfo = info
                            Log.i(
                                TAG,
                                "Transform rotationDegrees=${info.rotationDegrees} " +
                                    "crop=${info.cropRect} hasCameraTransform=${info.hasCameraTransform()}"
                            )
                        }

                        request.provideSurface(s, mainExecutor) { result ->
                            Log.d(TAG, "Surface result: $result")
                            s.release()
                            if (surface === s) surface = null
                        }
                    }
                }

            val camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview
            )
            // Degrees the sensor is rotated relative to the device's natural orientation.
            sensorOrientation = camera.cameraInfo.sensorRotationDegrees

            isBound.set(true)
            state = State.RUNNING
            lastError = null
            onStateChanged(state)
            Log.i(TAG, "Bound sensorOrientation=$sensorOrientation° targetRotation=$displayRotation")
        } catch (e: Exception) {
            Log.e(TAG, "Bind failed", e)
            lastError = e.message ?: "Bind failure"
            state = State.ERROR
            onStateChanged(state)
        }
    }

    /**
     * Record the current window display rotation for GL orientation.
     * Preview stays at ROTATION_0; orientation is applied in the renderer.
     */
    fun updateTargetRotation(rotation: Int) {
        if (rotation == targetRotation) return
        targetRotation = rotation
        // Do not change Preview.targetRotation — stays ROTATION_0 to avoid
        // double-orientation with the GL texture matrix.
        Log.i(TAG, "Display rotation for GL: $rotation (Preview remains ROTATION_0)")
    }

    fun stop() {
        try {
            cameraProvider?.unbindAll()
        } catch (e: Exception) {
            Log.w(TAG, "Unbind error", e)
        }
        surface?.release()
        surface = null
        surfaceTexture = null
        preview = null
        isBound.set(false)
        state = State.STOPPED
        activeResolution = null
        transformationInfo = null
        Log.i(TAG, "Camera stopped")
    }

    fun restart(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        displayRotation: Int = targetRotation,
        onStateChanged: (State) -> Unit = {}
    ) {
        stop()
        start(lifecycleOwner, surfaceTexture, displayRotation, onStateChanged)
    }
}
