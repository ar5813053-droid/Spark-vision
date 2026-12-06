package com.feathertech.sparkvision.core.renderer

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.util.Size
import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.sensors.OrientationTracker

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

    fun setCameraBufferSize(size: Size?) {
        stereoRenderer?.cameraBufferSize = size
    }

    fun setTransformRotationDegrees(degrees: Int) {
        stereoRenderer?.transformRotationDegrees = degrees
    }

    fun setDisplayRotation(rotation: Int) {
        stereoRenderer?.displayRotation = rotation
    }

    fun setSensorOrientation(degrees: Int) {
        stereoRenderer?.sensorOrientation = degrees
    }

    fun releaseRenderer() {
        queueEvent { stereoRenderer?.release() }
        stereoRenderer = null
    }

    fun getGlInfo(): String = stereoRenderer?.glRendererInfo ?: "—"
}
