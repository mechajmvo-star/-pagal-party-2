package com.example.game.render

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.*

class GlMesh(
    val vertices: FloatArray, // interleaved: x,y,z, nx,ny,nz, u,v (stride 8 floats)
    val indices: ShortArray
) {
    private var vbo = 0
    private var ibo = 0
    val indexCount = indices.size

    fun upload() {
        val vb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(vertices)
                position(0)
            }
        val ib: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(indices)
                position(0)
            }
        val bufs = IntArray(2)
        GLES20.glGenBuffers(2, bufs, 0)
        vbo = bufs[0]
        ibo = bufs[1]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, ib, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun draw(posHandle: Int, normHandle: Int, uvHandle: Int) {
        if (vbo == 0 || ibo == 0 || posHandle < 0 || indexCount <= 0) return
        val stride = 8 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, 0)
        if (normHandle >= 0) {
            GLES20.glEnableVertexAttribArray(normHandle)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        }
        if (uvHandle >= 0) {
            GLES20.glEnableVertexAttribArray(uvHandle)
            GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
        }
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
    }
}

object MeshBuilder {

    private class Builder {
        val verts = ArrayList<Float>(512)
        val idx = ArrayList<Short>(512)
        fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, vv: Float): Short {
            val id = (verts.size / 8).toShort()
            verts.add(x); verts.add(y); verts.add(z)
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(u); verts.add(vv)
            return id
        }
        fun tri(a: Short, b: Short, c: Short) {
            idx.add(a); idx.add(b); idx.add(c)
        }
        fun quad(a: Short, b: Short, c: Short, d: Short) {
            tri(a, b, c); tri(a, c, d)
        }
        fun build(): GlMesh = GlMesh(verts.toFloatArray(), idx.toShortArray())
    }

    /** Unit box [-0.5..0.5] on all axes with per-face UV mapping */
    fun createBox(): GlMesh {
        val b = Builder()
        fun face(
            nx: Float, ny: Float, nz: Float,
            p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray
        ) {
            val a = b.v(p0[0], p0[1], p0[2], nx, ny, nz, 0f, 1f)
            val c = b.v(p1[0], p1[1], p1[2], nx, ny, nz, 1f, 1f)
            val d = b.v(p2[0], p2[1], p2[2], nx, ny, nz, 1f, 0f)
            val e = b.v(p3[0], p3[1], p3[2], nx, ny, nz, 0f, 0f)
            b.quad(a, c, d, e)
        }
        // Front (+Z)
        face(0f, 0f, 1f, floatArrayOf(-0.5f, -0.5f, 0.5f), floatArrayOf(0.5f, -0.5f, 0.5f), floatArrayOf(0.5f, 0.5f, 0.5f), floatArrayOf(-0.5f, 0.5f, 0.5f))
        // Back (-Z)
        face(0f, 0f, -1f, floatArrayOf(0.5f, -0.5f, -0.5f), floatArrayOf(-0.5f, -0.5f, -0.5f), floatArrayOf(-0.5f, 0.5f, -0.5f), floatArrayOf(0.5f, 0.5f, -0.5f))
        // Right (+X)
        face(1f, 0f, 0f, floatArrayOf(0.5f, -0.5f, 0.5f), floatArrayOf(0.5f, -0.5f, -0.5f), floatArrayOf(0.5f, 0.5f, -0.5f), floatArrayOf(0.5f, 0.5f, 0.5f))
        // Left (-X)
        face(-1f, 0f, 0f, floatArrayOf(-0.5f, -0.5f, -0.5f), floatArrayOf(-0.5f, -0.5f, 0.5f), floatArrayOf(-0.5f, 0.5f, 0.5f), floatArrayOf(-0.5f, 0.5f, -0.5f))
        // Top (+Y)
        face(0f, 1f, 0f, floatArrayOf(-0.5f, 0.5f, 0.5f), floatArrayOf(0.5f, 0.5f, 0.5f), floatArrayOf(0.5f, 0.5f, -0.5f), floatArrayOf(-0.5f, 0.5f, -0.5f))
        // Bottom (-Y)
        face(0f, -1f, 0f, floatArrayOf(-0.5f, -0.5f, -0.5f), floatArrayOf(0.5f, -0.5f, -0.5f), floatArrayOf(0.5f, -0.5f, 0.5f), floatArrayOf(-0.5f, -0.5f, 0.5f))
        return b.build()
    }

    /** Smooth unit sphere (radius 0.5) */
    fun createSphere(stacks: Int = 14, slices: Int = 18): GlMesh {
        val b = Builder()
        val r = 0.5f
        for (i in 0..stacks) {
            val phi = Math.PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            val v = i.toFloat() / stacks
            for (j in 0..slices) {
                val theta = 2.0 * Math.PI * j / slices
                val sinT = sin(theta).toFloat()
                val cosT = cos(theta).toFloat()
                val nx = sinP * cosT
                val ny = cosP
                val nz = sinP * sinT
                val u = j.toFloat() / slices
                b.v(nx * r, ny * r, nz * r, nx, ny, nz, u, v)
            }
        }
        val row = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * row + j).toShort()
                val c = (a + 1).toShort()
                val d = ((i + 1) * row + j).toShort()
                val e = (d + 1).toShort()
                b.tri(a, c, d)
                b.tri(c, e, d)
            }
        }
        return b.build()
    }

    /** Smooth vertical capsule / cartoon bean torso (height ~1.0, radius ~0.46) */
    fun createCapsule(radius: Float = 0.44f, cylHeight: Float = 0.48f, stacks: Int = 10, slices: Int = 18): GlMesh {
        val b = Builder()
        val halfH = cylHeight * 0.5f
        val total = stacks * 2
        for (i in 0..total) {
            val y: Float
            val rr: Float
            val ny: Float
            val nr: Float
            if (i <= stacks) {
                val a = (Math.PI * 0.5) * (i.toDouble() / stacks) // 0 (top) to pi/2 (equator)
                y = halfH + cos(a).toFloat() * radius
                rr = sin(a).toFloat() * radius
                ny = cos(a).toFloat()
                nr = sin(a).toFloat()
            } else {
                val a = (Math.PI * 0.5) * ((i - stacks).toDouble() / stacks) // 0 (equator) to pi/2 (bottom)
                y = -halfH - sin(a).toFloat() * radius
                rr = cos(a).toFloat() * radius
                ny = -sin(a).toFloat()
                nr = cos(a).toFloat()
            }
            val vv = i.toFloat() / total
            for (j in 0..slices) {
                val t = 2.0 * Math.PI * j / slices
                val ct = cos(t).toFloat()
                val st = sin(t).toFloat()
                b.v(ct * rr, y, st * rr, ct * nr, ny, st * nr, j.toFloat() / slices, vv)
            }
        }
        val row = slices + 1
        for (i in 0 until total) {
            for (j in 0 until slices) {
                val a = (i * row + j).toShort()
                val c = (a + 1).toShort()
                val d = ((i + 1) * row + j).toShort()
                val e = (d + 1).toShort()
                b.tri(a, c, d)
                b.tri(c, e, d)
            }
        }
        return b.build()
    }

    /** Vertical cylinder (radius 0.5, height 1.0) */
    fun createCylinder(slices: Int = 18, topRadius: Float = 0.5f, bottomRadius: Float = 0.5f): GlMesh {
        val b = Builder()
        val halfH = 0.5f
        // Side wall
        val dy = topRadius - bottomRadius
        val nLen = sqrt(1f + dy * dy)
        val nSideY = dy / nLen
        val nSideR = 1f / nLen
        val base = 0
        for (j in 0..slices) {
            val t = 2.0 * Math.PI * j / slices
            val ct = cos(t).toFloat()
            val st = sin(t).toFloat()
            val u = j.toFloat() / slices
            b.v(ct * topRadius, halfH, st * topRadius, ct * nSideR, -nSideY, st * nSideR, u, 0f)
            b.v(ct * bottomRadius, -halfH, st * bottomRadius, ct * nSideR, -nSideY, st * nSideR, u, 1f)
        }
        for (j in 0 until slices) {
            val a = (base + j * 2).toShort()
            val c = (a + 1).toShort()
            val d = (a + 2).toShort()
            val e = (a + 3).toShort()
            b.tri(a, d, c)
            b.tri(d, e, c)
        }
        // Top cap
        val topCenter = b.v(0f, halfH, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        val topStart = b.verts.size / 8
        for (j in 0..slices) {
            val t = 2.0 * Math.PI * j / slices
            val ct = cos(t).toFloat()
            val st = sin(t).toFloat()
            b.v(ct * topRadius, halfH, st * topRadius, 0f, 1f, 0f, 0.5f + ct * 0.5f, 0.5f + st * 0.5f)
        }
        for (j in 0 until slices) {
            b.tri(topCenter, (topStart + j + 1).toShort(), (topStart + j).toShort())
        }
        // Bottom cap
        val botCenter = b.v(0f, -halfH, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
        val botStart = b.verts.size / 8
        for (j in 0..slices) {
            val t = 2.0 * Math.PI * j / slices
            val ct = cos(t).toFloat()
            val st = sin(t).toFloat()
            b.v(ct * bottomRadius, -halfH, st * bottomRadius, 0f, -1f, 0f, 0.5f + ct * 0.5f, 0.5f + st * 0.5f)
        }
        for (j in 0 until slices) {
            b.tri(botCenter, (botStart + j).toShort(), (botStart + j + 1).toShort())
        }
        return b.build()
    }

    /** Torus ring lying flat on XZ plane */
    fun createTorus(majorR: Float = 0.42f, minorR: Float = 0.12f, majorSeg: Int = 20, minorSeg: Int = 10): GlMesh {
        val b = Builder()
        for (i in 0..majorSeg) {
            val u = 2.0 * Math.PI * i / majorSeg
            val cu = cos(u).toFloat()
            val su = sin(u).toFloat()
            for (j in 0..minorSeg) {
                val v = 2.0 * Math.PI * j / minorSeg
                val cv = cos(v).toFloat()
                val sv = sin(v).toFloat()
                val r = majorR + minorR * cv
                val x = r * cu
                val y = minorR * sv
                val z = r * su
                b.v(x, y, z, cv * cu, sv, cv * su, i.toFloat() / majorSeg, j.toFloat() / minorSeg)
            }
        }
        val row = minorSeg + 1
        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                val a = (i * row + j).toShort()
                val c = (a + 1).toShort()
                val d = ((i + 1) * row + j).toShort()
                val e = (d + 1).toShort()
                b.tri(a, c, d)
                b.tri(c, e, d)
            }
        }
        return b.build()
    }

    /** Cone pointing +Y (used for party hats, wizard hats, spikes, mountains) */
    fun createCone(slices: Int = 14): GlMesh = createCylinder(slices = slices, topRadius = 0.01f, bottomRadius = 0.5f)

    /** Hexagonal prism platform for Last Man Standing */
    fun createHexPrism(): GlMesh = createCylinder(slices = 6, topRadius = 0.56f, bottomRadius = 0.52f)

    /** Simple upright rainbow arch / finish gate half-torus */
    fun createArch(radius: Float = 0.5f, tubeR: Float = 0.08f, segs: Int = 16, tubeSeg: Int = 8): GlMesh {
        val b = Builder()
        for (i in 0..segs) {
            val u = Math.PI * i / segs // 0 to pi
            val cu = cos(u).toFloat()
            val su = sin(u).toFloat()
            for (j in 0..tubeSeg) {
                val v = 2.0 * Math.PI * j / tubeSeg
                val cv = cos(v).toFloat()
                val sv = sin(v).toFloat()
                val rr = radius + tubeR * cv
                val x = rr * cu
                val y = rr * su
                val z = tubeR * sv
                b.v(x, y, z, cv * cu, cv * su, sv, i.toFloat() / segs, j.toFloat() / tubeSeg)
            }
        }
        val row = tubeSeg + 1
        for (i in 0 until segs) {
            for (j in 0 until tubeSeg) {
                val a = (i * row + j).toShort()
                val c = (a + 1).toShort()
                val d = ((i + 1) * row + j).toShort()
                val e = (d + 1).toShort()
                b.tri(a, d, c)
                b.tri(d, e, c)
            }
        }
        return b.build()
    }

    /** Flat quad on XZ plane facing +Y (for water, shadow blobs, decals) */
    fun createFlatQuad(): GlMesh {
        val b = Builder()
        val a = b.v(-0.5f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f)
        val c = b.v(0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f)
        val d = b.v(0.5f, 0f, -0.5f, 0f, 1f, 0f, 1f, 0f)
        val e = b.v(-0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f)
        b.quad(a, c, d, e)
        return b.build()
    }

    /** Upright quad on XY plane facing +Z (for character cartoon faceplate decal!) */
    fun createFaceQuad(): GlMesh {
        val b = Builder()
        val a = b.v(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f)
        val c = b.v(0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 1f)
        val d = b.v(0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f)
        val e = b.v(-0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 0f)
        b.quad(a, c, d, e)
        return b.build()
    }
}
