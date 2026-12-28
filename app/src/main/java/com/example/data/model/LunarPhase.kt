package com.example.data.model

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * Pure-Kotlin astronomical lunar phase helper (minSdk 24 compatible).
 * Uses the mean synodic month (29.530588853 days) anchored to the J2000 reference
 * New Moon (2000-01-06 18:14:00 UTC) so the rendered moon matches the current date.
 */
object LunarPhase {

  // 2000-01-06T18:14:00Z in epoch milliseconds
  private const val REF_NEW_MOON_MS = 947_182_440_000L
  private const val SYNODIC_MONTH_MS = 29.530588853 * 86_400_000.0

  /**
   * Returns lunar phase fraction in [0.0, 1.0):
   * - 0.00: New Moon (Yeni Ay)
   * - 0.25: First Quarter (İlk Dördün — right half lit in Northern Hemisphere)
   * - 0.50: Full Moon (Dolunay)
   * - 0.75: Last Quarter (Son Dördün — left half lit in Northern Hemisphere)
   */
  fun phaseFraction(nowMillis: Long = System.currentTimeMillis()): Double {
    val diff = (nowMillis - REF_NEW_MOON_MS).toDouble()
    val raw = (diff % SYNODIC_MONTH_MS) / SYNODIC_MONTH_MS
    return if (raw < 0.0) raw + 1.0 else raw
  }

  /** Fraction of lunar disc illuminated, from 0.0 (New) to 1.0 (Full). */
  fun illumination(phase: Double): Double = (1.0 - cos(2.0 * PI * phase)) * 0.5

  fun labelTr(phase: Double): String {
    val p = ((phase % 1.0) + 1.0) % 1.0
    return when {
      p < 0.03 || p > 0.97 -> "Yeni Ay"
      p < 0.22 -> "Hilal (Büyüyen)"
      p < 0.28 -> "İlk Dördün"
      p < 0.47 -> "Şişkin Ay (Büyüyen)"
      p < 0.53 -> "Dolunay"
      p < 0.72 -> "Şişkin Ay (Küçülen)"
      p < 0.78 -> "Son Dördün"
      else -> "Hilal (Küçülen)"
    }
  }

  /**
   * Builds the exact illuminated region [Path] for a moon centered at ([cx], [cy])
   * with radius [r] and lunar phase [phase] in [0.0, 1.0) using Northern Hemisphere
   * orientation (waxing lights right side first, waning lights left side).
   */
  fun buildLitPath(cx: Float, cy: Float, r: Float, phase: Double): Path {
    val p = ((phase % 1.0) + 1.0) % 1.0
    val result = Path()

    if (p <= 0.015 || p >= 0.985) {
      // New Moon — no lit body
      return result
    }
    if (p in 0.485..0.515) {
      // Full Moon
      result.addCircle(cx, cy, r, Path.Direction.CW)
      return result
    }

    val angle = p * 2.0 * PI
    val rx = (abs(cos(angle)) * r).toFloat().coerceAtLeast(0.5f)
    val outerRect = RectF(cx - r, cy - r, cx + r, cy + r)
    val termRect = RectF(cx - rx, cy - r, cx + rx, cy + r)

    val halfPath = Path()
    val isWaxing = p < 0.5
    if (isWaxing) {
      // Right semicircle (-90° .. +90°)
      halfPath.moveTo(cx, cy - r)
      halfPath.arcTo(outerRect, -90f, 180f, false)
      halfPath.close()
    } else {
      // Left semicircle (+90° .. +270°)
      halfPath.moveTo(cx, cy + r)
      halfPath.arcTo(outerRect, 90f, 180f, false)
      halfPath.close()
    }

    val terminatorPath = Path().apply {
      addOval(termRect, Path.Direction.CW)
    }

    val isGibbous = p in 0.25..0.75
    val op = if (isGibbous) Path.Op.UNION else Path.Op.DIFFERENCE
    result.op(halfPath, terminatorPath, op)
    return result
  }
}
