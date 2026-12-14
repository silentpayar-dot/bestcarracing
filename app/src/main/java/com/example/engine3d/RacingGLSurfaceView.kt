package com.example.engine3d

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.GraphicsQuality
import com.example.model.TrackId
import com.example.model.WeatherMode
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

class RacingGLSurfaceView(
    context: Context,
    private val physics: RacePhysicsEngine,
    private val quality: GraphicsQuality,
    private val onSoundTelemetry: (speedKmh: Float, nitroActive: Boolean) -> Unit,
) : GLSurfaceView(context) {

    private val renderer: RaceRenderer

    init {
        setEGLContextClientVersion(2)
        renderer = RaceRenderer(physics, quality, onSoundTelemetry)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

internal class CarMeshRig {
    val body = MeshBuilder.createBox(1.85f, 0.46f, 4.15f)
    val hood = MeshBuilder.createWedge(1.76f, 0.26f, 1.35f)
    val cabin = MeshBuilder.createBox(1.44f, 0.44f, 1.85f)
    val spoiler = MeshBuilder.createBox(1.78f, 0.08f, 0.34f)
    val twinWingTop = MeshBuilder.createBox(1.94f, 0.07f, 0.42f)
    val lipSpoiler = MeshBuilder.createBox(1.66f, 0.08f, 0.20f)
    val strut = MeshBuilder.createBox(0.1f, 0.24f, 0.14f)
    val wheel = MeshBuilder.createWheel(0.36f, 0.28f)
    val lightBar = MeshBuilder.createBox(0.38f, 0.12f, 0.08f)
    val flame = MeshBuilder.createCone(0.15f, 1.15f)
    val underglow = MeshBuilder.createBox(2.04f, 0.03f, 4.35f)
}

internal fun drawSportsCar(
    rig: CarMeshRig,
    shader: ShaderProgram,
    vpMatrix: FloatArray,
    x: Float,
    y: Float,
    z: Float,
    yawDeg: Float,
    paintColor: FloatArray,
    wheelSpinDeg: Float,
    steerDeg: Float,
    braking: Boolean,
    nitroActive: Boolean,
    scale: Float = 1f,
    underglowColor: FloatArray? = null,
    spoilerStyle: String = "GT_WING",
    carId: String = "apex_gt",
) {
    val model = FloatArray(16)
    val mvp = FloatArray(16)
    val (sxCar, syCar, szCar) = when (carId) {
        "vortex_v8" -> Triple(1.02f, 0.98f, 1.02f)
        "solaris_hyper" -> Triple(1.05f, 0.94f, 1.05f)
        "phantom_r" -> Triple(1.07f, 0.91f, 1.06f)
        "titan_nitro" -> Triple(1.10f, 0.96f, 1.08f)
        else -> Triple(1.0f, 1.0f, 1.0f)
    }

    fun drawPart(
        mesh: Mesh,
        lx: Float, ly: Float, lz: Float,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, scale * sxCar, scale * syCar, scale * szCar)
        Matrix.translateM(model, 0, lx, ly, lz)
        if (ry != 0f) Matrix.rotateM(model, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(model, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(model, 0, rz, 0f, 0f, 1f)
        Matrix.multiplyMM(mvp, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrixLocation, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrixLocation, 1, false, model, 0)
        GLES20.glUniform4f(shader.uColorLocation, r, g, b, a)
        GLES20.glUniform1f(shader.uEmissiveLocation, emissive)
        mesh.draw(shader)
    }

    // Neon ground underglow pad
    if (underglowColor != null) {
        drawPart(
            rig.underglow,
            0f, 0.04f, 0f,
            r = underglowColor[0],
            g = underglowColor[1],
            b = underglowColor[2],
            a = 0.85f,
            emissive = 1.05f,
        )
    }

    // Main lower chassis
    drawPart(rig.body, 0f, 0.48f, 0f, r = paintColor[0], g = paintColor[1], b = paintColor[2])
    // Sloped front hood (+Z is rear in OpenGL camera looking toward -Z; car nose is -Z!)
    drawPart(rig.hood, 0f, 0.72f, -1.38f, r = paintColor[0] * 0.95f, g = paintColor[1] * 0.95f, b = paintColor[2] * 0.95f)
    // Tinted glass canopy
    drawPart(rig.cabin, 0f, 0.88f, 0.15f, r = 0.08f, g = 0.13f, b = 0.22f, emissive = 0.12f)

    // Customizable Aero Spoiler
    when (spoilerStyle) {
        "STOCK" -> {
            drawPart(rig.lipSpoiler, 0f, 0.77f, 1.94f, r = paintColor[0] * 0.85f, g = paintColor[1] * 0.85f, b = paintColor[2] * 0.85f)
        }
        "HYPER_CARBON" -> {
            drawPart(rig.spoiler, 0f, 0.95f, 1.80f, r = 0.08f, g = 0.09f, b = 0.12f)
            drawPart(rig.twinWingTop, 0f, 1.12f, 1.86f, r = 0.12f, g = 0.14f, b = 0.18f)
            drawPart(rig.strut, -0.60f, 0.89f, 1.82f, r = 0.16f, g = 0.18f, b = 0.22f)
            drawPart(rig.strut, 0.60f, 0.89f, 1.82f, r = 0.16f, g = 0.18f, b = 0.22f)
            val ug = underglowColor ?: floatArrayOf(0f, 0.9f, 1f)
            drawPart(rig.strut, -0.96f, 1.10f, 1.86f, r = ug[0], g = ug[1], b = ug[2], emissive = 0.8f)
            drawPart(rig.strut, 0.96f, 1.10f, 1.86f, r = ug[0], g = ug[1], b = ug[2], emissive = 0.8f)
        }
        else -> {
            drawPart(rig.spoiler, 0f, 1.02f, 1.82f, r = 0.09f, g = 0.1f, b = 0.13f)
            drawPart(rig.strut, -0.55f, 0.84f, 1.82f, r = 0.15f, g = 0.16f, b = 0.2f)
            drawPart(rig.strut, 0.55f, 0.84f, 1.82f, r = 0.15f, g = 0.16f, b = 0.2f)
        }
    }

    // Front headlights (-Z face)
    drawPart(rig.lightBar, -0.64f, 0.56f, -2.08f, r = 0.75f, g = 0.96f, b = 1f, emissive = 0.95f)
    drawPart(rig.lightBar, 0.64f, 0.56f, -2.08f, r = 0.75f, g = 0.96f, b = 1f, emissive = 0.95f)

    // Rear taillights (+Z face) - bright red when braking
    val brakeGlow = if (braking) 1.35f else 0.7f
    drawPart(rig.lightBar, -0.62f, 0.58f, 2.08f, r = 1f, g = 0.08f, b = 0.16f, emissive = brakeGlow)
    drawPart(rig.lightBar, 0.62f, 0.58f, 2.08f, r = 1f, g = 0.08f, b = 0.16f, emissive = brakeGlow)

    // 4 wheels
    drawPart(rig.wheel, -0.96f, 0.36f, -1.25f, rx = -wheelSpinDeg, ry = -steerDeg, r = 0.1f, g = 0.1f, b = 0.12f)
    drawPart(rig.wheel, 0.96f, 0.36f, -1.25f, rx = -wheelSpinDeg, ry = -steerDeg, r = 0.1f, g = 0.1f, b = 0.12f)
    drawPart(rig.wheel, -0.96f, 0.36f, 1.28f, rx = -wheelSpinDeg, r = 0.1f, g = 0.1f, b = 0.12f)
    drawPart(rig.wheel, 0.96f, 0.36f, 1.28f, rx = -wheelSpinDeg, r = 0.1f, g = 0.1f, b = 0.12f)

    // Twin neon blue nitro flames
    if (nitroActive) {
        drawPart(rig.flame, -0.36f, 0.42f, 2.12f, r = 0.15f, g = 0.78f, b = 1f, emissive = 1.4f)
        drawPart(rig.flame, 0.36f, 0.42f, 2.12f, r = 0.15f, g = 0.78f, b = 1f, emissive = 1.4f)
    }
}

internal fun parseColorFloat(hex: String): FloatArray {
    return try {
        val c = Color.parseColor(hex)
        floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
    } catch (_: Exception) {
        floatArrayOf(1f, 0.16f, 0.29f)
    }
}

private class RaceRenderer(
    private val physics: RacePhysicsEngine,
    private val quality: GraphicsQuality,
    private val onSoundTelemetry: (Float, Boolean) -> Unit,
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var carRig: CarMeshRig
    private lateinit var roadTile: Mesh
    private lateinit var stripe: Mesh
    private lateinit var curb: Mesh
    private lateinit var rail: Mesh
    private lateinit var propBox: Mesh
    private lateinit var archTop: Mesh
    private lateinit var rainStreak: Mesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var aspect = 1.77f
    private var smoothFov = 62f
    private var smoothCamX = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        shader = ShaderProgram()
        carRig = CarMeshRig()
        roadTile = MeshBuilder.createBox(14.5f, 0.2f, 12.2f)
        stripe = MeshBuilder.createBox(0.28f, 0.03f, 5.5f)
        curb = MeshBuilder.createBox(0.95f, 0.14f, 6.0f)
        rail = MeshBuilder.createBox(0.25f, 0.85f, 12.2f)
        propBox = MeshBuilder.createBox(1f, 1f, 1f)
        archTop = MeshBuilder.createBox(16.5f, 1.3f, 1.2f)
        rainStreak = MeshBuilder.createBox(0.03f, 1.1f, 0.03f)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = (width.toFloat() / height.coerceAtLeast(1)).coerceAtLeast(0.5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        val (player, opponents) = physics.step(dt)
        onSoundTelemetry(player.speedKmh, player.nitroActive)

        // Atmosphere & lighting based on track + weather
        val (skyR, skyG, skyB, ambient) = when (physics.weatherMode) {
            WeatherMode.NIGHT -> listOf(0.03f, 0.05f, 0.13f, 0.42f)
            WeatherMode.RAIN -> listOf(0.07f, 0.11f, 0.18f, 0.48f)
            WeatherMode.SUNSET -> listOf(0.28f, 0.13f, 0.22f, 0.56f)
            WeatherMode.DAY -> when (physics.trackId) {
                TrackId.DESERT_ROAD -> listOf(0.22f, 0.36f, 0.58f, 0.62f)
                TrackId.NIGHT_CITY -> listOf(0.04f, 0.07f, 0.16f, 0.45f)
                else -> listOf(0.11f, 0.23f, 0.48f, 0.58f)
            }
        }
        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val targetFov = 60f + (player.speedKmh / 350f) * 14f + (if (player.nitroActive) 8f else 0f)
        smoothFov += (targetFov - smoothFov) * 6f * dt
        Matrix.perspectiveM(projMatrix, 0, smoothFov, aspect, 0.5f, quality.drawDistance)

        val playerX = player.lateralOffset * 5.8f
        smoothCamX += (playerX - smoothCamX) * 7f * dt
        val camY = 3.15f + (if (player.nitroActive) ((now % 3) - 1) * 0.03f else 0f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamX * 0.85f, camY, 7.6f,
            smoothCamX, 1.0f, -22f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        shader.use()
        GLES20.glUniform3f(shader.uLightDirLocation, 0.35f, 0.88f, 0.3f)
        GLES20.glUniform1f(shader.uAmbientLocation, ambient)
        GLES20.glUniform3f(shader.uFogColorLocation, skyR, skyG, skyB)
        GLES20.glUniform1f(shader.uFogDensityLocation, 1.0f / (quality.drawDistance * 0.85f))

        // Render road segments ahead and slightly behind camera
        val segLength = 12f
        val segmentCount = (quality.drawDistance / segLength).toInt().coerceIn(14, 38)
        val baseSegIndex = (player.distanceMeters / segLength).toInt()
        val frac = player.distanceMeters - baseSegIndex * segLength

        for (i in -1 until segmentCount) {
            val segIdx = baseSegIndex + i
            val zPos = -(i * segLength - frac)
            val worldDist = segIdx * segLength
            val curveOffset = (physics.curveAt(worldDist) - physics.curveAt(player.distanceMeters)) * (i * 0.55f)
            val elevOffset = (physics.elevationAt(worldDist) - physics.elevationAt(player.distanceMeters)) * 0.25f

            // Asphalt road tile
            val asphaltColor = if (physics.weatherMode == WeatherMode.NIGHT || physics.trackId == TrackId.NIGHT_CITY) {
                floatArrayOf(0.11f, 0.13f, 0.19f)
            } else {
                floatArrayOf(0.17f, 0.19f, 0.23f)
            }
            drawWorldMesh(roadTile, curveOffset, elevOffset - 0.1f, zPos, 1f, 1f, 1f, asphaltColor[0], asphaltColor[1], asphaltColor[2], 0f)

            // Center dashed stripes
            if (segIdx % 2 == 0) {
                drawWorldMesh(stripe, curveOffset - 2.3f, elevOffset + 0.02f, zPos, 1f, 1f, 1f, 0.95f, 0.96f, 1f, 0.2f)
                drawWorldMesh(stripe, curveOffset + 2.3f, elevOffset + 0.02f, zPos, 1f, 1f, 1f, 0.95f, 0.96f, 1f, 0.2f)
            }

            // Alternating red/white rumble curbs
            val curbRed = segIdx % 2 == 0
            val cr = if (curbRed) 0.96f else 0.92f
            val cg = if (curbRed) 0.15f else 0.94f
            val cb = if (curbRed) 0.24f else 0.98f
            drawWorldMesh(curb, curveOffset - 7.3f, elevOffset + 0.02f, zPos, 1f, 1f, 1f, cr, cg, cb, 0.1f)
            drawWorldMesh(curb, curveOffset + 7.3f, elevOffset + 0.02f, zPos, 1f, 1f, 1f, cr, cg, cb, 0.1f)

            // Guardrails with neon strips on City/Night tracks
            val neonTrack = physics.trackId == TrackId.CITY_HIGHWAY || physics.trackId == TrackId.NIGHT_CITY
            drawWorldMesh(
                rail, curveOffset - 8.1f, elevOffset + 0.45f, zPos, 1f, 1f, 1f,
                if (neonTrack) 0.05f else 0.45f,
                if (neonTrack) 0.72f else 0.48f,
                if (neonTrack) 0.98f else 0.52f,
                if (neonTrack) 0.55f else 0f,
            )
            drawWorldMesh(
                rail, curveOffset + 8.1f, elevOffset + 0.45f, zPos, 1f, 1f, 1f,
                if (neonTrack) 0.95f else 0.45f,
                if (neonTrack) 0.18f else 0.48f,
                if (neonTrack) 0.35f else 0.52f,
                if (neonTrack) 0.55f else 0f,
            )

            // Scenery props every 2 segments
            if (segIdx % 2 == 0) {
                drawSceneryProp(segIdx, curveOffset, elevOffset, zPos)
            }

            // Finish / Checkpoint Arch every 35 segments
            if (segIdx.mod(36) == 0) {
                drawWorldMesh(propBox, curveOffset - 8.2f, elevOffset + 3.2f, zPos, 0.8f, 6.4f, 0.8f, 0.9f, 0.75f, 0.15f, 0.3f)
                drawWorldMesh(propBox, curveOffset + 8.2f, elevOffset + 3.2f, zPos, 0.8f, 6.4f, 0.8f, 0.9f, 0.75f, 0.15f, 0.3f)
                drawWorldMesh(archTop, curveOffset, elevOffset + 6.3f, zPos, 1f, 1f, 1f, 0.05f, 0.82f, 1f, 0.8f)
            }
        }

        // Draw Opponent Cars (Real multiplayer players OR labeled AI Bots)
        val trackLen = physics.trackId.lengthMeters
        opponents.forEach { opp ->
            var dz = opp.distanceMeters - player.distanceMeters
            if (dz > trackLen * 0.5f) dz -= trackLen
            if (dz < -trackLen * 0.5f) dz += trackLen
            if (dz in -15f..quality.drawDistance) {
                val oppZ = -dz
                val oppX = opp.lateralOffset * 5.8f
                val oppCurve = (physics.curveAt(opp.distanceMeters) - physics.curveAt(player.distanceMeters)) * (dz / 20f)
                drawSportsCar(
                    rig = carRig,
                    shader = shader,
                    vpMatrix = vpMatrix,
                    x = oppX + oppCurve,
                    y = 0f,
                    z = oppZ,
                    yawDeg = 0f,
                    paintColor = parseColorFloat(opp.colorHex),
                    wheelSpinDeg = opp.wheelSpinDeg,
                    steerDeg = 0f,
                    braking = opp.braking,
                    nitroActive = opp.nitroActive,
                    underglowColor = parseColorFloat(opp.underglowHex),
                    spoilerStyle = opp.spoilerStyle,
                    carId = opp.carId,
                )
            }
        }

        // Draw Player Car in foreground
        drawSportsCar(
            rig = carRig,
            shader = shader,
            vpMatrix = vpMatrix,
            x = playerX,
            y = 0f,
            z = 0f,
            yawDeg = -player.steerAngle * 0.7f,
            paintColor = parseColorFloat(player.colorHex),
            wheelSpinDeg = player.wheelSpinDeg,
            steerDeg = player.steerAngle,
            braking = player.braking,
            nitroActive = player.nitroActive,
            underglowColor = parseColorFloat(player.underglowHex),
            spoilerStyle = player.spoilerStyle,
            carId = player.carId,
        )

        // Rain weather streaks
        if (physics.weatherMode == WeatherMode.RAIN && quality.particlesEnabled) {
            val phase = ((now / 1_000_000L) % 1000L) / 1000f
            for (r in 0 until 26) {
                val rx = ((r * 37) % 18) - 9f
                val ry = 8f - ((phase * 14f + r * 0.7f) % 9f)
                val rz = -((r * 13) % 30).toFloat()
                drawWorldMesh(rainStreak, rx, ry, rz, 1f, 1f, 1f, 0.65f, 0.85f, 1f, 0.6f)
            }
        }
    }

    private fun drawSceneryProp(segIdx: Int, curveOffset: Float, elevOffset: Float, zPos: Float) {
        when (physics.trackId) {
            TrackId.CITY_HIGHWAY, TrackId.NIGHT_CITY -> {
                val hL = 10f + (abs(segIdx * 7) % 16)
                val hR = 11f + (abs(segIdx * 11) % 18)
                drawWorldMesh(propBox, curveOffset - 15.5f, elevOffset + hL * 0.5f, zPos, 7.5f, hL, 8.5f, 0.09f, 0.13f, 0.25f, 0.12f)
                drawWorldMesh(propBox, curveOffset + 15.5f, elevOffset + hR * 0.5f, zPos, 7.5f, hR, 8.5f, 0.11f, 0.15f, 0.28f, 0.12f)
                // Neon rooftop accent
                drawWorldMesh(propBox, curveOffset - 15.5f, elevOffset + hL + 0.4f, zPos, 7.6f, 0.6f, 8.6f, 0f, 0.88f, 1f, 0.9f)
                drawWorldMesh(propBox, curveOffset + 15.5f, elevOffset + hR + 0.4f, zPos, 7.6f, 0.6f, 8.6f, 1f, 0.18f, 0.35f, 0.9f)
            }
            TrackId.DESERT_ROAD -> {
                val h = 5f + (abs(segIdx * 5) % 9)
                drawWorldMesh(propBox, curveOffset - 17f, elevOffset + h * 0.5f, zPos, 9f, h, 9f, 0.72f, 0.34f, 0.18f, 0f)
                drawWorldMesh(propBox, curveOffset + 17f, elevOffset + h * 0.4f, zPos, 8f, h * 0.8f, 8f, 0.68f, 0.31f, 0.16f, 0f)
                // Saguaro cacti near shoulder
                drawWorldMesh(propBox, curveOffset - 10.6f, elevOffset + 1.4f, zPos, 0.6f, 2.8f, 0.6f, 0.16f, 0.55f, 0.22f, 0f)
                drawWorldMesh(propBox, curveOffset + 10.6f, elevOffset + 1.2f, zPos, 0.6f, 2.4f, 0.6f, 0.18f, 0.58f, 0.24f, 0f)
            }
            TrackId.MOUNTAIN_TRACK -> {
                val h = 8f + (abs(segIdx * 9) % 12)
                drawWorldMesh(propBox, curveOffset - 14.5f, elevOffset + h * 0.5f, zPos, 5.5f, h, 5.5f, 0.12f, 0.42f, 0.2f, 0f)
                drawWorldMesh(propBox, curveOffset + 14.5f, elevOffset + h * 0.5f, zPos, 5.5f, h, 5.5f, 0.14f, 0.46f, 0.22f, 0f)
                // Alpine snow-capped rock ridge behind pines
                drawWorldMesh(propBox, curveOffset - 22f, elevOffset + 7.5f, zPos, 9f, 15f, 10f, 0.42f, 0.48f, 0.58f, 0f)
                drawWorldMesh(propBox, curveOffset - 22f, elevOffset + 15.8f, zPos, 7.5f, 2.2f, 8.5f, 0.92f, 0.96f, 1f, 0.1f)
            }
        }
    }

    private fun drawWorldMesh(
        mesh: Mesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float,
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrixLocation, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrixLocation, 1, false, model, 0)
        GLES20.glUniform4f(shader.uColorLocation, r, g, b, 1f)
        GLES20.glUniform1f(shader.uEmissiveLocation, emissive)
        mesh.draw(shader)
    }
}
