package com.example.engine3d

import android.opengl.GLES20

class ShaderProgram {
    val programId: Int
    val aPositionLocation: Int
    val aNormalLocation: Int
    val uMvpMatrixLocation: Int
    val uModelMatrixLocation: Int
    val uColorLocation: Int
    val uLightDirLocation: Int
    val uAmbientLocation: Int
    val uEmissiveLocation: Int
    val uFogColorLocation: Int
    val uFogDensityLocation: Int

    init {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vertexShader)
            GLES20.glAttachShader(prog, fragmentShader)
            GLES20.glLinkProgram(prog)
        }
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        aPositionLocation = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormalLocation = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvpMatrixLocation = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrixLocation = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColorLocation = GLES20.glGetUniformLocation(programId, "uColor")
        uLightDirLocation = GLES20.glGetUniformLocation(programId, "uLightDir")
        uAmbientLocation = GLES20.glGetUniformLocation(programId, "uAmbient")
        uEmissiveLocation = GLES20.glGetUniformLocation(programId, "uEmissive")
        uFogColorLocation = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensityLocation = GLES20.glGetUniformLocation(programId, "uFogDensity")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldNormal;
            varying float vViewDepth;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vec4 clipPos = uMvpMatrix * vec4(aPosition, 1.0);
                vViewDepth = clipPos.w;
                gl_Position = clipPos;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform float uAmbient;
            uniform float uEmissive;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            varying vec3 vWorldNormal;
            varying float vViewDepth;
            void main() {
                vec3 n = normalize(vWorldNormal);
                vec3 l = normalize(uLightDir);
                float diff = max(dot(n, l), 0.0);
                float rim = pow(1.0 - max(abs(n.y), 0.0), 2.0) * 0.22;
                float lighting = clamp(uAmbient + diff * 0.72 + rim + uEmissive, 0.0, 1.6);
                vec3 litColor = uColor.rgb * lighting;
                float fogFactor = clamp(exp(-pow(max(vViewDepth, 0.0) * uFogDensity, 1.6)), 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, litColor, fogFactor);
                gl_FragColor = vec4(finalRgb, uColor.a);
            }
        """
    }
}
