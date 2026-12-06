package com.feathertech.sparkvision.core.renderer

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import android.util.Size
import com.feathertech.sparkvision.common.model.CalibrationSettings
import com.feathertech.sparkvision.core.camera.CameraOrientation
import com.feathertech.sparkvision.core.sensors.OrientationTracker
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES 3.0 stereo renderer.
 * - Left half / right half viewports
 * - Camera passthrough via GL_TEXTURE_EXTERNAL_OES + SurfaceTexture transform matrix
 * - Virtual test cube with per-eye projection
 *
 * Camera orientation is corrected solely by SurfaceTexture.getTransformMatrix()
 * (fed by CameraX with the correct targetRotation). No extra 90° is applied
 * in the shader, avoiding double rotation.
 */
class StereoRenderer(
    private val context: Context,
    private val orientationTracker: OrientationTracker,
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit,
    private val onFpsUpdate: (Float) -> Unit = {},
    private val onGlInfo: (String) -> Unit = {}
) : GLSurfaceView.Renderer {

    companion object {
        private const val TAG = "StereoRenderer"
    }

    @Volatile
    var calibration: CalibrationSettings = CalibrationSettings.DEFAULT

    /** Camera buffer size from CameraX (width x height of the SurfaceTexture buffer). */
    @Volatile
    var cameraBufferSize: Size? = null

    /** SurfaceRequest.TransformationInfo.rotationDegrees (runtime). */
    @Volatile
    var transformRotationDegrees: Int = 0

    /** Window display rotation (Surface.ROTATION_*). */
    @Volatile
    var displayRotation: Int = 0

    /** CameraInfo.sensorRotationDegrees. */
    @Volatile
    var sensorOrientation: Int = 90

    /** Software orientation degrees applied on top of ST matrix (debug). */
    @Volatile
    var appliedOrientationDegrees: Int = 0
        private set

    private var surfaceWidth = 1
    private var surfaceHeight = 1

    private var cameraTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private val texTransform = FloatArray(16)
    private val frameAvailable = java.util.concurrent.atomic.AtomicBoolean(false)

    private var cameraProgram = 0
    private var solidProgram = 0

    private var camMvpLoc = -1
    private var camTexMatrixLoc = -1
    private var camTextureLoc = -1
    private var solidMvpLoc = -1

    private lateinit var quadBuffer: FloatBuffer
    private lateinit var quadTexBuffer: FloatBuffer
    private lateinit var cubeVertexBuffer: FloatBuffer
    private lateinit var cubeColorBuffer: FloatBuffer
    private lateinit var cubeIndexBuffer: java.nio.ShortBuffer

    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    private var frameCount = 0
    private var lastFpsTime = System.nanoTime()
    private var currentFps = 0f

    @Volatile
    var glRendererInfo: String = "—"
        private set

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.02f, 0.02f, 0.03f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        val renderer = GLES30.glGetString(GLES30.GL_RENDERER) ?: "?"
        val version = GLES30.glGetString(GLES30.GL_VERSION) ?: "?"
        glRendererInfo = "$renderer | $version"
        onGlInfo(glRendererInfo)
        Log.i(TAG, "GL: $glRendererInfo")

        val textures = IntArray(1)
        GLES30.glGenTextures(1, textures, 0)
        cameraTextureId = textures[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId)
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MAG_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_S,
            GLES30.GL_CLAMP_TO_EDGE
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_T,
            GLES30.GL_CLAMP_TO_EDGE
        )

        // Identity until first frame; getTransformMatrix fills this each frame.
        Matrix.setIdentityM(texTransform, 0)

        surfaceTexture = SurfaceTexture(cameraTextureId).also { st ->
            st.setOnFrameAvailableListener {
                frameAvailable.set(true)
            }
            onSurfaceTextureReady(st)
        }

        cameraProgram = ShaderProgram.load(ShaderProgram.CAMERA_VERTEX, ShaderProgram.CAMERA_FRAGMENT)
        solidProgram = ShaderProgram.load(ShaderProgram.SOLID_VERTEX, ShaderProgram.SOLID_FRAGMENT)

        camMvpLoc = GLES30.glGetUniformLocation(cameraProgram, "uMVP")
        camTexMatrixLoc = GLES30.glGetUniformLocation(cameraProgram, "uTexMatrix")
        camTextureLoc = GLES30.glGetUniformLocation(cameraProgram, "uTexture")
        solidMvpLoc = GLES30.glGetUniformLocation(solidProgram, "uMVP")

        buildGeometry()
        ShaderProgram.checkGlError("onSurfaceCreated")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        Log.i(TAG, "Surface changed: ${surfaceWidth}x${surfaceHeight}")
    }

    override fun onDrawFrame(gl: GL10?) {
        if (frameAvailable.compareAndSet(true, false)) {
            surfaceTexture?.updateTexImage()
            val st = FloatArray(16)
            surfaceTexture?.getTransformMatrix(st)

            // Preview use-case is locked to ROTATION_0. Orient for the current
            // display like a normal camera: rotate by -displayDegrees so
            // portrait stays upright and landscape is corrected by ±90°.
            val orient = -CameraOrientation.displayRotationToDegrees(displayRotation)
            appliedOrientationDegrees = orient
            CameraOrientation.composeTextureMatrix(st, orient, texTransform)
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val halfW = surfaceWidth / 2
        val eyeAspect = halfW.toFloat() / surfaceHeight.toFloat()
        val headRot = orientationTracker.rotationMatrix
        val settings = calibration

        GLES30.glViewport(0, 0, halfW, surfaceHeight)
        drawEye(EyeCamera.Eye.LEFT, eyeAspect, headRot, settings)

        GLES30.glViewport(halfW, 0, halfW, surfaceHeight)
        drawEye(EyeCamera.Eye.RIGHT, eyeAspect, headRot, settings)

        frameCount++
        val now = System.nanoTime()
        if (now - lastFpsTime >= 1_000_000_000L) {
            currentFps = frameCount * 1e9f / (now - lastFpsTime)
            frameCount = 0
            lastFpsTime = now
            onFpsUpdate(currentFps)
        }
    }

    private fun drawEye(
        eye: EyeCamera.Eye,
        aspect: Float,
        headRot: FloatArray,
        settings: CalibrationSettings
    ) {
        drawCameraQuad(eye, aspect, settings)
        drawCube(eye, aspect, headRot, settings)
    }

    private fun drawCameraQuad(eye: EyeCamera.Eye, eyeAspect: Float, settings: CalibrationSettings) {
        if (cameraProgram == 0) return

        GLES30.glUseProgram(cameraProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId)
        GLES30.glUniform1i(camTextureLoc, 0)

        // Aspect-correct center-crop after accounting for transform rotation.
        // SurfaceTexture matrix uprights the image; if rotation is 90/270 the
        // effective displayed aspect is swapped relative to the buffer size.
        val buf = cameraBufferSize
        val imageAspect = if (buf != null && buf.height > 0) {
            CameraOrientation.uprightAspectRatio(
                buf.width,
                buf.height,
                appliedOrientationDegrees
            )
        } else {
            16f / 9f
        }

        val (coverX, coverY) = CameraOrientation.coverScale(imageAspect, eyeAspect)
        val userScale = settings.imageScale
        val scaleX = coverX * userScale
        val scaleY = coverY * userScale

        val hOff = when (eye) {
            EyeCamera.Eye.LEFT -> -settings.horizontalAlign + settings.ipdOffset
            EyeCamera.Eye.RIGHT -> settings.horizontalAlign - settings.ipdOffset
        }
        val vOff = settings.verticalAlign

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, hOff, vOff, 0f)
        Matrix.scaleM(modelMatrix, 0, scaleX, scaleY, 1f)

        GLES30.glUniformMatrix4fv(camMvpLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(camTexMatrixLoc, 1, false, texTransform, 0)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, quadBuffer)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, quadTexBuffer)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun drawCube(
        eye: EyeCamera.Eye,
        aspect: Float,
        headRot: FloatArray,
        settings: CalibrationSettings
    ) {
        if (solidProgram == 0) return

        val proj = EyeCamera.projectionMatrix(eye, aspect, settings = settings)
        val eyeOff = EyeCamera.eyeWorldOffset(eye, settings)
        val view = EyeCamera.viewMatrix(headRot, eyeOff, settings.verticalAlign * 0.5f)
        val model = EyeCamera.cubeModelMatrix(settings.virtualDistance)

        Matrix.multiplyMM(mvpMatrix, 0, view, 0, model, 0)
        val temp = FloatArray(16)
        Matrix.multiplyMM(temp, 0, proj, 0, mvpMatrix, 0)
        System.arraycopy(temp, 0, mvpMatrix, 0, 16)

        GLES30.glUseProgram(solidProgram)
        GLES30.glUniformMatrix4fv(solidMvpLoc, 1, false, mvpMatrix, 0)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, cubeVertexBuffer)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 0, cubeColorBuffer)

        GLES30.glDrawElements(
            GLES30.GL_TRIANGLES,
            36,
            GLES30.GL_UNSIGNED_SHORT,
            cubeIndexBuffer
        )

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun buildGeometry() {
        // Fullscreen NDC quad (triangle strip)
        val quad = floatArrayOf(
            -1f, -1f,
             1f, -1f,
            -1f,  1f,
             1f,  1f
        )
        quadBuffer = ByteBuffer.allocateDirect(quad.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(quad)
        quadBuffer.position(0)

        // Base UVs in [0,1]. SurfaceTexture transform matrix maps these to the
        // correctly oriented / cropped sampling coordinates. Do not pre-rotate.
        val tex = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )
        quadTexBuffer = ByteBuffer.allocateDirect(tex.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(tex)
        quadTexBuffer.position(0)

        val verts = floatArrayOf(
            -1f, -1f, 1f,  1f, -1f, 1f,  1f, 1f, 1f,  -1f, 1f, 1f,
            -1f, -1f, -1f,  -1f, 1f, -1f,  1f, 1f, -1f,  1f, -1f, -1f,
            -1f, 1f, -1f,  -1f, 1f, 1f,  1f, 1f, 1f,  1f, 1f, -1f,
            -1f, -1f, -1f,  1f, -1f, -1f,  1f, -1f, 1f,  -1f, -1f, 1f,
            1f, -1f, -1f,  1f, 1f, -1f,  1f, 1f, 1f,  1f, -1f, 1f,
            -1f, -1f, -1f,  -1f, -1f, 1f,  -1f, 1f, 1f,  -1f, 1f, -1f
        )
        cubeVertexBuffer = ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(verts)
        cubeVertexBuffer.position(0)

        val colors = floatArrayOf(
            0.4f, 0.7f, 1f, 1f, 0.4f, 0.7f, 1f, 1f, 0.4f, 0.7f, 1f, 1f, 0.4f, 0.7f, 1f, 1f,
            0.2f, 0.4f, 0.7f, 1f, 0.2f, 0.4f, 0.7f, 1f, 0.2f, 0.4f, 0.7f, 1f, 0.2f, 0.4f, 0.7f, 1f,
            0.9f, 0.9f, 0.95f, 1f, 0.9f, 0.9f, 0.95f, 1f, 0.9f, 0.9f, 0.95f, 1f, 0.9f, 0.9f, 0.95f, 1f,
            0.3f, 0.3f, 0.35f, 1f, 0.3f, 0.3f, 0.35f, 1f, 0.3f, 0.3f, 0.35f, 1f, 0.3f, 0.3f, 0.35f, 1f,
            0.4f, 0.85f, 1f, 1f, 0.4f, 0.85f, 1f, 1f, 0.4f, 0.85f, 1f, 1f, 0.4f, 0.85f, 1f, 1f,
            0.5f, 0.55f, 0.7f, 1f, 0.5f, 0.55f, 0.7f, 1f, 0.5f, 0.55f, 0.7f, 1f, 0.5f, 0.55f, 0.7f, 1f
        )
        cubeColorBuffer = ByteBuffer.allocateDirect(colors.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().put(colors)
        cubeColorBuffer.position(0)

        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3,
            4, 5, 6, 4, 6, 7,
            8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15,
            16, 17, 18, 16, 18, 19,
            20, 21, 22, 20, 22, 23
        )
        cubeIndexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().put(indices)
        cubeIndexBuffer.position(0)
    }

    fun release() {
        surfaceTexture?.setOnFrameAvailableListener(null)
        surfaceTexture?.release()
        surfaceTexture = null
        if (cameraTextureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(cameraTextureId), 0)
            cameraTextureId = 0
        }
        if (cameraProgram != 0) {
            GLES30.glDeleteProgram(cameraProgram)
            cameraProgram = 0
        }
        if (solidProgram != 0) {
            GLES30.glDeleteProgram(solidProgram)
            solidProgram = 0
        }
    }

    fun getSurfaceTexture(): SurfaceTexture? = surfaceTexture
}
