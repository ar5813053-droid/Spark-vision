package com.feathertech.sparkvision.core.renderer

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.sensors.OrientationTracker

/**
 * Dedicated GLSurfaceView for stereo spatial rendering.
 */
class SpatialGlSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private var stereoRenderer: StereoRenderer? = null

    fun initRenderer(
        orientationTracker: OrientationTracker,
        onSurfaceTextureReady: (SurfaceTexture) -> Unit,
        onFpsUpdate: (Float) -> Unit = {},
        onGlInfo: (String) -> Unit = {}
    ) {
        setEGLContextClientVersion(3)
        // Preserve context on pause so camera SurfaceTexture stays valid when possible
        preserveEGLContextOnPause = true

        val renderer = StereoRenderer(
            context = context,
            orientationTracker = orientationTracker,
            onSurfaceTextureReady = onSurfaceTextureReady,
            onFpsUpdate = onFpsUpdate,
            onGlInfo = onGlInfo
        )
        stereoRenderer = renderer
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateCalibration(settings: CalibrationSettings) {
        stereoRenderer?.calibration = settings
    }

    fun releaseRenderer() {
        queueEvent {
            stereoRenderer?.release()
        }
        stereoRenderer = null
    }

    fun getGlInfo(): String = stereoRenderer?.glRendererInfo ?: "—"
}
