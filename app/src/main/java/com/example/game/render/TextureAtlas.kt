package com.example.game.render

import android.graphics.*
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.core.graphics.createBitmap
import com.example.game.model.FaceExpression

class TextureAtlas {
    var whiteTex = 0
    var checkerTex = 0
    var stripeTex = 0
    var hazardTex = 0
    var conveyorTex = 0
    var iceTex = 0
    var bouncyTex = 0
    var trackTex = 0
    var woodTex = 0
    var shadowTex = 0
    var waterTex = 0
    var balloonTex = 0
    var dauraTex = 0
    val faceTextures = mutableMapOf<FaceExpression, Int>()

    private var warmupStep = 0

    fun initAll() {
        warmupStep = 0
        faceTextures.clear()
        val base = upload(makeSolid(), generateMipmap = false)
        whiteTex = base
        checkerTex = base
        stripeTex = base
        hazardTex = base
        conveyorTex = base
        iceTex = base
        bouncyTex = base
        trackTex = base
        woodTex = base
        shadowTex = base
        waterTex = base
        balloonTex = base
        dauraTex = base
    }

    /** Uploads up to [count] procedural textures per call so Frame 1 never blocks SurfaceSyncGroup. */
    fun stepWarmup(count: Int = 2) {
        if (warmupStep >= 13) return
        repeat(count) {
            when (warmupStep) {
                0 -> stripeTex = upload(makeCandyStripes())
                1 -> trackTex = upload(makeTrackTiles())
                2 -> waterTex = upload(makeWaterRipples())
                3 -> balloonTex = upload(makeBalloonStripes())
                4 -> checkerTex = upload(makeChecker())
                5 -> hazardTex = upload(makeHazardStripes())
                6 -> conveyorTex = upload(makeConveyor())
                7 -> iceTex = upload(makeIce())
                8 -> bouncyTex = upload(makeLilyPad())
                9 -> woodTex = upload(makeWood())
                10 -> shadowTex = upload(makeSoftShadow(), clamp = true, generateMipmap = false)
                11 -> dauraTex = upload(makeDhakaPattern())
                12 -> faceTextures[FaceExpression.HAPPY] = upload(makeFace(FaceExpression.HAPPY), clamp = true, generateMipmap = false)
                else -> return
            }
            warmupStep++
        }
    }

    fun getFaceTexture(expr: FaceExpression): Int {
        faceTextures[expr]?.let { if (it != 0) return it }
        if (warmupStep < 13) return whiteTex
        val id = upload(makeFace(expr), clamp = true, generateMipmap = false)
        if (id != 0) faceTextures[expr] = id
        return if (id != 0) id else (faceTextures[FaceExpression.HAPPY] ?: whiteTex)
    }

    private fun scaledBitmap(logicalSize: Int = 256, draw: (Canvas, Int) -> Unit): Bitmap {
        val outSize = logicalSize / 2
        val bmp = createBitmap(outSize, outSize)
        val c = Canvas(bmp)
        c.scale(0.5f, 0.5f)
        draw(c, logicalSize)
        return bmp
    }

    private fun upload(bmp: Bitmap, clamp: Boolean = false, generateMipmap: Boolean = true): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        if (id == 0) {
            if (!bmp.isRecycled) bmp.recycle()
            return 0
        }
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (generateMipmap) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (clamp) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        if (!bmp.isRecycled) {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            if (generateMipmap) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bmp.recycle()
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return id
    }

    private fun makeSolid(): Bitmap = createBitmap(4, 4).apply {
        eraseColor(Color.WHITE)
    }

    private fun makeChecker(): Bitmap = scaledBitmap(256) { c, size ->
        val p = Paint()
        val cells = 8
        val step = size / cells
        for (y in 0 until cells) {
            for (x in 0 until cells) {
                p.color = if ((x + y) % 2 == 0) Color.WHITE else Color.rgb(34, 24, 62)
                c.drawRect((x * step).toFloat(), (y * step).toFloat(), ((x + 1) * step).toFloat(), ((y + 1) * step).toFloat(), p)
            }
        }
    }

    private fun makeCandyStripes(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(255, 162, 32))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 28f }
        for (i in -size..size * 2 step 64) {
            c.drawLine(i.toFloat(), 0f, (i + size).toFloat(), size.toFloat(), p)
        }
        p.color = Color.argb(120, 255, 46, 147)
        p.strokeWidth = 10f
        for (i in -size..size * 2 step 64) {
            c.drawLine((i + 26).toFloat(), 0f, (i + size + 26).toFloat(), size.toFloat(), p)
        }
    }

    private fun makeHazardStripes(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(255, 214, 0))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 46, 110); strokeWidth = 34f }
        for (i in -size..size * 2 step 64) {
            c.drawLine(i.toFloat(), 0f, (i + size).toFloat(), size.toFloat(), p)
        }
    }

    private fun makeConveyor(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(55, 62, 92))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 215, 0)
            style = Paint.Style.STROKE
            strokeWidth = 20f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (y in 32..size + 64 step 64) {
            val path = Path().apply {
                moveTo(28f, (y + 24).toFloat())
                lineTo(size * 0.5f, (y - 16).toFloat())
                lineTo((size - 28).toFloat(), (y + 24).toFloat())
            }
            c.drawPath(path, p)
        }
    }

    private fun makeIce(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(185, 245, 255))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 255, 255, 255); strokeWidth = 10f }
        c.drawLine(20f, 40f, 180f, 10f, p)
        c.drawLine(40f, 190f, 230f, 90f, p)
        c.drawLine(10f, 120f, 140f, 240f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.argb(90, 0, 175, 225)
        c.drawRect(8f, 8f, (size - 8).toFloat(), (size - 8).toFloat(), p)
    }

    private fun makeLilyPad(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(122, 214, 34))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(255, 82, 162)
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.34f, p)
        p.color = Color.rgb(255, 235, 59)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.44f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(255, 255, 255)
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.10f, p)
    }

    private fun makeTrackTiles(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(245, 250, 255))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 25, 35, 80)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        c.drawRoundRect(6f, 6f, (size - 6).toFloat(), (size - 6).toFloat(), 24f, 24f, p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(26, 255, 255, 255)
        c.drawRoundRect(20f, 20f, (size - 20).toFloat(), (size * 0.44f), 18f, 18f, p)
        // Subtle directional chevron arrows
        p.color = Color.argb(42, 255, 255, 255)
        val path = Path().apply {
            moveTo(96f, 175f)
            lineTo(128f, 130f)
            lineTo(160f, 175f)
            lineTo(142f, 175f)
            lineTo(128f, 152f)
            lineTo(114f, 175f)
            close()
        }
        c.drawPath(path, p)
    }

    private fun makeWood(): Bitmap = scaledBitmap(256) { c, size ->
        c.drawColor(Color.rgb(225, 168, 102))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 4) {
            p.color = if (i % 2 == 0) Color.rgb(212, 149, 86) else Color.rgb(236, 184, 118)
            c.drawRect(0f, (i * 64).toFloat(), size.toFloat(), ((i + 1) * 64).toFloat(), p)
            p.color = Color.rgb(155, 98, 48)
            p.strokeWidth = 4f
            c.drawLine(0f, (i * 64).toFloat(), size.toFloat(), (i * 64).toFloat(), p)
        }
    }

    private fun makeSoftShadow(): Bitmap = scaledBitmap(128) { c, size ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.5f, size * 0.5f, size * 0.48f,
                intArrayOf(Color.argb(135, 18, 14, 48), Color.argb(70, 18, 14, 48), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.48f, p)
    }

    private fun makeWaterRipples(): Bitmap = scaledBitmap(256) { c, _ ->
        c.drawColor(Color.rgb(20, 188, 255))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = Color.argb(85, 210, 252, 255)
        }
        c.drawOval(16f, 24f, 118f, 76f, p)
        c.drawOval(124f, 128f, 236f, 188f, p)
        c.drawOval(28f, 168f, 116f, 224f, p)
        p.color = Color.argb(50, 255, 255, 255)
        c.drawOval(146f, 36f, 226f, 88f, p)
    }

    private fun makeBalloonStripes(): Bitmap = scaledBitmap(256) { c, size ->
        val cols = intArrayOf(
            Color.rgb(255, 46, 147),
            Color.rgb(255, 214, 0),
            Color.rgb(0, 212, 255),
            Color.rgb(124, 77, 255)
        )
        val p = Paint()
        for (i in 0 until 8) {
            p.color = cols[i % cols.size]
            c.drawRect((i * 32).toFloat(), 0f, ((i + 1) * 32).toFloat(), size.toFloat(), p)
        }
    }

    private fun makeDhakaPattern(): Bitmap = scaledBitmap(128) { c, size ->
        c.drawColor(Color.rgb(195, 24, 52))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val step = 32
        for (y in 0 until size step step) {
            for (x in 0 until size step step) {
                p.color = if (((x + y) / step) % 2 == 0) Color.rgb(255, 200, 0) else Color.rgb(0, 168, 120)
                val path = Path().apply {
                    moveTo((x + step * 0.5f), y.toFloat())
                    lineTo((x + step).toFloat(), (y + step * 0.5f))
                    lineTo((x + step * 0.5f), (y + step).toFloat())
                    lineTo(x.toFloat(), (y + step * 0.5f))
                    close()
                }
                c.drawPath(path, p)
            }
        }
    }

    private fun makeFace(expr: FaceExpression): Bitmap = scaledBitmap(256) { c, _ ->
        c.drawColor(Color.TRANSPARENT)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Cream rounded faceplate pill
        p.color = Color.rgb(255, 243, 224)
        c.drawRoundRect(16f, 24f, 240f, 232f, 96f, 96f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f
        p.color = Color.argb(48, 80, 40, 20)
        c.drawRoundRect(16f, 24f, 240f, 232f, 96f, 96f, p)
        p.style = Paint.Style.FILL

        // Rosy cheeks
        p.color = Color.argb(120, 255, 110, 145)
        c.drawOval(40f, 134f, 78f, 158f, p)
        c.drawOval(178f, 134f, 216f, 158f, p)

        val ink = Color.rgb(26, 20, 56)
        when (expr) {
            FaceExpression.HAPPY -> {
                p.color = ink
                c.drawOval(74f, 72f, 108f, 134f, p)
                c.drawOval(148f, 72f, 182f, 134f, p)
                p.color = Color.WHITE
                c.drawCircle(94f, 90f, 10f, p)
                c.drawCircle(168f, 90f, 10f, p)
                p.color = Color.rgb(255, 62, 108)
                c.drawArc(96f, 146f, 160f, 198f, 0f, 180f, true, p)
            }
            FaceExpression.WINK -> {
                p.color = ink
                c.drawOval(74f, 74f, 108f, 136f, p)
                p.color = Color.WHITE
                c.drawCircle(92f, 90f, 9f, p)
                p.color = ink
                p.style = Paint.Style.STROKE
                p.strokeWidth = 12f
                p.strokeCap = Paint.Cap.ROUND
                c.drawArc(144f, 90f, 188f, 128f, 200f, 140f, false, p)
                c.drawArc(94f, 146f, 162f, 194f, 10f, 160f, false, p)
            }
            FaceExpression.SURPRISED -> {
                p.color = ink
                c.drawCircle(88f, 102f, 22f, p)
                c.drawCircle(168f, 102f, 22f, p)
                p.color = Color.WHITE
                c.drawCircle(94f, 94f, 8f, p)
                c.drawCircle(174f, 94f, 8f, p)
                p.color = Color.rgb(255, 55, 95)
                c.drawOval(108f, 144f, 148f, 198f, p)
            }
            FaceExpression.DIZZY -> {
                p.color = ink
                p.style = Paint.Style.STROKE
                p.strokeWidth = 10f
                p.strokeCap = Paint.Cap.ROUND
                // X eyes
                c.drawLine(72f, 84f, 108f, 124f, p)
                c.drawLine(108f, 84f, 72f, 124f, p)
                c.drawLine(148f, 84f, 184f, 124f, p)
                c.drawLine(184f, 84f, 148f, 124f, p)
                // Wavy mouth
                val path = Path().apply {
                    moveTo(86f, 174f)
                    quadTo(106f, 150f, 128f, 174f)
                    quadTo(150f, 198f, 170f, 174f)
                }
                c.drawPath(path, p)
            }
            FaceExpression.DETERMINED -> {
                p.color = ink
                c.drawOval(74f, 86f, 108f, 134f, p)
                c.drawOval(148f, 86f, 182f, 134f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 11f
                p.strokeCap = Paint.Cap.ROUND
                c.drawLine(66f, 68f, 114f, 88f, p)
                c.drawLine(190f, 68f, 142f, 88f, p)
                c.drawArc(96f, 156f, 160f, 196f, 190f, 160f, false, p)
            }
            FaceExpression.LAUGH -> {
                p.color = ink
                p.style = Paint.Style.STROKE
                p.strokeWidth = 12f
                p.strokeCap = Paint.Cap.ROUND
                c.drawArc(68f, 86f, 112f, 132f, 190f, 160f, false, p)
                c.drawArc(144f, 86f, 188f, 132f, 190f, 160f, false, p)
                p.style = Paint.Style.FILL
                p.color = Color.rgb(255, 46, 102)
                c.drawArc(82f, 138f, 174f, 206f, 0f, 180f, true, p)
                p.color = Color.WHITE
                c.drawRect(98f, 138f, 158f, 154f, p)
            }
            FaceExpression.HURT -> {
                p.color = ink
                p.style = Paint.Style.STROKE
                p.strokeWidth = 12f
                p.strokeCap = Paint.Cap.ROUND
                // > < eyes
                c.drawLine(72f, 86f, 108f, 106f, p)
                c.drawLine(108f, 106f, 72f, 126f, p)
                c.drawLine(184f, 86f, 148f, 106f, p)
                c.drawLine(148f, 106f, 184f, 126f, p)
                p.style = Paint.Style.FILL
                p.color = Color.rgb(255, 65, 95)
                c.drawOval(102f, 152f, 154f, 190f, p)
            }
            FaceExpression.COOL -> {
                p.color = ink
                c.drawOval(74f, 84f, 108f, 128f, p)
                c.drawOval(148f, 84f, 182f, 128f, p)
                p.color = Color.WHITE
                c.drawCircle(92f, 96f, 8f, p)
                c.drawCircle(166f, 96f, 8f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 11f
                p.strokeCap = Paint.Cap.ROUND
                c.drawArc(96f, 142f, 168f, 188f, 15f, 120f, false, p)
            }
        }
    }
}
