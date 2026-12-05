package com.feathertech.sparkvision.core.renderer

import android.opengl.GLES30
import android.util.Log

object ShaderProgram {
    private const val TAG = "SparkShader"

    // External OES camera texture vertex shader
    const val CAMERA_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        uniform mat4 uTexMatrix;
        layout(location = 0) in vec4 aPosition;
        layout(location = 1) in vec2 aTexCoord;
        out vec2 vTexCoord;
        void main() {
            gl_Position = uMVP * aPosition;
            vec4 tc = uTexMatrix * vec4(aTexCoord, 0.0, 1.0);
            vTexCoord = tc.xy;
        }
    """

    const val CAMERA_FRAGMENT = """
        #version 300 es
        #extension GL_OES_EGL_image_external_essl3 : require
        precision mediump float;
        uniform samplerExternalOES uTexture;
        in vec2 vTexCoord;
        out vec4 fragColor;
        void main() {
            fragColor = texture(uTexture, vTexCoord);
        }
    """

    // Simple colored geometry (cube / panel)
    const val SOLID_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        layout(location = 0) in vec4 aPosition;
        layout(location = 1) in vec4 aColor;
        out vec4 vColor;
        void main() {
            gl_Position = uMVP * aPosition;
            vColor = aColor;
        }
    """

    const val SOLID_FRAGMENT = """
        #version 300 es
        precision mediump float;
        in vec4 vColor;
        out vec4 fragColor;
        void main() {
            fragColor = vColor;
        }
    """

    fun load(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        if (vs == 0 || fs == 0) return 0

        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            Log.e(TAG, "Program link failed: $log")
            GLES30.glDeleteProgram(program)
            return 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed: $log")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    fun checkGlError(op: String) {
        var error = GLES30.glGetError()
        while (error != GLES30.GL_NO_ERROR) {
            Log.e(TAG, "$op: glError 0x${Integer.toHexString(error)}")
            error = GLES30.glGetError()
        }
    }
}
