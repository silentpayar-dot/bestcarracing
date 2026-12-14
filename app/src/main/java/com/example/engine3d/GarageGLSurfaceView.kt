package com.example.engine3d

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@SuppressLint("ViewConstructor")
class GarageGLSurfaceView(
    context: Context,
) : GLSurfaceView(context) {

    private val renderer = GarageRenderer()
    private var lastTouchX = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateCarAppearance(
        colorHex: String,
        carId: String,
        underglowHex: String = "#00E5FF",
        spoilerStyle: String = "GT_WING",
    ) {
        renderer.colorHex = colorHex
        renderer.carId = carId
        renderer.underglowHex = underglowHex
        renderer.spoilerStyle = spoilerStyle
        renderer.carScale = when (carId) {
            "titan_nitro" -> 1.06f
            "phantom_r" -> 1.03f
            else -> 1.0f
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> lastTouchX = event.x
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                lastTouchX = event.x
                renderer.manualYaw += dx * 0.45f
            }
        }
        return true
    }

    private class GarageRenderer : GLSurfaceView.Renderer {
        @Volatile var colorHex: String = "#FF2A4B"
        @Volatile var carId: String = "apex_gt"
        @Volatile var underglowHex: String = "#00E5FF"
        @Volatile var spoilerStyle: String = "GT_WING"
        @Volatile var carScale: Float = 1.0f
        @Volatile var manualYaw: Float = 35f

        private lateinit var shader: ShaderProgram
        private lateinit var carRig: CarMeshRig
        private lateinit var turntable: Mesh
        private lateinit var turntableRim: Mesh

        private val projMatrix = FloatArray(16)
        private val viewMatrix = FloatArray(16)
        private val vpMatrix = FloatArray(16)
        private val model = FloatArray(16)
        private val mvp = FloatArray(16)
        private var lastNs = System.nanoTime()

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            shader = ShaderProgram()
            carRig = CarMeshRig()
            turntable = MeshBuilder.createDisc(3.2f, 0.16f)
            turntableRim = MeshBuilder.createDisc(3.38f, 0.08f)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            val aspect = width.toFloat() / height.coerceAtLeast(1)
            Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.5f, 40f)
        }

        override fun onDrawFrame(gl: GL10?) {
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = now
            manualYaw = (manualYaw + 22f * dt) % 360f

            GLES20.glClearColor(0.045f, 0.075f, 0.165f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            Matrix.setLookAtM(viewMatrix, 0, 0f, 2.35f, 6.8f, 0f, 0.65f, 0f, 0f, 1f, 0f)
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            shader.use()
            GLES20.glUniform3f(shader.uLightDirLocation, 0.45f, 0.85f, 0.5f)
            GLES20.glUniform1f(shader.uAmbientLocation, 0.52f)
            GLES20.glUniform3f(shader.uFogColorLocation, 0.045f, 0.075f, 0.165f)
            GLES20.glUniform1f(shader.uFogDensityLocation, 0.01f)

            val ug = parseColorFloat(underglowHex)
            // Neon turntable ring colored by active underglow
            drawPlatform(turntableRim, -0.05f, ug[0], ug[1], ug[2], 0.9f)
            drawPlatform(turntable, 0f, 0.09f, 0.13f, 0.24f, 0f)

            drawSportsCar(
                rig = carRig,
                shader = shader,
                vpMatrix = vpMatrix,
                x = 0f,
                y = 0.08f,
                z = 0f,
                yawDeg = manualYaw,
                paintColor = parseColorFloat(colorHex),
                wheelSpinDeg = 0f,
                steerDeg = 12f,
                braking = false,
                nitroActive = false,
                scale = carScale,
                underglowColor = ug,
                spoilerStyle = spoilerStyle,
                carId = carId,
            )
        }

        private fun drawPlatform(mesh: Mesh, y: Float, r: Float, g: Float, b: Float, emissive: Float) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, 0f, y, 0f)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, model, 0)
            GLES20.glUniformMatrix4fv(shader.uMvpMatrixLocation, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(shader.uModelMatrixLocation, 1, false, model, 0)
            GLES20.glUniform4f(shader.uColorLocation, r, g, b, 1f)
            GLES20.glUniform1f(shader.uEmissiveLocation, emissive)
            mesh.draw(shader)
        }
    }
}
