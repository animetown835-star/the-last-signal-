package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.model.MaterialKind
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

object ProceduralTextures {

  fun createMaterialTextures(): Map<MaterialKind, Int> {
    val map = mutableMapOf<MaterialKind, Int>()
    for (kind in MaterialKind.entries) {
      val bmp = generateBitmap(kind, 128)
      val texId = uploadTexture(bmp)
      bmp.recycle()
      map[kind] = texId
    }
    return map
  }

  private fun uploadTexture(bitmap: Bitmap): Int {
    val ids = IntArray(1)
    GLES30.glGenTextures(1, ids, 0)
    val id = ids[0]
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
    GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
    GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
    return id
  }

  private fun generateBitmap(kind: MaterialKind, size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val rng = Random(kind.ordinal * 9173 + 17)
    val pixels = IntArray(size * size)

    for (y in 0 until size) {
      for (x in 0 until size) {
        val nx = x.toFloat() / size
        val ny = y.toFloat() / size
        val noise = rng.nextInt(-14, 15)
        val wave = (sin(nx * 18f) * sin(ny * 18f) * 8f).toInt()

        val color = when (kind) {
          MaterialKind.FOREST_GROUND -> {
            val baseR = 26 + noise + wave / 2
            val baseG = 34 + noise + wave / 2
            val baseB = 24 + noise / 2
            val patch = if ((x * 7 + y * 13) % 29 == 0) 8 else 0
            Color.rgb(
              (baseR + patch).coerceIn(10, 80),
              (baseG + patch + 4).coerceIn(14, 90),
              (baseB + patch).coerceIn(10, 70)
            )
          }

          MaterialKind.CONCRETE_WALL -> {
            val seam = if (x % 64 < 2 || y % 64 < 2) -18 else 0
            val grime = ((1f - ny) * 14f).toInt()
            val v = (78 + noise / 2 + wave / 2 + seam - grime).coerceIn(28, 128)
            Color.rgb(v, v + 3, v + 7)
          }

          MaterialKind.RUST_METAL -> {
            val panel = if (x % 32 == 0 || y % 64 == 0) -20 else 0
            val rustSpot = if (abs(sin(nx * 11f + ny * 7f)) > 0.78f) 18 else 0
            val r = (64 + noise + rustSpot + panel).coerceIn(20, 120)
            val g = (52 + noise / 2 + rustSpot / 3 + panel).coerceIn(18, 95)
            val b = (48 + noise / 2 + panel).coerceIn(16, 90)
            Color.rgb(r, g, b)
          }

          MaterialKind.LAB_TILE -> {
            val grout = if (x % 32 < 2 || y % 32 < 2) -24 else 0
            val checker = if (((x / 32) + (y / 32)) % 2 == 0) 8 else -6
            val v = (88 + noise / 3 + grout + checker).coerceIn(30, 138)
            Color.rgb(v - 6, v + 4, v + 10)
          }

          MaterialKind.PINE_BARK -> {
            val streak = (sin(nx * 44f) * 12f).toInt()
            val r = (54 + streak + noise / 2).coerceIn(20, 95)
            val g = (38 + streak / 2 + noise / 2).coerceIn(14, 70)
            val b = (28 + noise / 2).coerceIn(10, 55)
            Color.rgb(r, g, b)
          }

          MaterialKind.PINE_NEEDLE -> {
            val twig = (sin(nx * 30f + ny * 25f) * 10f).toInt()
            Color.rgb(
              (18 + noise / 2).coerceIn(8, 45),
              (42 + twig + noise).coerceIn(18, 82),
              (26 + noise / 2).coerceIn(10, 55)
            )
          }

          MaterialKind.EMISSIVE_RED -> Color.rgb(235, 52, 52)
          MaterialKind.EMISSIVE_CYAN -> Color.rgb(65, 228, 212)
          MaterialKind.EMISSIVE_AMBER -> Color.rgb(245, 168, 36)
        }
        pixels[y * size + x] = color
      }
    }

    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }
}
