package com.feathertech.sparkvision.core.camera

import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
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

    private var cameraProvider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private val isBound = AtomicBoolean(false)

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)

    /**
     * Bind the rear camera to [surfaceTexture]. Must be called after the GL thread
     * has created the external texture and SurfaceTexture.
     */
    fun start(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        onStateChanged: (State) -> Unit = {}
    ) {
        if (isBound.get()) {
            Log.w(TAG, "Camera already bound")
            return
        }
        this.surfaceTexture = surfaceTexture
        state = State.STARTING
        onStateChanged(state)

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                bindPreview(lifecycleOwner, surfaceTexture, provider, onStateChanged)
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

            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)

            preview = previewBuilder.build().also { p ->
                p.setSurfaceProvider { request ->
                    val resolution = request.resolution
                    activeResolution = resolution
                    Log.i(TAG, "Camera surface requested: ${resolution.width}x${resolution.height}")

                    surfaceTexture.setDefaultBufferSize(resolution.width, resolution.height)
                    val s = Surface(surfaceTexture)
                    surface = s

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
            Log.i(TAG, "Camera bound successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Bind failed", e)
            lastError = e.message ?: "Bind failure"
            state = State.ERROR
            onStateChanged(state)
        }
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
        Log.i(TAG, "Camera stopped")
    }

    fun restart(
        lifecycleOwner: LifecycleOwner,
        surfaceTexture: SurfaceTexture,
        onStateChanged: (State) -> Unit = {}
    ) {
        stop()
        start(lifecycleOwner, surfaceTexture, onStateChanged)
    }
}
