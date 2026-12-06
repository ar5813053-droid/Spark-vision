package com.feathertech.sparkvision.core.renderer

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.util.Size
import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.arcore.ArCoreSessionController
import com.feathertech.sparkvision.core.arcore.CameraPipelineMode
import com.feathertech.sparkvision.core.sensors.OrientationTracker

class SpatialGlSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private var stereoRenderer: StereoRenderer? = null

    fun initRenderer(
        orientationTracker: OrientationTracker,
        pipelineMode: CameraPipelineMode,
        onSurfaceTextureReady: (SurfaceTexture) -> Unit,
        onArCoreTextureReady: (Int) -> Unit = {},
        onFpsUpdate: (Float) -> Unit = {},
        onGlInfo: (String) -> Unit = {},
        onFrameTick: (Long, Float) -> Unit = { _, _ -> }
    ) {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        val renderer = StereoRenderer(
            context = context,
            orientationTracker = orientationTracker,
            pipelineMode = pipelineMode,
            onSurfaceTextureReady = onSurfaceTextureReady,
            onArCoreTextureReady = onArCoreTextureReady,
            onFpsUpdate = onFpsUpdate,
            onGlInfo = onGlInfo,
            onFrameTick = onFrameTick
        )
        stereoRenderer = renderer
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setArCoreController(controller: ArCoreSessionController?) {
        stereoRenderer?.arCoreController = controller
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

    fun getArCoreStatus(): String = stereoRenderer?.arCoreStatusText ?: "—"

    fun releaseRenderer() {
        queueEvent { stereoRenderer?.release() }
        stereoRenderer = null
    }

    fun getGlInfo(): String = stereoRenderer?.glRendererInfo ?: "—"
}
