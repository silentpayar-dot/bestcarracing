package com.example.engine3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 6
    private val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun draw(shader: ShaderProgram) {
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPositionLocation)
        GLES20.glVertexAttribPointer(shader.aPositionLocation, 3, GLES20.GL_FLOAT, false, 24, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormalLocation)
        GLES20.glVertexAttribPointer(shader.aNormalLocation, 3, GLES20.GL_FLOAT, false, 24, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

object MeshBuilder {
    fun createBox(sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): Mesh {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val list = ArrayList<Float>(36 * 6)
        // Front (+Z)
        addQuad(list, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(list, hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
        // Top (+Y)
        addQuad(list, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(list, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
        // Right (+X)
        addQuad(list, hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
        // Left (-X)
        addQuad(list, -hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
        return Mesh(list.toFloatArray())
    }

    /**
     * Sloped aerodynamic wedge for supercar nose/windshield.
     */
    fun createWedge(sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): Mesh {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val list = ArrayList<Float>(24 * 6)
        // Bottom
        addQuad(list, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)
        // Back vertical (+Z)
        addQuad(list, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
        // Sloped top
        addQuad(list, -hx, -hy, -hz, hx, -hy, -hz, hx, hy, hz, -hx, hy, hz, 0f, 0.707f, -0.707f)
        // Sides
        addTri(list, hx, -hy, -hz, hx, -hy, hz, hx, hy, hz, 1f, 0f, 0f)
        addTri(list, -hx, -hy, hz, -hx, -hy, -hz, -hx, hy, hz, -1f, 0f, 0f)
        return Mesh(list.toFloatArray())
    }

    /**
     * Cylinder oriented along X-axis for car wheels.
     */
    fun createWheel(radius: Float = 0.36f, width: Float = 0.28f, segments: Int = 14): Mesh {
        val hx = width * 0.5f
        val list = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val y0 = cos(a0) * radius
            val z0 = sin(a0) * radius
            val y1 = cos(a1) * radius
            val z1 = sin(a1) * radius
            val ny = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            // Tread
            addQuad(list, -hx, y0, z0, hx, y0, z0, hx, y1, z1, -hx, y1, z1, 0f, ny, nz)
            // Outer cap (+X)
            addTri(list, hx, 0f, 0f, hx, y0, z0, hx, y1, z1, 1f, 0f, 0f)
            // Inner cap (-X)
            addTri(list, -hx, 0f, 0f, -hx, y1, z1, -hx, y0, z0, -1f, 0f, 0f)
        }
        return Mesh(list.toFloatArray())
    }

    /**
     * Vertical disc/cylinder for garage turntable platform.
     */
    fun createDisc(radius: Float = 3.2f, height: Float = 0.16f, segments: Int = 28): Mesh {
        val hy = height * 0.5f
        val list = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val x0 = cos(a0) * radius
            val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius
            val z1 = sin(a1) * radius
            addTri(list, 0f, hy, 0f, x0, hy, z0, x1, hy, z1, 0f, 1f, 0f)
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            addQuad(list, x0, -hy, z0, x1, -hy, z1, x1, hy, z1, x0, hy, z0, nx, 0f, nz)
        }
        return Mesh(list.toFloatArray())
    }

    /**
     * Cone pointing along +Z for nitro exhaust flames.
     */
    fun createCone(radius: Float = 0.16f, length: Float = 1.2f, segments: Int = 10): Mesh {
        val list = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val x0 = cos(a0) * radius
            val y0 = sin(a0) * radius
            val x1 = cos(a1) * radius
            val y1 = sin(a1) * radius
            val nx = cos((a0 + a1) * 0.5f)
            val ny = sin((a0 + a1) * 0.5f)
            addTri(list, x0, y0, 0f, x1, y1, 0f, 0f, 0f, length, nx, ny, 0.3f)
        }
        return Mesh(list.toFloatArray())
    }

    private fun addQuad(
        list: MutableList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
    ) {
        addTri(list, x0, y0, z0, x1, y1, z1, x2, y2, z2, nx, ny, nz)
        addTri(list, x0, y0, z0, x2, y2, z2, x3, y3, z3, nx, ny, nz)
    }

    private fun addTri(
        list: MutableList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        nx: Float, ny: Float, nz: Float,
    ) {
        list.add(x0); list.add(y0); list.add(z0); list.add(nx); list.add(ny); list.add(nz)
        list.add(x1); list.add(y1); list.add(z1); list.add(nx); list.add(ny); list.add(nz)
        list.add(x2); list.add(y2); list.add(z2); list.add(nx); list.add(ny); list.add(nz)
    }
}
