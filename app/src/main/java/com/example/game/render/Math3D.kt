package com.example.game.render

import android.opengl.Matrix
import kotlin.math.*

object Math3D {
    fun clamp(v: Float, minV: Float, maxV: Float): Float = if (v < minV) minV else if (v > maxV) maxV else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (Math.PI.toFloat() * 2f)
        if (diff > Math.PI.toFloat()) diff -= Math.PI.toFloat() * 2f
        if (diff < -Math.PI.toFloat()) diff += Math.PI.toFloat() * 2f
        return a + diff * t
    }

    fun dist2D(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }

    fun dist3D(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float {
        val dx = ax - bx
        val dy = ay - by
        val dz = az - bz
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun colorToRgb(hex: Long, out: FloatArray) {
        out[0] = ((hex shr 16) and 0xFF) / 255f
        out[1] = ((hex shr 8) and 0xFF) / 255f
        out[2] = (hex and 0xFF) / 255f
    }

    fun projectPoint(
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        vpMatrix: FloatArray,
        outNormXY: FloatArray
    ): Boolean {
        val x = vpMatrix[0] * worldX + vpMatrix[4] * worldY + vpMatrix[8] * worldZ + vpMatrix[12]
        val y = vpMatrix[1] * worldX + vpMatrix[5] * worldY + vpMatrix[9] * worldZ + vpMatrix[13]
        val z = vpMatrix[2] * worldX + vpMatrix[6] * worldY + vpMatrix[10] * worldZ + vpMatrix[14]
        val w = vpMatrix[3] * worldX + vpMatrix[7] * worldY + vpMatrix[11] * worldZ + vpMatrix[15]
        if (w <= 0.1f) return false
        val ndcX = x / w
        val ndcY = y / w
        val ndcZ = z / w
        if (ndcZ < -1f || ndcZ > 1f || ndcX < -1.15f || ndcX > 1.15f || ndcY < -1.15f || ndcY > 1.15f) return false
        outNormXY[0] = (ndcX + 1f) * 0.5f
        outNormXY[1] = (1f - ndcY) * 0.5f
        return true
    }

    fun setTransform(
        m: FloatArray,
        tx: Float, ty: Float, tz: Float,
        rxDeg: Float = 0f, ryDeg: Float = 0f, rzDeg: Float = 0f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f
    ) {
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, tx, ty, tz)
        if (ryDeg != 0f) Matrix.rotateM(m, 0, ryDeg, 0f, 1f, 0f)
        if (rxDeg != 0f) Matrix.rotateM(m, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(m, 0, rzDeg, 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(m, 0, sx, sy, sz)
    }
}
