package com.example.ui.weather3d

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.data.model.WallpaperPetType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Realistic, organically sculpted procedural vector artwork for all 16 wallpaper pets.
 * Mammals (CAT, DOG, RABBIT, FOX, PANDA, BEAR, HAMSTER, DEER) live here alongside shared
 * anatomical drawing helpers and expressive behavioral props (sleeping Zzz, grass/bamboo/seeds,
 * wildflowers, musical notes, acoustic hoot ripples, water splashes, and friendly sparkles).
 * Birds, insects, reptiles, and amphibians live in [WallpaperPetArtExtra].
 *
 * Drawn centered around (0, 0) with unit radius [r], facing RIGHT (+X).
 */
object WallpaperPetArt {

  internal val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  internal val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  internal val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  internal val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }
  internal val path = Path()

  internal val EYE_PUPIL = AndroidColor.rgb(14, 18, 28)
  internal val IRIS_AMBER = AndroidColor.rgb(186, 132, 34)
  internal val IRIS_BROWN = AndroidColor.rgb(104, 64, 32)
  internal val IRIS_GREEN = AndroidColor.rgb(86, 148, 82)
  internal val IRIS_BLUE = AndroidColor.rgb(66, 118, 162)
  internal val INNER_EAR_PINK = AndroidColor.rgb(228, 168, 174)

  fun drawPet(
    canvas: Canvas,
    type: WallpaperPetType,
    r: Float,
    phase: Float,
    isBlinking: Boolean,
    isMoving: Boolean,
    lookAngle: Float = 0f,
    earTwitch: Float = 0f,
    action: PetAction = PetAction.MOVE,
    actionProgress: Float = 0f,
  ) {
    when (type) {
      WallpaperPetType.NONE -> Unit
      WallpaperPetType.CAT -> drawCat(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.DOG -> drawDog(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.RABBIT -> drawRabbit(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.FOX -> drawFox(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.PANDA -> drawPanda(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.BEAR -> drawBear(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.HAMSTER -> drawHamster(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      WallpaperPetType.DEER -> drawDeer(canvas, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action)
      else -> WallpaperPetArtExtra.drawExtraPet(
        canvas, type, r, phase, isBlinking, isMoving, lookAngle, earTwitch, action, actionProgress,
      )
    }
  }

  internal fun setRadialFill(cx: Float, cy: Float, radius: Float, light: Int, mid: Int, dark: Int) {
    fill.shader = RadialGradient(
      cx - radius * 0.28f,
      cy - radius * 0.34f,
      (radius * 1.24f).coerceAtLeast(1f),
      intArrayOf(light, mid, dark),
      floatArrayOf(0f, 0.55f, 1f),
      Shader.TileMode.CLAMP,
    )
  }

  internal fun setLinearBodyFill(topY: Float, bottomY: Float, light: Int, mid: Int, dark: Int) {
    fill.shader = LinearGradient(
      0f, topY, 0f, bottomY,
      intArrayOf(light, mid, dark),
      floatArrayOf(0f, 0.52f, 1f),
      Shader.TileMode.CLAMP,
    )
  }

  internal fun setSolid(color: Int) {
    fill.shader = null
    fill.color = color
  }

  internal fun drawShadedOval(
    c: Canvas,
    l: Float,
    t: Float,
    ri: Float,
    b: Float,
    light: Int,
    mid: Int,
    dark: Int,
    rimColor: Int = 0,
  ) {
    val cx = (l + ri) * 0.5f
    val cy = (t + b) * 0.5f
    val rad = maxOf(ri - l, b - t) * 0.56f
    setRadialFill(cx, cy, rad, light, mid, dark)
    c.drawOval(l, t, ri, b, fill)
    fill.shader = null
    if (rimColor != 0) {
      outline.color = rimColor
      outline.strokeWidth = (rad * 0.048f).coerceAtLeast(0.75f)
      c.drawOval(l, t, ri, b, outline)
    }
  }

  /** Realistic almond/round eye with natural iris ring, dark pupil, vertical slit option, and crisp cornea glint. */
  internal fun drawRealisticEye(
    c: Canvas,
    x: Float,
    y: Float,
    er: Float,
    isBlinking: Boolean,
    irisColor: Int = IRIS_BROWN,
    catSlit: Boolean = false,
  ) {
    if (isBlinking) {
      stroke.color = EYE_PUPIL
      stroke.strokeWidth = (er * 0.34f).coerceAtLeast(1.0f)
      c.drawArc(x - er * 1.0f, y - er * 0.32f, x + er * 1.0f, y + er * 0.48f, 16f, 148f, false, stroke)
      return
    }
    // Natural recessed eye socket shadow
    setSolid(AndroidColor.argb(65, 18, 12, 8))
    c.drawOval(x - er * 1.18f, y - er * 0.96f, x + er * 1.18f, y + er * 1.04f, fill)
    // Subtle dark eyelid rim
    setSolid(EYE_PUPIL)
    c.drawCircle(x, y, er * 0.98f, fill)
    // Iris with sunlit lower-front glow
    fill.shader = RadialGradient(
      x + er * 0.1f, y + er * 0.25f, (er * 1.05f).coerceAtLeast(1f),
      intArrayOf(irisColor, irisColor, EYE_PUPIL),
      floatArrayOf(0f, 0.62f, 1f),
      Shader.TileMode.CLAMP,
    )
    c.drawCircle(x, y, er * 0.86f, fill)
    fill.shader = null
    // Pupil
    setSolid(EYE_PUPIL)
    if (catSlit) {
      c.drawOval(x - er * 0.22f, y - er * 0.64f, x + er * 0.22f, y + er * 0.64f, fill)
    } else {
      c.drawCircle(x, y, er * 0.48f, fill)
    }
    // Crisp single cornea reflection
    setSolid(AndroidColor.argb(235, 255, 255, 255))
    c.drawCircle(x + er * 0.30f, y - er * 0.28f, er * 0.24f, fill)
  }

  internal fun drawRealNose(c: Canvas, x: Float, y: Float, nr: Float, color: Int = EYE_PUPIL) {
    setSolid(color)
    path.reset()
    path.moveTo(x - nr * 1.05f, y - nr * 0.42f)
    path.quadTo(x, y - nr * 0.82f, x + nr * 1.05f, y - nr * 0.38f)
    path.quadTo(x + nr * 0.72f, y + nr * 0.72f, x, y + nr * 0.82f)
    path.quadTo(x - nr * 0.75f, y + nr * 0.68f, x - nr * 1.05f, y - nr * 0.42f)
    path.close()
    c.drawPath(path, fill)
    setSolid(AndroidColor.argb(120, 255, 255, 255))
    c.drawCircle(x + nr * 0.22f, y - nr * 0.28f, nr * 0.22f, fill)
  }

  internal fun drawWhiskers(c: Canvas, x: Float, y: Float, len: Float, color: Int = AndroidColor.argb(150, 248, 245, 238)) {
    stroke.color = color
    stroke.strokeWidth = (len * 0.055f).coerceAtLeast(0.65f)
    c.drawLine(x, y - len * 0.12f, x + len, y - len * 0.26f, stroke)
    c.drawLine(x, y + len * 0.02f, x + len * 1.08f, y + len * 0.04f, stroke)
    c.drawLine(x, y + len * 0.16f, x + len * 0.92f, y + len * 0.28f, stroke)
  }

  /** Subtle layered fur texture ticks to break up smooth gradients. */
  internal fun drawFurTicks(c: Canvas, x: Float, y: Float, r: Float, color: Int, count: Int = 5) {
    stroke.color = color
    stroke.strokeWidth = (r * 0.028f).coerceAtLeast(0.65f)
    for (i in 0 until count) {
      val ox = x + (i - count / 2f) * r * 0.14f
      val oy = y + (if (i % 2 == 0) -0.02f else 0.03f) * r
      c.drawLine(ox, oy, ox - r * 0.09f, oy + r * 0.05f, stroke)
    }
  }

  /** Articulated tapered limb with thigh/shoulder, shin, and paw/hoof. */
  private fun drawArticulatedLeg(
    c: Canvas,
    hipX: Float,
    hipY: Float,
    footY: Float,
    upperW: Float,
    lowerW: Float,
    angleDeg: Float,
    topColor: Int,
    bottomColor: Int,
    pawColor: Int = bottomColor,
  ) {
    c.save()
    c.translate(hipX, hipY)
    c.rotate(angleDeg)
    val len = footY - hipY
    fill.shader = LinearGradient(0f, 0f, 0f, len, topColor, bottomColor, Shader.TileMode.CLAMP)
    path.reset()
    path.moveTo(-upperW * 0.55f, 0f)
    path.quadTo(-upperW * 0.65f, len * 0.45f, -lowerW * 0.48f, len * 0.92f)
    path.lineTo(lowerW * 0.52f, len * 0.92f)
    path.quadTo(upperW * 0.58f, len * 0.45f, upperW * 0.48f, 0f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    setSolid(pawColor)
    c.drawOval(-lowerW * 0.56f, len * 0.80f, lowerW * 0.82f, len * 1.06f, fill)
    c.restore()
  }

  /** Four-legged opposite-phase walking gait (`front-L` with `back-R`). */
  private fun drawQuadrupedLegs(
    c: Canvas,
    backX: Float,
    frontX: Float,
    hipY: Float,
    footY: Float,
    upperW: Float,
    lowerW: Float,
    farColor: Int,
    nearLight: Int,
    nearDark: Int,
    pawColor: Int,
    phase: Float,
    isMoving: Boolean,
    frontOnly: Boolean = false,
    backOnly: Boolean = false,
  ) {
    val s1 = if (isMoving) sin(phase) * 20f else 0f
    val s2 = if (isMoving) -sin(phase) * 20f else 0f
    if (!frontOnly) {
      drawArticulatedLeg(c, backX - upperW * 0.25f, hipY, footY, upperW * 0.95f, lowerW * 0.92f, s2, farColor, farColor, farColor)
    }
    if (!backOnly) {
      drawArticulatedLeg(c, frontX - upperW * 0.25f, hipY, footY, upperW * 0.85f, lowerW * 0.88f, s1, farColor, farColor, farColor)
    }
    if (backOnly) {
      drawArticulatedLeg(c, backX, hipY, footY, upperW, lowerW, s1, nearLight, nearDark, pawColor)
    }
    if (frontOnly) {
      drawArticulatedLeg(c, frontX, hipY, footY, upperW * 0.9f, lowerW * 0.92f, s2, nearLight, nearDark, pawColor)
    }
  }

  internal fun drawSleepZzz(c: Canvas, x: Float, y: Float, r: Float, phase: Float) {
    textPaint.color = AndroidColor.argb(210, 226, 232, 240)
    for (i in 0..2) {
      val cycle = ((phase * 0.28f + i * 0.33f) % 1f)
      val alpha = (sin(cycle * Math.PI.toFloat()) * 215f).toInt().coerceIn(0, 215)
      textPaint.alpha = alpha
      textPaint.textSize = r * (0.20f + cycle * 0.14f)
      c.drawText("z", x + cycle * r * 0.34f + i * r * 0.10f, y - cycle * r * 0.58f, textPaint)
    }
  }

  internal fun drawMusicNotes(c: Canvas, x: Float, y: Float, r: Float, phase: Float) {
    textPaint.color = AndroidColor.rgb(254, 240, 138)
    for (i in 0..1) {
      val cycle = ((phase * 0.36f + i * 0.5f) % 1f)
      textPaint.alpha = (sin(cycle * Math.PI.toFloat()) * 235f).toInt().coerceIn(0, 235)
      textPaint.textSize = r * (0.24f + i * 0.06f)
      val drift = sin(cycle * 6f) * r * 0.09f
      c.drawText(if (i == 0) "♪" else "♫", x + drift + i * r * 0.18f, y - cycle * r * 0.65f, textPaint)
    }
  }

  internal fun drawGrassTuft(c: Canvas, x: Float, y: Float, r: Float) {
    stroke.color = AndroidColor.rgb(74, 222, 128)
    stroke.strokeWidth = (r * 0.055f).coerceAtLeast(1.1f)
    c.drawLine(x, y, x - r * 0.14f, y - r * 0.26f, stroke)
    c.drawLine(x, y, x + r * 0.02f, y - r * 0.32f, stroke)
    c.drawLine(x, y, x + r * 0.16f, y - r * 0.22f, stroke)
  }

  internal fun drawFlower(c: Canvas, x: Float, y: Float, r: Float, petalColor: Int = AndroidColor.rgb(244, 114, 182)) {
    stroke.color = AndroidColor.rgb(34, 197, 94)
    stroke.strokeWidth = (r * 0.05f).coerceAtLeast(1.0f)
    c.drawLine(x, y + r * 0.32f, x, y, stroke)
    setSolid(petalColor)
    for (i in 0 until 5) {
      val ang = i * (2.0 * Math.PI / 5.0)
      c.drawCircle(x + cos(ang).toFloat() * r * 0.11f, y + sin(ang).toFloat() * r * 0.11f, r * 0.085f, fill)
    }
    setSolid(AndroidColor.rgb(253, 224, 71))
    c.drawCircle(x, y, r * 0.075f, fill)
  }

  internal fun drawSoundRipples(c: Canvas, x: Float, y: Float, r: Float, phase: Float) {
    stroke.strokeWidth = (r * 0.036f).coerceAtLeast(0.8f)
    for (i in 0..1) {
      val t = ((phase * 0.45f + i * 0.5f) % 1f)
      stroke.color = AndroidColor.argb(((1f - t) * 180f).toInt(), 226, 232, 240)
      val rad = r * (0.18f + t * 0.52f)
      c.drawArc(x - rad, y - rad, x + rad, y + rad, -45f, 90f, false, stroke)
    }
  }

  fun drawFriendlySparkle(c: Canvas, x: Float, y: Float, size: Float, alphaFraction: Float, phase: Float) {
    val a = (alphaFraction * 235f).toInt().coerceIn(0, 235)
    setSolid(AndroidColor.argb(a, 254, 240, 138))
    val s = size * (0.8f + sin(phase * 3f) * 0.2f)
    path.reset()
    path.moveTo(x, y - s)
    path.quadTo(x, y, x + s * 0.72f, y)
    path.quadTo(x, y, x, y + s)
    path.quadTo(x, y, x - s * 0.72f, y)
    path.quadTo(x, y, x, y - s)
    path.close()
    c.drawPath(path, fill)
  }

  private fun drawTaperedTail(
    c: Canvas,
    bx: Float,
    by: Float,
    c1x: Float,
    c1y: Float,
    c2x: Float,
    c2y: Float,
    ex: Float,
    ey: Float,
    width: Float,
    baseColor: Int,
    highlightColor: Int,
    tipColor: Int? = null,
  ) {
    path.reset()
    path.moveTo(bx, by)
    path.cubicTo(c1x, c1y, c2x, c2y, ex, ey)
    stroke.color = baseColor
    stroke.strokeWidth = width
    c.drawPath(path, stroke)
    stroke.color = highlightColor
    stroke.strokeWidth = width * 0.34f
    c.drawPath(path, stroke)
    if (tipColor != null) {
      setSolid(tipColor)
      c.drawCircle(ex, ey, width * 0.56f, fill)
    }
  }

  // ─────────────────────────────────────────────
  // 1. REALISTIC CAT (Tabby ginger/cream)
  // ─────────────────────────────────────────────
  private fun drawCat(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(232, 166, 98)
    val fur = AndroidColor.rgb(196, 118, 52)
    val dark = AndroidColor.rgb(122, 66, 26)
    val stripe = AndroidColor.rgb(92, 46, 18)
    val cream = AndroidColor.rgb(246, 232, 206)

    if (action == PetAction.SLEEP) {
      // Curled sleeping loaf wrapped with tail
      drawShadedOval(c, -r * 0.68f, -r * 0.04f, r * 0.64f, r * 0.46f, light, fur, dark)
      drawTaperedTail(c, -r * 0.58f, r * 0.24f, -r * 0.34f, r * 0.56f, r * 0.36f, r * 0.52f, r * 0.56f, r * 0.24f, r * 0.14f, fur, light, cream)
      // Tucked head resting near front paws
      drawShadedOval(c, r * 0.12f, -r * 0.08f, r * 0.68f, r * 0.40f, light, fur, dark)
      // Pointed ears
      setSolid(fur)
      path.reset()
      path.moveTo(r * 0.22f, -r * 0.02f); path.lineTo(r * 0.18f, -r * 0.28f); path.lineTo(r * 0.38f, -r * 0.08f); path.close()
      c.drawPath(path, fill)
      drawRealisticEye(c, r * 0.44f, r * 0.14f, r * 0.075f, true, IRIS_GREEN, catSlit = true)
      drawRealNose(c, r * 0.64f, r * 0.20f, r * 0.045f, INNER_EAR_PINK)
      drawSleepZzz(c, r * 0.48f, -r * 0.24f, r, p)
      return
    }

    val isStretch = action == PetAction.PLAY
    val isGroom = action == PetAction.GROOM
    val isEat = action == PetAction.EAT
    val tailWag = sin(p * (if (isStretch) 2.2f else 1.2f)) * r * 0.24f

    // Graceful S-curve tail raised high when stretching/playing
    drawTaperedTail(
      c, -r * 0.58f, if (isStretch) -r * 0.04f else r * 0.06f,
      -r * 0.94f, -r * 0.12f + tailWag * 0.3f,
      -r * 0.86f, -r * 0.72f + tailWag,
      -r * 0.62f, -r * (if (isStretch) 0.92f else 0.78f) + tailWag,
      r * 0.13f, fur, light, cream,
    )

    if (isGroom) {
      // Sitting cat licking its raised front paw
      drawShadedOval(c, -r * 0.54f, -r * 0.18f, r * 0.26f, r * 0.54f, light, fur, dark)
      drawShadedOval(c, -r * 0.22f, -r * 0.14f, r * 0.28f, r * 0.52f, cream, cream, AndroidColor.rgb(218, 198, 168))
      setSolid(dark)
      c.drawOval(-r * 0.56f, r * 0.42f, -r * 0.12f, r * 0.56f, fill)
      val lickBob = sin(p * 2.2f) * r * 0.08f
      // Raised grooming front paw
      drawArticulatedLeg(c, r * 0.18f, r * 0.06f, r * 0.20f - lickBob, r * 0.14f, r * 0.11f, -56f, fur, light, cream)
      drawArticulatedLeg(c, r * 0.04f, r * 0.12f, r * 0.54f, r * 0.14f, r * 0.11f, 0f, cream, cream, cream)
      // Head tilted down gently
      c.save()
      c.translate(r * 0.22f, -r * 0.28f + lickBob * 0.4f)
      c.rotate(14f + sin(p * 2.2f) * 6f)
      drawCatHead(c, r, 0f, blink, twitch, light, fur, dark, cream)
      c.restore()
      return
    }

    // Back far legs
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.30f, r * 0.16f, r * 0.56f, r * 0.18f, r * 0.10f, dark, light, fur, cream, p, moving)

    // Sleek sculpted feline torso (lower front shoulders during play stretch!)
    val frontDrop = if (isStretch) r * 0.22f else 0f
    setLinearBodyFill(-r * 0.18f, r * 0.36f, light, fur, dark)
    path.reset()
    path.moveTo(-r * 0.62f, r * 0.08f)
    path.cubicTo(-r * 0.56f, -r * 0.22f, -r * 0.06f, -r * 0.18f + frontDrop * 0.5f, r * 0.38f, -r * 0.08f + frontDrop)
    path.cubicTo(r * 0.56f, r * 0.04f + frontDrop, r * 0.48f, r * 0.32f + frontDrop * 0.5f, r * 0.26f, r * 0.32f)
    path.cubicTo(-r * 0.08f, r * 0.32f, -r * 0.42f, r * 0.36f, -r * 0.62f, r * 0.08f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    // Cream chest & belly patch
    drawShadedOval(c, r * 0.14f, r * 0.02f + frontDrop * 0.6f, r * 0.44f, r * 0.32f + frontDrop * 0.4f, AndroidColor.WHITE, cream, AndroidColor.rgb(214, 192, 160))

    // Realistic tabby stripes along spine & flanks
    stroke.color = AndroidColor.argb(165, AndroidColor.red(stripe), AndroidColor.green(stripe), AndroidColor.blue(stripe))
    stroke.strokeWidth = r * 0.045f
    c.drawArc(-r * 0.48f, -r * 0.16f, -r * 0.24f, r * 0.14f, -120f, 85f, false, stroke)
    c.drawArc(-r * 0.26f, -r * 0.14f, -r * 0.02f, r * 0.16f, -120f, 85f, false, stroke)
    c.drawArc(-r * 0.02f, -r * 0.12f, r * 0.20f, r * 0.18f, -120f, 75f, false, stroke)
    drawFurTicks(c, -r * 0.18f, r * 0.18f, r, AndroidColor.argb(90, 92, 46, 18))

    // Near foreground legs
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.30f, r * 0.16f, r * 0.56f, r * 0.18f, r * 0.10f, dark, light, fur, cream, p, moving, backOnly = true)
    if (isStretch) {
      drawArticulatedLeg(c, r * 0.34f, r * 0.20f + frontDrop * 0.6f, r * 0.56f, r * 0.15f, r * 0.10f, -38f, light, fur, cream)
    } else {
      drawQuadrupedLegs(c, -r * 0.42f, r * 0.30f, r * 0.16f, r * 0.56f, r * 0.18f, r * 0.10f, dark, light, fur, cream, p, moving, frontOnly = true)
    }

    if (isEat) drawGrassTuft(c, r * 0.72f, r * 0.56f, r * 0.85f)

    c.save()
    c.translate(r * 0.42f, -r * 0.20f + frontDrop + (if (isEat) r * 0.28f else 0f))
    c.rotate(if (isEat) 26f + sin(p * 3f) * 5f else look * 0.45f)
    drawCatHead(c, r, 0f, blink, twitch, light, fur, dark, cream)
    c.restore()
  }

  private fun drawCatHead(
    c: Canvas, r: Float, tilt: Float, blink: Boolean, twitch: Float,
    light: Int, fur: Int, dark: Int, cream: Int,
  ) {
    c.save()
    c.rotate(tilt)
    // Back ear
    setSolid(dark)
    path.reset()
    path.moveTo(-r * 0.18f, -r * 0.12f); path.lineTo(-r * 0.24f, -r * 0.42f); path.lineTo(-r * 0.02f, -r * 0.20f); path.close()
    c.drawPath(path, fill)
    // Near twitching ear
    c.save()
    c.rotate(twitch * 0.7f, -r * 0.06f, -r * 0.18f)
    setSolid(fur)
    path.reset()
    path.moveTo(-r * 0.06f, -r * 0.16f); path.lineTo(-r * 0.04f, -r * 0.46f); path.lineTo(r * 0.14f, -r * 0.18f); path.close()
    c.drawPath(path, fill)
    setSolid(INNER_EAR_PINK)
    path.reset()
    path.moveTo(-r * 0.03f, -r * 0.19f); path.lineTo(-r * 0.02f, -r * 0.38f); path.lineTo(r * 0.08f, -r * 0.20f); path.close()
    c.drawPath(path, fill)
    c.restore()

    // Sculpted skull + snout
    drawShadedOval(c, -r * 0.26f, -r * 0.22f, r * 0.26f, r * 0.20f, light, fur, dark)
    drawShadedOval(c, r * 0.08f, -r * 0.05f, r * 0.34f, r * 0.16f, AndroidColor.WHITE, cream, light)
    drawRealisticEye(c, r * 0.08f, -r * 0.05f, r * 0.072f, blink, IRIS_GREEN, catSlit = true)
    drawRealNose(c, r * 0.31f, r * 0.01f, r * 0.044f, INNER_EAR_PINK)
    drawWhiskers(c, r * 0.24f, r * 0.06f, r * 0.28f)
    c.restore()
  }

  // ─────────────────────────────────────────────
  // 2. REALISTIC DOG (Golden Retriever)
  // ─────────────────────────────────────────────
  private fun drawDog(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(238, 198, 128)
    val coat = AndroidColor.rgb(206, 152, 74)
    val dark = AndroidColor.rgb(138, 88, 34)
    val chest = AndroidColor.rgb(250, 232, 196)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.72f, -r * 0.06f, r * 0.62f, r * 0.48f, light, coat, dark)
      drawShadedOval(c, r * 0.18f, r * 0.04f, r * 0.76f, r * 0.42f, light, coat, dark)
      drawShadedOval(c, r * 0.24f, r * 0.10f, r * 0.48f, r * 0.40f, coat, dark, AndroidColor.rgb(92, 58, 22))
      drawRealisticEye(c, r * 0.50f, r * 0.18f, r * 0.068f, true, IRIS_BROWN)
      drawRealNose(c, r * 0.75f, r * 0.24f, r * 0.055f)
      drawSleepZzz(c, r * 0.54f, -r * 0.18f, r, p)
      return
    }

    val isPlayBow = action == PetAction.PLAY
    val isEat = action == PetAction.EAT
    val wag = sin(p * (if (isPlayBow) 4.2f else 2.2f)) * r * 0.28f

    // Feathered golden tail
    drawTaperedTail(
      c, -r * 0.62f, r * 0.04f,
      -r * 0.90f, -r * 0.22f + wag * 0.4f,
      -r * 0.92f, -r * 0.62f + wag,
      -r * 0.72f, -r * 0.70f + wag,
      r * 0.15f, coat, light,
    )

    val frontDrop = if (isPlayBow) r * 0.20f else 0f
    drawQuadrupedLegs(c, -r * 0.44f, r * 0.30f, r * 0.14f, r * 0.58f, r * 0.20f, r * 0.12f, dark, light, coat, chest, p, moving)

    // Athletic chest & deep torso
    setLinearBodyFill(-r * 0.18f, r * 0.34f, light, coat, dark)
    path.reset()
    path.moveTo(-r * 0.64f, r * 0.04f)
    path.cubicTo(-r * 0.54f, -r * 0.22f, -r * 0.06f, -r * 0.18f + frontDrop * 0.5f, r * 0.40f, -r * 0.10f + frontDrop)
    path.cubicTo(r * 0.58f, r * 0.06f + frontDrop, r * 0.50f, r * 0.34f + frontDrop * 0.4f, r * 0.24f, r * 0.34f)
    path.cubicTo(-r * 0.10f, r * 0.30f, -r * 0.44f, r * 0.36f, -r * 0.64f, r * 0.04f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    // Feathered chest ruff
    drawShadedOval(c, r * 0.18f, -r * 0.02f + frontDrop * 0.5f, r * 0.48f, r * 0.30f + frontDrop * 0.4f, AndroidColor.WHITE, chest, light)
    drawFurTicks(c, -r * 0.16f, r * 0.12f, r, AndroidColor.argb(80, 120, 72, 24))

    drawQuadrupedLegs(c, -r * 0.44f, r * 0.30f, r * 0.14f, r * 0.58f, r * 0.20f, r * 0.12f, dark, light, coat, chest, p, moving, backOnly = true)
    if (isPlayBow) {
      drawArticulatedLeg(c, r * 0.34f, r * 0.22f + frontDrop * 0.5f, r * 0.58f, r * 0.16f, r * 0.12f, -34f, light, coat, chest)
    } else {
      drawQuadrupedLegs(c, -r * 0.44f, r * 0.30f, r * 0.14f, r * 0.58f, r * 0.20f, r * 0.12f, dark, light, coat, chest, p, moving, frontOnly = true)
    }

    if (isEat) drawGrassTuft(c, r * 0.80f, r * 0.58f, r * 0.9f)

    // Head with natural muzzle & floppy ear
    c.save()
    c.translate(r * 0.44f, -r * 0.24f + frontDrop + (if (isEat) r * 0.30f else 0f))
    c.rotate(if (isEat) 28f + sin(p * 2.8f) * 4f else look * 0.5f)
    // Elongated retriever muzzle
    drawShadedOval(c, r * 0.06f, -r * 0.04f, r * 0.48f, r * 0.17f, light, coat, dark)
    drawShadedOval(c, -r * 0.24f, -r * 0.22f, r * 0.26f, r * 0.18f, light, coat, dark)
    // Happy panting tongue when playing
    if (isPlayBow || action == PetAction.GROOM) {
      setSolid(AndroidColor.rgb(240, 122, 134))
      val tBob = abs(sin(p * 3f)) * r * 0.04f
      c.drawOval(r * 0.28f, r * 0.12f, r * 0.40f, r * 0.24f + tBob, fill)
    }
    // Soft floppy ear
    c.save()
    c.rotate(twitch * 0.65f, -r * 0.06f, -r * 0.12f)
    drawShadedOval(c, -r * 0.22f, -r * 0.12f, r * 0.04f, r * 0.24f, coat, dark, AndroidColor.rgb(92, 56, 20))
    c.restore()
    drawRealisticEye(c, r * 0.10f, -r * 0.08f, r * 0.068f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.46f, r * 0.01f, r * 0.056f)
    c.restore()
  }

  // ─────────────────────────────────────────────
  // 3. REALISTIC RABBIT (Wild Cottontail)
  // ─────────────────────────────────────────────
  private fun drawRabbit(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(228, 218, 204)
    val coat = AndroidColor.rgb(186, 170, 150)
    val dark = AndroidColor.rgb(122, 108, 92)
    val belly = AndroidColor.rgb(246, 242, 234)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.56f, 0f, r * 0.52f, r * 0.46f, light, coat, dark)
      drawShadedOval(c, -r * 0.64f, r * 0.12f, -r * 0.42f, r * 0.34f, AndroidColor.WHITE, belly, light)
      // Ears folded neatly along back
      drawShadedOval(c, -r * 0.22f, -r * 0.04f, r * 0.34f, r * 0.12f, coat, dark, AndroidColor.rgb(92, 82, 70))
      drawShadedOval(c, r * 0.22f, 0f, r * 0.64f, r * 0.40f, light, coat, dark)
      drawRealisticEye(c, r * 0.44f, r * 0.16f, r * 0.065f, true, IRIS_BROWN)
      drawSleepZzz(c, r * 0.48f, -r * 0.14f, r, p)
      return
    }

    val isStandTall = action == PetAction.PLAY
    val isEat = action == PetAction.EAT
    val isGroom = action == PetAction.GROOM

    if (isStandTall) {
      // Alert "meerkat" upright posture looking around!
      setSolid(AndroidColor.WHITE)
      c.drawCircle(-r * 0.24f, r * 0.34f, r * 0.13f, fill)
      drawShadedOval(c, -r * 0.30f, -r * 0.24f, r * 0.24f, r * 0.52f, light, coat, dark)
      drawShadedOval(c, -r * 0.08f, -r * 0.18f, r * 0.22f, r * 0.46f, AndroidColor.WHITE, belly, light)
      setSolid(dark)
      c.drawOval(-r * 0.26f, r * 0.44f, r * 0.26f, r * 0.58f, fill)
      // Tiny tucked forepaws
      drawShadedOval(c, r * 0.10f, r * 0.02f, r * 0.28f, r * 0.16f, light, coat, dark)
      c.save()
      c.translate(r * 0.04f, -r * 0.34f)
      c.rotate(look * 0.4f)
      drawRabbitHeadAndEars(c, r, blink, twitch, light, coat, dark, belly, upright = true)
      c.restore()
      return
    }

    // Cottontail fluff
    drawShadedOval(c, -r * 0.68f, r * 0.04f, -r * 0.40f, r * 0.32f, AndroidColor.WHITE, belly, light)
    // Strong hind haunch & long foot
    drawShadedOval(c, -r * 0.50f, r * 0.02f, r * 0.02f, r * 0.48f, coat, dark, AndroidColor.rgb(92, 82, 70))
    val hopShift = if (moving) sin(p) * r * 0.10f else 0f
    setSolid(belly)
    c.drawOval(-r * 0.50f - hopShift, r * 0.42f, -r * 0.02f - hopShift, r * 0.58f, fill)
    drawShadedOval(c, -r * 0.44f, -r * 0.12f, r * 0.38f, r * 0.44f, light, coat, dark)
    drawArticulatedLeg(c, r * 0.22f, r * 0.20f, r * 0.56f, r * 0.13f, r * 0.09f, if (moving) -sin(p) * 18f else 0f, light, coat, belly)

    if (isEat) drawGrassTuft(c, r * 0.68f, r * 0.56f, r * 0.85f)

    c.save()
    c.translate(r * 0.32f, (if (isEat) r * 0.14f else -r * 0.14f) + (if (isGroom) sin(p * 3f) * r * 0.06f else 0f))
    c.rotate(if (isEat) 22f + sin(p * 3.5f) * 5f else look * 0.4f)
    drawRabbitHeadAndEars(c, r, blink, twitch, light, coat, dark, belly, upright = false)
    c.restore()
  }

  private fun drawRabbitHeadAndEars(
    c: Canvas, r: Float, blink: Boolean, twitch: Float,
    light: Int, coat: Int, dark: Int, belly: Int, upright: Boolean,
  ) {
    // Far long ear
    setSolid(dark)
    c.save()
    c.rotate(if (upright) -14f else -32f, -r * 0.10f, -r * 0.12f)
    c.drawOval(-r * 0.20f, -r * 0.66f, -r * 0.02f, -r * 0.08f, fill)
    c.restore()
    // Near long ear with pink inner channel
    c.save()
    c.rotate((if (upright) -4f else -22f) + twitch * 0.7f, 0f, -r * 0.12f)
    drawShadedOval(c, -r * 0.08f, -r * 0.70f, r * 0.12f, -r * 0.08f, light, coat, dark)
    setSolid(INNER_EAR_PINK)
    c.drawOval(-r * 0.03f, -r * 0.58f, r * 0.07f, -r * 0.16f, fill)
    c.restore()

    drawShadedOval(c, -r * 0.22f, -r * 0.18f, r * 0.28f, r * 0.18f, light, coat, dark)
    drawShadedOval(c, r * 0.12f, 0f, r * 0.30f, r * 0.14f, AndroidColor.WHITE, belly, light)
    drawRealisticEye(c, r * 0.08f, -r * 0.04f, r * 0.070f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.28f, r * 0.02f, r * 0.036f, INNER_EAR_PINK)
  }

  // ─────────────────────────────────────────────
  // 4. REALISTIC RED FOX
  // ─────────────────────────────────────────────
  private fun drawFox(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(242, 134, 62)
    val coat = AndroidColor.rgb(208, 92, 32)
    val dark = AndroidColor.rgb(122, 46, 16)
    val cream = AndroidColor.rgb(248, 240, 224)
    val sock = AndroidColor.rgb(38, 32, 30)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.68f, -r * 0.04f, r * 0.64f, r * 0.48f, light, coat, dark)
      drawTaperedTail(c, -r * 0.60f, r * 0.20f, -r * 0.36f, r * 0.56f, r * 0.32f, r * 0.54f, r * 0.56f, r * 0.20f, r * 0.28f, coat, light, cream)
      drawShadedOval(c, r * 0.14f, -r * 0.06f, r * 0.66f, r * 0.36f, light, coat, dark)
      drawRealisticEye(c, r * 0.44f, r * 0.12f, r * 0.068f, true, IRIS_AMBER, catSlit = true)
      drawRealNose(c, r * 0.65f, r * 0.18f, r * 0.045f)
      drawSleepZzz(c, r * 0.50f, -r * 0.24f, r, p)
      return
    }

    val isPounce = action == PetAction.PLAY
    val wag = sin(p * (if (isPounce) 3.2f else 1.5f)) * r * 0.18f
    // Signature huge bushy fox brush tail with white tip
    drawTaperedTail(
      c, -r * 0.58f, r * 0.08f,
      -r * 0.92f, -r * 0.08f + wag * 0.4f,
      -r * 1.12f, -r * 0.34f + wag,
      -r * 0.96f, -r * 0.48f + wag,
      r * 0.28f, coat, light, cream,
    )

    val frontDrop = if (isPounce) r * 0.18f else 0f
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.16f, r * 0.09f, sock, light, coat, sock, p, moving)
    setLinearBodyFill(-r * 0.16f, r * 0.30f, light, coat, dark)
    path.reset()
    path.moveTo(-r * 0.64f, r * 0.06f)
    path.cubicTo(-r * 0.50f, -r * 0.18f, 0f, -r * 0.16f + frontDrop * 0.5f, r * 0.38f, -r * 0.08f + frontDrop)
    path.cubicTo(r * 0.54f, r * 0.04f + frontDrop, r * 0.46f, r * 0.28f + frontDrop * 0.4f, r * 0.22f, r * 0.30f)
    path.cubicTo(-r * 0.10f, r * 0.28f, -r * 0.46f, r * 0.34f, -r * 0.64f, r * 0.06f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    drawShadedOval(c, r * 0.14f, r * 0.02f + frontDrop * 0.4f, r * 0.44f, r * 0.28f + frontDrop * 0.3f, AndroidColor.WHITE, cream, light)

    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.16f, r * 0.09f, sock, coat, sock, sock, p, moving, backOnly = true)
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.16f, r * 0.09f, sock, coat, sock, sock, p, moving, frontOnly = true)

    c.save()
    c.translate(r * 0.42f, -r * 0.22f + frontDrop + (if (action == PetAction.EAT) r * 0.26f else 0f))
    c.rotate(if (action == PetAction.EAT) 28f else look * 0.5f)
    // Sharp black-tipped fox ears
    setSolid(sock)
    path.reset()
    path.moveTo(-r * 0.18f, -r * 0.10f); path.lineTo(-r * 0.20f, -r * 0.46f); path.lineTo(-r * 0.02f, -r * 0.18f); path.close()
    c.drawPath(path, fill)
    c.save()
    c.rotate(twitch * 0.75f, -r * 0.02f, -r * 0.16f)
    setSolid(coat)
    path.reset()
    path.moveTo(-r * 0.04f, -r * 0.14f); path.lineTo(0f, -r * 0.48f); path.lineTo(r * 0.14f, -r * 0.16f); path.close()
    c.drawPath(path, fill)
    setSolid(sock)
    path.reset()
    path.moveTo(-r * 0.02f, -r * 0.34f); path.lineTo(0f, -r * 0.48f); path.lineTo(r * 0.06f, -r * 0.33f); path.close()
    c.drawPath(path, fill)
    c.restore()

    // Pointed muzzle with white underside cheek ruff
    drawShadedOval(c, -r * 0.22f, -r * 0.18f, r * 0.24f, r * 0.16f, light, coat, dark)
    setSolid(cream)
    path.reset()
    path.moveTo(0f, r * 0.16f); path.lineTo(r * 0.52f, r * 0.04f); path.lineTo(r * 0.18f, -r * 0.02f); path.close()
    c.drawPath(path, fill)
    setSolid(coat)
    path.reset()
    path.moveTo(r * 0.14f, -r * 0.12f); path.lineTo(r * 0.54f, r * 0.02f); path.lineTo(r * 0.14f, r * 0.04f); path.close()
    c.drawPath(path, fill)
    drawRealisticEye(c, r * 0.08f, -r * 0.05f, r * 0.066f, blink, IRIS_AMBER, catSlit = true)
    drawRealNose(c, r * 0.53f, r * 0.01f, r * 0.045f)
    c.restore()
  }

  // ─────────────────────────────────────────────
  // 5. REALISTIC GIANT PANDA
  // ─────────────────────────────────────────────
  private fun drawPanda(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val white = AndroidColor.rgb(242, 244, 246)
    val shade = AndroidColor.rgb(206, 212, 218)
    val black = AndroidColor.rgb(28, 32, 38)
    val blackLight = AndroidColor.rgb(58, 64, 72)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.72f, -r * 0.08f, r * 0.56f, r * 0.48f, AndroidColor.WHITE, white, shade)
      drawShadedOval(c, -r * 0.12f, -r * 0.10f, r * 0.34f, r * 0.44f, blackLight, black, black)
      drawShadedOval(c, r * 0.22f, 0f, r * 0.72f, r * 0.44f, AndroidColor.WHITE, white, shade)
      setSolid(black)
      c.drawCircle(r * 0.34f, 0f, r * 0.11f, fill)
      drawRealisticEye(c, r * 0.52f, r * 0.18f, r * 0.062f, true, IRIS_BROWN)
      drawSleepZzz(c, r * 0.54f, -r * 0.20f, r, p)
      return
    }

    if (action == PetAction.EAT || action == PetAction.PLAY) {
      // Sitting roly-poly panda happily munching a bamboo stalk!
      drawShadedOval(c, -r * 0.52f, -r * 0.18f, r * 0.42f, r * 0.54f, AndroidColor.WHITE, white, shade)
      drawShadedOval(c, -r * 0.46f, r * 0.20f, -r * 0.04f, r * 0.56f, blackLight, black, black)
      // Bamboo stalk held in paw
      val chew = sin(p * 3.8f) * r * 0.04f
      stroke.color = AndroidColor.rgb(74, 168, 68)
      stroke.strokeWidth = r * 0.085f
      c.drawLine(r * 0.38f, r * 0.52f, r * 0.48f, -r * 0.32f + chew, stroke)
      stroke.color = AndroidColor.rgb(134, 212, 112)
      stroke.strokeWidth = r * 0.03f
      c.drawLine(r * 0.39f, r * 0.28f, r * 0.43f, r * 0.26f, stroke)
      c.drawLine(r * 0.42f, r * 0.02f, r * 0.46f, r * 0.00f, stroke)
      drawArticulatedLeg(c, r * 0.16f, r * 0.04f, r * 0.24f + chew, r * 0.20f, r * 0.16f, -52f, blackLight, black, black)
      c.save()
      c.translate(r * 0.14f, -r * 0.28f + chew * 0.5f)
      c.rotate(look * 0.4f)
      drawPandaHead(c, r, blink, twitch, white, shade, black, blackLight)
      c.restore()
      return
    }

    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.24f, r * 0.16f, black, blackLight, black, black, p, moving)
    drawShadedOval(c, -r * 0.66f, -r * 0.20f, r * 0.48f, r * 0.40f, AndroidColor.WHITE, white, shade)
    // Black shoulder saddle band
    drawShadedOval(c, r * 0.04f, -r * 0.18f, r * 0.46f, r * 0.38f, blackLight, black, black)
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.24f, r * 0.16f, black, blackLight, black, black, p, moving, backOnly = true)
    drawQuadrupedLegs(c, -r * 0.42f, r * 0.28f, r * 0.14f, r * 0.58f, r * 0.24f, r * 0.16f, black, blackLight, black, black, p, moving, frontOnly = true)
    c.save()
    c.translate(r * 0.44f, -r * 0.20f)
    c.rotate(look * 0.45f)
    drawPandaHead(c, r, blink, twitch, white, shade, black, blackLight)
    c.restore()
  }

  private fun drawPandaHead(
    c: Canvas, r: Float, blink: Boolean, twitch: Float,
    white: Int, shade: Int, black: Int, blackLight: Int,
  ) {
    setSolid(black)
    c.drawCircle(-r * 0.16f, -r * 0.22f, r * 0.12f, fill)
    c.save()
    c.rotate(twitch * 0.5f, r * 0.02f, -r * 0.20f)
    drawShadedOval(c, -r * 0.08f, -r * 0.34f, r * 0.16f, -r * 0.10f, blackLight, black, black)
    c.restore()
    drawShadedOval(c, -r * 0.26f, -r * 0.22f, r * 0.30f, r * 0.20f, AndroidColor.WHITE, white, shade)
    // Signature dark eye patch
    c.save()
    c.rotate(-18f, r * 0.10f, -r * 0.05f)
    setSolid(black)
    c.drawOval(r * 0.0f, -r * 0.14f, r * 0.20f, r * 0.06f, fill)
    c.restore()
    drawRealisticEye(c, r * 0.11f, -r * 0.05f, r * 0.058f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.29f, r * 0.04f, r * 0.052f)
  }

  // ─────────────────────────────────────────────
  // 6. REALISTIC BROWN BEAR
  // ─────────────────────────────────────────────
  private fun drawBear(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(154, 102, 62)
    val coat = AndroidColor.rgb(112, 68, 38)
    val dark = AndroidColor.rgb(66, 38, 18)
    val muzzle = AndroidColor.rgb(184, 140, 100)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.76f, -r * 0.10f, r * 0.58f, r * 0.48f, light, coat, dark)
      drawShadedOval(c, r * 0.22f, 0f, r * 0.76f, r * 0.44f, light, coat, dark)
      drawRealisticEye(c, r * 0.52f, r * 0.16f, r * 0.060f, true, IRIS_BROWN)
      drawRealNose(c, r * 0.75f, r * 0.24f, r * 0.055f)
      drawSleepZzz(c, r * 0.56f, -r * 0.20f, r, p)
      return
    }

    if (action == PetAction.PLAY) {
      // Standing tall and waving a friendly paw!
      val wave = sin(p * 3.8f) * 20f
      drawShadedOval(c, -r * 0.38f, -r * 0.36f, r * 0.34f, r * 0.52f, light, coat, dark)
      drawShadedOval(c, -r * 0.12f, -r * 0.24f, r * 0.28f, r * 0.44f, muzzle, light, coat)
      setSolid(dark)
      c.drawOval(-r * 0.34f, r * 0.44f, r * 0.30f, r * 0.60f, fill)
      drawArticulatedLeg(c, r * 0.18f, -r * 0.10f, -r * 0.52f, r * 0.20f, r * 0.15f, 38f + wave, light, coat, dark)
      c.save()
      c.translate(r * 0.04f, -r * 0.48f)
      drawBearHead(c, r, blink, twitch, light, coat, dark, muzzle)
      c.restore()
      return
    }

    drawQuadrupedLegs(c, -r * 0.46f, r * 0.30f, r * 0.12f, r * 0.58f, r * 0.26f, r * 0.16f, dark, light, coat, dark, p, moving)
    // Heavy shoulder-humped grizzly silhouette
    setLinearBodyFill(-r * 0.28f, r * 0.38f, light, coat, dark)
    path.reset()
    path.moveTo(-r * 0.70f, r * 0.06f)
    path.cubicTo(-r * 0.52f, -r * 0.26f, 0f, -r * 0.34f, r * 0.40f, -r * 0.18f)
    path.cubicTo(r * 0.58f, r * 0.02f, r * 0.52f, r * 0.34f, r * 0.24f, r * 0.36f)
    path.cubicTo(-r * 0.12f, r * 0.34f, -r * 0.50f, r * 0.40f, -r * 0.70f, r * 0.06f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    drawFurTicks(c, -r * 0.18f, r * 0.06f, r, AndroidColor.argb(95, 52, 28, 12), 6)
    drawQuadrupedLegs(c, -r * 0.46f, r * 0.30f, r * 0.14f, r * 0.58f, r * 0.26f, r * 0.16f, dark, light, coat, dark, p, moving, backOnly = true)
    drawQuadrupedLegs(c, -r * 0.46f, r * 0.30f, r * 0.14f, r * 0.58f, r * 0.26f, r * 0.16f, dark, light, coat, dark, p, moving, frontOnly = true)
    if (action == PetAction.EAT) drawGrassTuft(c, r * 0.80f, r * 0.58f, r * 0.85f)

    c.save()
    c.translate(r * 0.46f, if (action == PetAction.EAT) r * 0.14f else -r * 0.18f)
    c.rotate(if (action == PetAction.EAT) 24f else look * 0.45f)
    drawBearHead(c, r, blink, twitch, light, coat, dark, muzzle)
    c.restore()
  }

  private fun drawBearHead(
    c: Canvas, r: Float, blink: Boolean, twitch: Float,
    light: Int, coat: Int, dark: Int, muzzle: Int,
  ) {
    setSolid(dark)
    c.drawCircle(-r * 0.12f, -r * 0.20f, r * 0.10f, fill)
    c.save()
    c.rotate(twitch * 0.5f, r * 0.02f, -r * 0.18f)
    drawShadedOval(c, -r * 0.06f, -r * 0.30f, r * 0.12f, -r * 0.10f, light, coat, dark)
    c.restore()
    drawShadedOval(c, -r * 0.24f, -r * 0.20f, r * 0.26f, r * 0.18f, light, coat, dark)
    drawShadedOval(c, r * 0.10f, -r * 0.04f, r * 0.40f, r * 0.16f, muzzle, light, coat)
    drawRealisticEye(c, r * 0.08f, -r * 0.06f, r * 0.056f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.38f, r * 0.01f, r * 0.056f)
  }

  // ─────────────────────────────────────────────
  // 7. REALISTIC GOLDEN HAMSTER
  // ─────────────────────────────────────────────
  private fun drawHamster(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(228, 178, 118)
    val coat = AndroidColor.rgb(196, 134, 68)
    val dark = AndroidColor.rgb(126, 78, 32)
    val belly = AndroidColor.rgb(248, 240, 224)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.46f, r * 0.02f, r * 0.48f, r * 0.52f, light, coat, dark)
      drawRealisticEye(c, r * 0.24f, r * 0.22f, r * 0.058f, true, IRIS_BROWN)
      drawSleepZzz(c, r * 0.34f, -r * 0.10f, r, p)
      return
    }

    val isEat = action == PetAction.EAT
    val isGroom = action == PetAction.GROOM
    val chew = if (isEat || isGroom) sin(p * 5f) * r * 0.03f else 0f

    setSolid(INNER_EAR_PINK)
    c.drawOval(-r * 0.28f, r * 0.42f, -r * 0.06f, r * 0.54f, fill)
    c.drawOval(r * 0.08f, r * 0.42f, r * 0.30f, r * 0.54f, fill)
    drawShadedOval(c, -r * 0.50f, -r * 0.18f, r * 0.44f, r * 0.48f, light, coat, dark)
    drawShadedOval(c, -r * 0.14f, -r * 0.04f, r * 0.42f, r * 0.46f, AndroidColor.WHITE, belly, light)

    c.save()
    c.translate(r * 0.12f, -r * 0.04f + chew * 0.4f)
    c.rotate(look * 0.35f)
    c.save()
    c.rotate(twitch * 0.6f, -r * 0.06f, -r * 0.14f)
    drawShadedOval(c, -r * 0.16f, -r * 0.28f, r * 0.04f, -r * 0.06f, coat, dark, dark)
    setSolid(INNER_EAR_PINK)
    c.drawCircle(-r * 0.06f, -r * 0.16f, r * 0.05f, fill)
    c.restore()
    // Plump cheek pouch slightly puffed while nibbling
    val pouch = if (isEat) r * 0.04f else 0f
    drawShadedOval(c, -r * 0.12f, -r * 0.02f, r * 0.34f + pouch, r * 0.24f, AndroidColor.WHITE, belly, light)
    drawRealisticEye(c, r * 0.14f, -r * 0.02f, r * 0.064f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.32f, r * 0.08f, r * 0.036f, INNER_EAR_PINK)
    drawWhiskers(c, r * 0.24f, r * 0.12f, r * 0.18f)
    c.restore()

    // Sunflower seed held in paws during EAT
    if (isEat) {
      setSolid(AndroidColor.rgb(52, 58, 66))
      c.drawOval(r * 0.34f, r * 0.16f + chew, r * 0.50f, r * 0.28f + chew, fill)
      setSolid(INNER_EAR_PINK)
      c.drawCircle(r * 0.34f, r * 0.24f + chew, r * 0.055f, fill)
    } else if (moving) {
      drawFurTicks(c, -r * 0.20f, r * 0.16f, r, AndroidColor.argb(80, 120, 68, 22), 4)
    }
  }

  // ─────────────────────────────────────────────
  // 8. REALISTIC FALLOW DEER
  // ─────────────────────────────────────────────
  private fun drawDeer(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(214, 158, 102)
    val coat = AndroidColor.rgb(174, 114, 62)
    val dark = AndroidColor.rgb(106, 62, 28)
    val cream = AndroidColor.rgb(246, 236, 212)
    val hoof = AndroidColor.rgb(38, 32, 28)

    if (action == PetAction.SLEEP) {
      drawShadedOval(c, -r * 0.64f, -r * 0.02f, r * 0.56f, r * 0.46f, light, coat, dark)
      setSolid(cream)
      c.drawCircle(-r * 0.30f, r * 0.14f, r * 0.052f, fill)
      c.drawCircle(-r * 0.06f, r * 0.20f, r * 0.044f, fill)
      drawShadedOval(c, r * 0.18f, -r * 0.12f, r * 0.46f, r * 0.32f, light, coat, dark)
      drawDeerHead(c, r * 0.36f, -r * 0.10f, r, blink, twitch, light, coat, dark, cream, 12f)
      drawSleepZzz(c, r * 0.52f, -r * 0.34f, r, p)
      return
    }

    val isGraze = action == PetAction.EAT
    // Short deer tail
    setSolid(cream)
    c.drawOval(-r * 0.72f, r * 0.04f, -r * 0.54f, r * 0.22f, fill)

    // Slender long articulated legs with dark hooves
    drawQuadrupedLegs(c, -r * 0.40f, r * 0.28f, r * 0.14f, r * 0.66f, r * 0.14f, r * 0.07f, dark, light, coat, hoof, p, moving)
    // Graceful body
    setLinearBodyFill(-r * 0.16f, r * 0.28f, light, coat, dark)
    path.reset()
    path.moveTo(-r * 0.62f, r * 0.02f)
    path.cubicTo(-r * 0.48f, -r * 0.20f, 0f, -r * 0.16f, r * 0.36f, -r * 0.10f)
    path.cubicTo(r * 0.50f, r * 0.04f, r * 0.44f, r * 0.26f, r * 0.20f, r * 0.26f)
    path.cubicTo(-r * 0.10f, r * 0.24f, -r * 0.44f, r * 0.30f, -r * 0.62f, r * 0.02f)
    path.close()
    c.drawPath(path, fill)
    fill.shader = null
    // Delicate fallow spots
    setSolid(cream)
    c.drawCircle(-r * 0.34f, r * 0.04f, r * 0.046f, fill)
    c.drawCircle(-r * 0.14f, r * 0.08f, r * 0.040f, fill)
    c.drawCircle(r * 0.06f, r * 0.02f, r * 0.044f, fill)

    drawQuadrupedLegs(c, -r * 0.40f, r * 0.28f, r * 0.14f, r * 0.66f, r * 0.14f, r * 0.07f, dark, light, coat, hoof, p, moving, backOnly = true)
    drawQuadrupedLegs(c, -r * 0.40f, r * 0.28f, r * 0.14f, r * 0.66f, r * 0.14f, r * 0.07f, dark, light, coat, hoof, p, moving, frontOnly = true)

    if (isGraze) {
      drawGrassTuft(c, r * 0.78f, r * 0.66f, r * 0.9f)
      // Neck lowered toward ground
      drawShadedOval(c, r * 0.24f, -r * 0.04f, r * 0.62f, r * 0.36f, light, coat, dark)
      drawDeerHead(c, r * 0.56f, r * 0.36f + sin(p * 3f) * r * 0.04f, r, blink, twitch, light, coat, dark, cream, 44f)
    } else {
      // Proud upright neck
      drawShadedOval(c, r * 0.18f, -r * 0.46f, r * 0.44f, r * 0.16f, light, coat, dark)
      drawDeerHead(c, r * 0.34f, -r * 0.44f, r, blink, twitch, light, coat, dark, cream, look * 0.55f)
    }
  }

  private fun drawDeerHead(
    c: Canvas, hx: Float, hy: Float, r: Float, blink: Boolean, twitch: Float,
    light: Int, coat: Int, dark: Int, cream: Int, tilt: Float,
  ) {
    c.save()
    c.translate(hx, hy)
    c.rotate(tilt)
    // Branching natural antlers
    stroke.color = dark
    stroke.strokeWidth = r * 0.055f
    c.drawLine(-r * 0.06f, -r * 0.16f, -r * 0.22f, -r * 0.66f, stroke)
    c.drawLine(-r * 0.14f, -r * 0.44f, r * 0.02f, -r * 0.58f, stroke)
    c.drawLine(r * 0.06f, -r * 0.16f, r * 0.16f, -r * 0.68f, stroke)
    c.drawLine(r * 0.11f, -r * 0.46f, r * 0.26f, -r * 0.60f, stroke)

    c.save()
    c.rotate(twitch * 0.7f, -r * 0.16f, -r * 0.06f)
    drawShadedOval(c, -r * 0.42f, -r * 0.20f, -r * 0.10f, r * 0.00f, light, coat, dark)
    c.restore()
    drawShadedOval(c, -r * 0.18f, -r * 0.20f, r * 0.42f, r * 0.14f, light, coat, dark)
    drawShadedOval(c, r * 0.08f, 0f, r * 0.36f, r * 0.12f, cream, light, coat)
    drawRealisticEye(c, r * 0.04f, -r * 0.04f, r * 0.062f, blink, IRIS_BROWN)
    drawRealNose(c, r * 0.40f, -r * 0.02f, r * 0.044f)
    c.restore()
  }
}
