package com.feathertech.sparkvision.core.camera

import android.content.Context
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
 * Manages rear-camera acquisition via CameraX and feeds frames into a
 * SurfaceTexture owned by the OpenGL renderer (GL_TEXTURE_EXTERNAL_OES).
 *
 * Orientation is driven by [targetRotation] (Surface.ROTATION_*) so CameraX
 * produces buffers whose SurfaceTexture transform matrix maps correctly
 * into the landscape immersive viewports.
 */
class CameraController(
    private val context: Context
) {
    companion object {
        private const val TAG = "SparkCamera"
        val TARGET_RESOLUTION = Size(1280, 720)
    }

    enum class State {
        IDLE,
        STARTING,
        RUNNING,
        ERROR,
        STOPPED
    }

    @Volatile
    var state: State = State.IDLE
        private set

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var activeResolution: Size? = null
        private set

    /**
     * Latest transformation info from CameraX (rotationDegrees relative to
     * the target rotation, crop rect in buffer coordinates).
     */
    @Volatile
    var transformationInfo: SurfaceRequest.TransformationInfo? = null
        private set

    @Volatile
    var targetRotation: Int = Surface.ROTATION_0
        private set

    private var cameraProvider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private val isBound = AtomicBoolean(false)

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)

    /**
     * Bind the rear camera to [surfaceTexture].
     * @param displayRotation one of Surface.ROTATION_0/90/180/270 from the
     *        activity window (must match the landscape immersive display).
     */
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

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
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

            // Critical: tell CameraX the display rotation so SurfaceTexture
            // transform matrix + crop align with the landscape GL viewports.
            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(displayRotation)

            preview = previewBuilder.build().also { p ->
                p.setSurfaceProvider { request ->
                    val resolution = request.resolution
                    activeResolution = resolution
                    Log.i(
                        TAG,
                        "Camera surface requested: ${resolution.width}x${resolution.height} " +
                            "targetRotation=$displayRotation"
                    )

                    surfaceTexture.setDefaultBufferSize(resolution.width, resolution.height)
                    val s = Surface(surfaceTexture)
                    surface = s

                    // Receive rotation / crop updates if the display changes
                    request.setTransformationInfoListener(mainExecutor) { info ->
                        transformationInfo = info
                        Log.i(
                            TAG,
                            "TransformationInfo rotationDegrees=${info.rotationDegrees} " +
                                "crop=${info.cropRect}"
                        )
                    }

                    request.provideSurface(s, mainExecutor) { result ->
                        Log.d(TAG, "Surface result: $result")
                        s.release()
                        if (surface === s) {
                            surface = null
                        }
                    }
                }
            }

            val selector = CameraSelector.DEFAULT_BACK_CAMERA
            provider.bindToLifecycle(lifecycleOwner, selector, preview)
            isBound.set(true)
            state = State.RUNNING
            lastError = null
            onStateChanged(state)
            Log.i(TAG, "Camera bound successfully targetRotation=$displayRotation")
        } catch (e: Exception) {
            Log.e(TAG, "Bind failed", e)
            lastError = e.message ?: "Bind failure"
            state = State.ERROR
            onStateChanged(state)
        }
    }

    /**
     * Update target rotation if the display rotated (e.g. reverse landscape).
     * Rebinds preview so CameraX recomputes the transform.
     */
    fun updateTargetRotation(rotation: Int) {
        if (rotation == targetRotation) return
        targetRotation = rotation
        preview?.targetRotation = rotation
        Log.i(TAG, "Updated preview targetRotation=$rotation")
    }

    fun stop() {
        try {
            cameraProvider?.unbindAll()
        } catch (e: Exception) {
            Log.w(TAG, "Unbind error", e)
        }
        surface?.release()
        surface = null
        // Do NOT release surfaceTexture — owned by GL renderer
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
