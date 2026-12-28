package com.example.ui.weather3d

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Shader
import com.example.data.model.WallpaperPetType
import kotlin.math.abs
import kotlin.math.sin

/**
 * Realistic birds, insects, reptiles, and amphibians companion module to [WallpaperPetArt].
 * Includes signature behaviors: penguin belly-slide, duck splash/flap, owl hoot ripples,
 * bird song notes, butterfly landing on a blooming flower, bee buzzing over pollen,
 * turtle retracting/peeking from its domed shell, and frog croaking sac + fly-catching tongue.
 */
object WallpaperPetArtExtra {

  fun drawExtraPet(
    c: Canvas,
    type: WallpaperPetType,
    r: Float,
    p: Float,
    blink: Boolean,
    moving: Boolean,
    look: Float,
    twitch: Float,
    action: PetAction,
    actionProgress: Float,
  ) {
    when (type) {
      WallpaperPetType.PENGUIN -> drawPenguin(c, r, p, blink, moving, look, action)
      WallpaperPetType.DUCK -> drawDuck(c, r, p, blink, moving, look, action)
      WallpaperPetType.OWL -> drawOwl(c, r, p, blink, look, twitch, action)
      WallpaperPetType.BIRD -> drawBird(c, r, p, blink, look, action)
      WallpaperPetType.BUTTERFLY -> drawButterfly(c, r, p, action)
      WallpaperPetType.BEE -> drawBee(c, r, p, blink, look, action)
      WallpaperPetType.TURTLE -> drawTurtle(c, r, p, blink, moving, look, action, actionProgress)
      WallpaperPetType.FROG -> drawFrog(c, r, p, blink, look, action)
      else -> Unit
    }
  }

  private fun drawPenguin(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, action: PetAction,
  ) {
    val body = AndroidColor.rgb(30, 41, 59)
    val bodyLight = AndroidColor.rgb(71, 85, 105)
    val belly = AndroidColor.rgb(246, 248, 250)
    val beak = AndroidColor.rgb(245, 158, 11)
    val fill = WallpaperPetArt.fill
    val path = WallpaperPetArt.path

    if (action == PetAction.PLAY) {
      // Joyful belly-slide across the ice with flippers swept back & snow puffs!
      WallpaperPetArt.setSolid(AndroidColor.argb(175, 224, 242, 254))
      for (i in 0..2) {
        val drift = ((p * 0.6f + i * 0.33f) % 1f)
        c.drawCircle(-r * (0.58f + drift * 0.42f), r * (0.30f - drift * 0.16f), r * (0.09f - drift * 0.05f), fill)
      }
      c.save()
      c.rotate(8f)
      WallpaperPetArt.drawShadedOval(c, -r * 0.68f, -r * 0.14f, r * 0.62f, r * 0.36f, bodyLight, body, AndroidColor.rgb(15, 23, 42))
      WallpaperPetArt.drawShadedOval(c, -r * 0.56f, r * 0.06f, r * 0.48f, r * 0.36f, AndroidColor.WHITE, belly, AndroidColor.rgb(203, 213, 225))
      // Swept-back flipper
      c.save()
      c.rotate(-18f + sin(p * 3f) * 8f, r * 0.08f, r * 0.02f)
      WallpaperPetArt.drawShadedOval(c, -r * 0.42f, -r * 0.06f, r * 0.10f, r * 0.14f, bodyLight, body, body)
      c.restore()
      // Beak & happy eye
      WallpaperPetArt.setSolid(beak)
      path.reset()
      path.moveTo(r * 0.54f, -r * 0.02f); path.lineTo(r * 0.88f, r * 0.08f); path.lineTo(r * 0.52f, r * 0.14f); path.close()
      c.drawPath(path, fill)
      WallpaperPetArt.drawRealisticEye(c, r * 0.44f, 0f, r * 0.068f, blink, WallpaperPetArt.IRIS_BROWN)
      c.restore()
      return
    }

    val waddle = if (moving) sin(p * 1.4f) * 8f else 0f
    c.save()
    c.rotate(waddle)
    // Webbed orange feet
    WallpaperPetArt.setSolid(beak)
    c.drawOval(-r * 0.24f, r * 0.44f, r * 0.04f, r * 0.58f, fill)
    c.drawOval(r * 0.02f, r * 0.44f, r * 0.34f, r * 0.58f, fill)
    // Sleek upright torso
    WallpaperPetArt.drawShadedOval(c, -r * 0.36f, -r * 0.48f, r * 0.36f, r * 0.50f, bodyLight, body, AndroidColor.rgb(15, 23, 42))
    WallpaperPetArt.drawShadedOval(c, -r * 0.18f, -r * 0.22f, r * 0.32f, r * 0.46f, AndroidColor.WHITE, belly, AndroidColor.rgb(203, 213, 225))
    // Flipper flap when grooming
    val flap = if (action == PetAction.GROOM) sin(p * 4.5f) * 28f else sin(p) * 8f
    c.save()
    c.rotate(-16f + flap, -r * 0.02f, -r * 0.08f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.16f, -r * 0.10f, r * 0.06f, r * 0.36f, bodyLight, body, body)
    c.restore()
    // Head
    c.save()
    c.rotate(if (action == PetAction.SLEEP) 22f else look * 0.35f, r * 0.06f, -r * 0.30f)
    WallpaperPetArt.setSolid(beak)
    path.reset()
    path.moveTo(r * 0.28f, -r * 0.34f); path.lineTo(r * 0.56f, -r * 0.24f); path.lineTo(r * 0.28f, -r * 0.18f); path.close()
    c.drawPath(path, fill)
    WallpaperPetArt.drawRealisticEye(c, r * 0.18f, -r * 0.32f, r * 0.066f, blink, WallpaperPetArt.IRIS_BROWN)
    c.restore()
    c.restore()
    if (action == PetAction.SLEEP) WallpaperPetArt.drawSleepZzz(c, r * 0.30f, -r * 0.52f, r, p)
  }

  private fun drawDuck(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, action: PetAction,
  ) {
    val bodyLight = AndroidColor.rgb(246, 240, 222)
    val body = AndroidColor.rgb(218, 206, 178)
    val bodyDark = AndroidColor.rgb(154, 140, 112)
    val headGreen = AndroidColor.rgb(22, 128, 72)
    val headLight = AndroidColor.rgb(52, 178, 108)
    val bill = AndroidColor.rgb(234, 162, 34)
    val fill = WallpaperPetArt.fill
    val path = WallpaperPetArt.path

    val step = if (moving) sin(p * 1.4f) * r * 0.08f else 0f
    WallpaperPetArt.setSolid(bill)
    c.drawOval(-r * 0.22f - step, r * 0.40f, r * 0.06f - step, r * 0.52f, fill)
    c.drawOval(r * 0.04f + step, r * 0.40f, r * 0.32f + step, r * 0.52f, fill)

    // Classic mallard drake plumage
    WallpaperPetArt.drawShadedOval(c, -r * 0.62f, -r * 0.06f, r * 0.48f, r * 0.44f, bodyLight, body, bodyDark)
    // Wing flap & splash droplets during PLAY
    val wingFlap = if (action == PetAction.PLAY) sin(p * 5f) * 30f else if (action == PetAction.GROOM) 14f else 0f
    c.save()
    c.rotate(-wingFlap, -r * 0.04f, r * 0.04f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.48f, -r * 0.04f, r * 0.16f, r * 0.28f, body, bodyDark, AndroidColor.rgb(74, 85, 104))
    // Blue iridescent speculum feather stripe
    WallpaperPetArt.setSolid(AndroidColor.rgb(37, 99, 235))
    c.drawRect(-r * 0.34f, r * 0.08f, -r * 0.12f, r * 0.18f, fill)
    c.restore()

    if (action == PetAction.PLAY) {
      WallpaperPetArt.setSolid(AndroidColor.argb(180, 125, 211, 252))
      for (i in 0..2) {
        val t = ((p * 0.8f + i * 0.33f) % 1f)
        c.drawCircle(-r * 0.42f + i * r * 0.40f, r * (0.44f - sin(t * Math.PI.toFloat()) * 0.38f), r * 0.055f, fill)
      }
    }
    if (action == PetAction.EAT) WallpaperPetArt.drawGrassTuft(c, r * 0.72f, r * 0.52f, r * 0.75f)

    // White collar ring + glossy emerald head
    val neckDrop = if (action == PetAction.EAT) r * 0.26f else 0f
    c.save()
    c.translate(r * 0.36f, -r * 0.24f + neckDrop)
    c.rotate(if (action == PetAction.EAT) 34f else if (action == PetAction.SLEEP) -28f else look * 0.45f)
    WallpaperPetArt.setSolid(AndroidColor.WHITE)
    c.drawRect(-r * 0.14f, r * 0.12f, r * 0.12f, r * 0.20f, fill)
    WallpaperPetArt.drawShadedOval(c, -r * 0.22f, -r * 0.22f, r * 0.24f, r * 0.18f, headLight, headGreen, AndroidColor.rgb(12, 74, 42))
    WallpaperPetArt.setSolid(bill)
    path.reset()
    path.moveTo(r * 0.18f, -r * 0.04f); path.quadTo(r * 0.52f, -r * 0.02f, r * 0.48f, r * 0.10f); path.lineTo(r * 0.18f, r * 0.10f); path.close()
    c.drawPath(path, fill)
    WallpaperPetArt.drawRealisticEye(c, r * 0.08f, -r * 0.06f, r * 0.062f, blink, WallpaperPetArt.IRIS_AMBER)
    c.restore()
    if (action == PetAction.SLEEP) WallpaperPetArt.drawSleepZzz(c, r * 0.40f, -r * 0.44f, r, p)
  }

  private fun drawOwl(
    c: Canvas, r: Float, p: Float, blink: Boolean, look: Float,
    twitch: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(184, 148, 112)
    val brown = AndroidColor.rgb(122, 86, 54)
    val dark = AndroidColor.rgb(66, 44, 24)
    val cream = AndroidColor.rgb(242, 230, 206)
    val fill = WallpaperPetArt.fill
    val stroke = WallpaperPetArt.stroke
    val path = WallpaperPetArt.path

    val isMove = action == PetAction.MOVE
    val isHoot = action == PetAction.PLAY
    val flap = if (isMove) sin(p * 2.2f) * 28f else if (action == PetAction.GROOM) sin(p * 3.8f) * 14f else 0f

    // Layered feathered wings
    c.save()
    c.rotate(-14f - flap, -r * 0.36f, -r * 0.06f)
    WallpaperPetArt.drawShadedOval(c, -r * 1.02f, -r * 0.22f, -r * 0.24f, r * 0.26f, brown, dark, AndroidColor.rgb(42, 28, 14))
    c.restore()
    c.save()
    c.rotate(14f + flap, r * 0.36f, -r * 0.06f)
    WallpaperPetArt.drawShadedOval(c, r * 0.24f, -r * 0.22f, r * 1.02f, r * 0.26f, brown, dark, AndroidColor.rgb(42, 28, 14))
    c.restore()

    // Compact plumed owl body
    WallpaperPetArt.drawShadedOval(c, -r * 0.48f, -r * 0.50f, r * 0.48f, r * 0.52f, light, brown, dark)
    // Ear tufts
    c.save()
    c.rotate(twitch * 0.5f, -r * 0.26f, -r * 0.44f)
    WallpaperPetArt.setSolid(dark)
    path.reset()
    path.moveTo(-r * 0.32f, -r * 0.40f); path.lineTo(-r * 0.48f, -r * 0.72f); path.lineTo(-r * 0.14f, -r * 0.46f); path.close()
    c.drawPath(path, fill)
    c.restore()
    c.save()
    c.rotate(-twitch * 0.5f, r * 0.26f, -r * 0.44f)
    WallpaperPetArt.setSolid(dark)
    path.reset()
    path.moveTo(r * 0.14f, -r * 0.46f); path.lineTo(r * 0.48f, -r * 0.72f); path.lineTo(r * 0.32f, -r * 0.40f); path.close()
    c.drawPath(path, fill)
    c.restore()

    // Barred chest feathers
    WallpaperPetArt.drawShadedOval(c, -r * 0.32f, 0f, r * 0.32f, r * 0.48f, AndroidColor.WHITE, cream, light)
    stroke.color = AndroidColor.argb(145, 92, 62, 34)
    stroke.strokeWidth = r * 0.032f
    for (row in 0..2) {
      val ry = r * (0.14f + row * 0.11f)
      c.drawArc(-r * 0.20f, ry - r * 0.06f, 0f, ry + r * 0.06f, 20f, 140f, false, stroke)
      c.drawArc(0f, ry - r * 0.06f, r * 0.20f, ry + r * 0.06f, 20f, 140f, false, stroke)
    }

    // Facial disc + piercing golden-amber owl eyes
    c.save()
    c.rotate(look * 0.5f, 0f, -r * 0.16f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.36f, -r * 0.38f, r * 0.02f, 0f, cream, light, brown)
    WallpaperPetArt.drawShadedOval(c, -r * 0.02f, -r * 0.38f, r * 0.36f, 0f, cream, light, brown)
    WallpaperPetArt.drawRealisticEye(c, -r * 0.16f, -r * 0.20f, r * 0.095f, blink, WallpaperPetArt.IRIS_AMBER)
    WallpaperPetArt.drawRealisticEye(c, r * 0.16f, -r * 0.20f, r * 0.095f, blink, WallpaperPetArt.IRIS_AMBER)
    // Hooked dark horn beak
    WallpaperPetArt.setSolid(AndroidColor.rgb(66, 54, 40))
    path.reset()
    path.moveTo(-r * 0.07f, -r * 0.08f); path.lineTo(r * 0.07f, -r * 0.08f); path.lineTo(0f, r * 0.08f); path.close()
    c.drawPath(path, fill)
    c.restore()

    if (isHoot) WallpaperPetArt.drawSoundRipples(c, r * 0.38f, -r * 0.10f, r, p)
    if (action == PetAction.SLEEP) WallpaperPetArt.drawSleepZzz(c, r * 0.36f, -r * 0.50f, r, p)
  }

  private fun drawBird(
    c: Canvas, r: Float, p: Float, blink: Boolean, look: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(125, 198, 238)
    val blue = AndroidColor.rgb(52, 134, 198)
    val deep = AndroidColor.rgb(24, 72, 128)
    val chest = AndroidColor.rgb(234, 138, 76)
    val fill = WallpaperPetArt.fill
    val path = WallpaperPetArt.path

    val isMove = action == PetAction.MOVE
    val flap = if (isMove) sin(p * 3.0f) * 34f else if (action == PetAction.GROOM) sin(p * 4f) * 14f else 0f

    // Forked tail feathers
    fill.shader = LinearGradient(-r * 0.96f, -r * 0.18f, -r * 0.44f, r * 0.22f, blue, deep, Shader.TileMode.CLAMP)
    path.reset()
    path.moveTo(-r * 0.44f, r * 0.02f); path.lineTo(-r * 0.98f, -r * 0.20f); path.lineTo(-r * 0.86f, r * 0.22f); path.close()
    c.drawPath(path, fill)
    fill.shader = null

    // Robin-bluebird natural proportions
    WallpaperPetArt.drawShadedOval(c, -r * 0.54f, -r * 0.32f, r * 0.52f, r * 0.42f, light, blue, deep)
    WallpaperPetArt.drawShadedOval(c, -r * 0.16f, -r * 0.02f, r * 0.44f, r * 0.40f, AndroidColor.rgb(252, 192, 142), chest, AndroidColor.rgb(176, 82, 34))
    c.save()
    c.rotate(flap, -r * 0.06f, -r * 0.08f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.52f, -r * 0.34f, r * 0.14f, r * 0.08f, blue, deep, AndroidColor.rgb(12, 42, 82))
    c.restore()

    c.save()
    c.rotate(if (action == PetAction.EAT) 28f else look * 0.35f, r * 0.28f, -r * 0.08f)
    WallpaperPetArt.setSolid(AndroidColor.rgb(66, 56, 48))
    path.reset()
    path.moveTo(r * 0.46f, -r * 0.16f); path.lineTo(r * 0.82f, -r * 0.06f); path.lineTo(r * 0.44f, r * 0.02f); path.close()
    c.drawPath(path, fill)
    WallpaperPetArt.drawRealisticEye(c, r * 0.28f, -r * 0.14f, r * 0.072f, blink, WallpaperPetArt.IRIS_BLUE)
    c.restore()

    if (action == PetAction.PLAY) WallpaperPetArt.drawMusicNotes(c, r * 0.58f, -r * 0.24f, r, p)
  }

  private fun drawButterfly(c: Canvas, r: Float, p: Float, action: PetAction) {
    val isSipping = action == PetAction.EAT
    val scaleX =
      if (isSipping) 0.52f + abs(sin(p * 1.1f)) * 0.48f
      else 0.30f + abs(sin(p * 3.1f)) * 0.70f

    if (isSipping || action == PetAction.PLAY) {
      WallpaperPetArt.drawFlower(c, 0f, r * 0.52f, r * 1.05f, AndroidColor.rgb(251, 191, 36))
    }

    val fill = WallpaperPetArt.fill
    val stroke = WallpaperPetArt.stroke
    val path = WallpaperPetArt.path

    // Monarch-inspired natural amber/obsidian wing pattern
    c.save()
    c.scale(scaleX, 1f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.96f, -r * 0.72f, -r * 0.04f, r * 0.12f, AndroidColor.rgb(251, 191, 36), AndroidColor.rgb(234, 118, 28), AndroidColor.rgb(28, 24, 22), AndroidColor.rgb(24, 20, 18))
    WallpaperPetArt.drawShadedOval(c, r * 0.04f, -r * 0.72f, r * 0.96f, r * 0.12f, AndroidColor.rgb(251, 191, 36), AndroidColor.rgb(234, 118, 28), AndroidColor.rgb(28, 24, 22), AndroidColor.rgb(24, 20, 18))
    WallpaperPetArt.drawShadedOval(c, -r * 0.74f, 0f, -r * 0.06f, r * 0.68f, AndroidColor.rgb(251, 191, 36), AndroidColor.rgb(218, 98, 24), AndroidColor.rgb(28, 24, 22), AndroidColor.rgb(24, 20, 18))
    WallpaperPetArt.drawShadedOval(c, r * 0.06f, 0f, r * 0.74f, r * 0.68f, AndroidColor.rgb(251, 191, 36), AndroidColor.rgb(218, 98, 24), AndroidColor.rgb(28, 24, 22), AndroidColor.rgb(24, 20, 18))
    // Delicate black veins
    stroke.color = AndroidColor.rgb(24, 20, 18)
    stroke.strokeWidth = r * 0.032f
    c.drawLine(-r * 0.10f, -r * 0.10f, -r * 0.80f, -r * 0.44f, stroke)
    c.drawLine(-r * 0.10f, -r * 0.06f, -r * 0.86f, -r * 0.14f, stroke)
    c.drawLine(r * 0.10f, -r * 0.10f, r * 0.80f, -r * 0.44f, stroke)
    c.drawLine(r * 0.10f, -r * 0.06f, r * 0.86f, -r * 0.14f, stroke)
    // White margin dots
    WallpaperPetArt.setSolid(AndroidColor.WHITE)
    c.drawCircle(-r * 0.82f, -r * 0.34f, r * 0.042f, fill)
    c.drawCircle(r * 0.82f, -r * 0.34f, r * 0.042f, fill)
    c.restore()

    WallpaperPetArt.drawShadedOval(c, -r * 0.09f, -r * 0.42f, r * 0.09f, r * 0.56f, AndroidColor.rgb(66, 62, 58), WallpaperPetArt.EYE_PUPIL, AndroidColor.rgb(10, 10, 12))
    stroke.color = WallpaperPetArt.EYE_PUPIL
    stroke.strokeWidth = r * 0.038f
    path.reset()
    path.moveTo(-r * 0.03f, -r * 0.40f); path.quadTo(-r * 0.16f, -r * 0.68f, -r * 0.26f, -r * 0.74f)
    path.moveTo(r * 0.03f, -r * 0.40f); path.quadTo(r * 0.16f, -r * 0.68f, r * 0.26f, -r * 0.74f)
    c.drawPath(path, stroke)
  }

  private fun drawBee(
    c: Canvas, r: Float, p: Float, blink: Boolean, look: Float, action: PetAction,
  ) {
    if (action == PetAction.EAT || action == PetAction.PLAY) {
      WallpaperPetArt.drawFlower(c, r * 0.10f, r * 0.58f, r * 0.95f, AndroidColor.rgb(244, 114, 182))
      // Golden pollen sparkles
      WallpaperPetArt.setSolid(AndroidColor.argb(190, 253, 224, 71))
      for (i in 0..2) {
        val t = ((p * 0.7f + i * 0.33f) % 1f)
        c.drawCircle(r * (0.04f + sin(t * 6f) * 0.28f), r * (0.48f - t * 0.38f), r * 0.042f, WallpaperPetArt.fill)
      }
    }
    val fill = WallpaperPetArt.fill
    val outline = WallpaperPetArt.outline
    val wingFlap = sin(p * 8.4f) * 20f
    WallpaperPetArt.setSolid(AndroidColor.argb(160, 224, 242, 254))
    outline.color = AndroidColor.argb(115, 148, 163, 184)
    outline.strokeWidth = r * 0.025f
    c.save()
    c.rotate(-25f + wingFlap, -r * 0.08f, -r * 0.26f)
    c.drawOval(-r * 0.44f, -r * 0.86f, r * 0.04f, -r * 0.18f, fill)
    c.drawOval(-r * 0.44f, -r * 0.86f, r * 0.04f, -r * 0.18f, outline)
    c.restore()
    c.save()
    c.rotate(15f - wingFlap, r * 0.12f, -r * 0.26f)
    c.drawOval(-r * 0.02f, -r * 0.82f, r * 0.42f, -r * 0.18f, fill)
    c.drawOval(-r * 0.02f, -r * 0.82f, r * 0.42f, -r * 0.18f, outline)
    c.restore()

    WallpaperPetArt.drawShadedOval(c, -r * 0.58f, -r * 0.32f, r * 0.56f, r * 0.38f, AndroidColor.rgb(250, 214, 72), AndroidColor.rgb(218, 164, 22), AndroidColor.rgb(142, 92, 12))
    WallpaperPetArt.setSolid(WallpaperPetArt.EYE_PUPIL)
    c.drawRoundRect(-r * 0.38f, -r * 0.26f, -r * 0.18f, r * 0.32f, r * 0.08f, r * 0.08f, fill)
    c.drawRoundRect(-r * 0.04f, -r * 0.30f, r * 0.16f, r * 0.35f, r * 0.08f, r * 0.08f, fill)
    c.save()
    c.rotate(look * 0.3f, r * 0.36f, 0f)
    WallpaperPetArt.drawRealisticEye(c, r * 0.36f, -r * 0.06f, r * 0.078f, blink, WallpaperPetArt.EYE_PUPIL)
    c.restore()
  }

  private fun drawTurtle(
    c: Canvas, r: Float, p: Float, blink: Boolean, moving: Boolean,
    look: Float, action: PetAction, actionProgress: Float,
  ) {
    val shellLight = AndroidColor.rgb(112, 148, 72)
    val shell = AndroidColor.rgb(66, 96, 42)
    val shellDark = AndroidColor.rgb(34, 52, 22)
    val skinLight = AndroidColor.rgb(154, 178, 114)
    val skin = AndroidColor.rgb(98, 122, 66)
    val fill = WallpaperPetArt.fill

    // Retract head & legs inside shell during SLEEP or PLAY peek-a-boo!
    val retractFraction = when (action) {
      PetAction.SLEEP -> 0.85f
      PetAction.PLAY -> (sin(actionProgress * Math.PI.toFloat() * 2f) * 0.5f + 0.5f) * 0.85f
      else -> 0f
    }
    val headShift = -r * 0.40f * retractFraction
    val step = if (moving) sin(p) * r * 0.08f else 0f

    if (retractFraction < 0.72f) {
      WallpaperPetArt.drawShadedOval(c, -r * 0.44f - step, r * 0.24f, -r * 0.16f - step, r * 0.54f, skinLight, skin, shellDark)
      WallpaperPetArt.drawShadedOval(c, r * 0.14f + step, r * 0.24f, r * 0.44f + step, r * 0.54f, skinLight, skin, shellDark)
    }

    // Head peeking out or tucked inside shell
    c.save()
    c.translate(headShift, if (action == PetAction.EAT) r * 0.14f else 0f)
    c.rotate(if (action == PetAction.EAT) 16f else look * 0.35f, r * 0.42f, r * 0.18f)
    WallpaperPetArt.drawShadedOval(c, r * 0.30f, -r * 0.06f, r * 0.86f, r * 0.34f, skinLight, skin, shell)
    WallpaperPetArt.drawRealisticEye(c, r * 0.64f, r * 0.08f, r * 0.068f, blink, WallpaperPetArt.IRIS_AMBER)
    c.restore()

    if (action == PetAction.EAT) WallpaperPetArt.drawGrassTuft(c, r * 0.90f, r * 0.48f, r * 0.80f)

    // Domed natural olive-brown carapace with hexagonal scutes
    WallpaperPetArt.setRadialFill(-r * 0.10f, r * 0.04f, r * 0.68f, shellLight, shell, shellDark)
    c.drawArc(-r * 0.74f, -r * 0.54f, r * 0.54f, r * 0.94f, 180f, 180f, true, fill)
    fill.shader = null
    WallpaperPetArt.setSolid(AndroidColor.argb(140, 34, 52, 22))
    c.drawOval(-r * 0.34f, -r * 0.40f, r * 0.14f, -r * 0.02f, fill)
    c.drawOval(-r * 0.60f, -r * 0.16f, -r * 0.24f, r * 0.14f, fill)
    c.drawOval(r * 0.06f, -r * 0.16f, r * 0.40f, r * 0.14f, fill)
    WallpaperPetArt.drawShadedOval(c, -r * 0.76f, r * 0.16f, r * 0.56f, r * 0.32f, shell, shellDark, AndroidColor.rgb(20, 34, 14))
    if (action == PetAction.SLEEP) WallpaperPetArt.drawSleepZzz(c, r * 0.10f, -r * 0.54f, r, p)
  }

  private fun drawFrog(
    c: Canvas, r: Float, p: Float, blink: Boolean, look: Float, action: PetAction,
  ) {
    val light = AndroidColor.rgb(122, 188, 92)
    val green = AndroidColor.rgb(66, 134, 52)
    val dark = AndroidColor.rgb(34, 78, 28)
    val belly = AndroidColor.rgb(228, 238, 206)
    val fill = WallpaperPetArt.fill
    val stroke = WallpaperPetArt.stroke

    val isCroak = action == PetAction.PLAY
    val isEatFly = action == PetAction.EAT
    val sacInflate = if (isCroak) abs(sin(p * 2.2f)) * r * 0.18f else 0f

    WallpaperPetArt.drawShadedOval(c, -r * 0.66f, r * 0.14f, -r * 0.14f, r * 0.58f, green, dark, AndroidColor.rgb(18, 48, 16))
    WallpaperPetArt.drawShadedOval(c, r * 0.14f, r * 0.14f, r * 0.66f, r * 0.58f, green, dark, AndroidColor.rgb(18, 48, 16))
    WallpaperPetArt.drawShadedOval(c, -r * 0.56f, -r * 0.22f, r * 0.56f, r * 0.54f, light, green, dark)
    WallpaperPetArt.drawShadedOval(c, -r * 0.36f, r * 0.04f, r * 0.36f, r * 0.50f + sacInflate, AndroidColor.WHITE, belly, light)

    c.save()
    c.rotate(look * 0.35f, 0f, -r * 0.18f)
    WallpaperPetArt.drawShadedOval(c, -r * 0.48f, -r * 0.54f, -r * 0.04f, -r * 0.10f, light, green, dark)
    WallpaperPetArt.drawShadedOval(c, r * 0.04f, -r * 0.54f, r * 0.48f, -r * 0.10f, light, green, dark)
    WallpaperPetArt.drawRealisticEye(c, -r * 0.26f, -r * 0.32f, r * 0.11f, blink, WallpaperPetArt.IRIS_AMBER)
    WallpaperPetArt.drawRealisticEye(c, r * 0.26f, -r * 0.32f, r * 0.11f, blink, WallpaperPetArt.IRIS_AMBER)
    stroke.color = dark
    stroke.strokeWidth = r * 0.042f
    c.drawArc(-r * 0.22f, -r * 0.10f, r * 0.22f, r * 0.06f, 15f, 150f, false, stroke)
    c.restore()

    if (isCroak) WallpaperPetArt.drawSoundRipples(c, r * 0.48f, -r * 0.04f, r, p)
    if (isEatFly) {
      val flick = abs(sin(p * 3.8f))
      val tx = r * (0.28f + flick * 0.68f)
      val ty = r * (-0.02f - flick * 0.26f)
      stroke.color = AndroidColor.rgb(240, 114, 134)
      stroke.strokeWidth = r * 0.055f
      c.drawLine(r * 0.22f, r * 0.02f, tx, ty, stroke)
      WallpaperPetArt.setSolid(WallpaperPetArt.EYE_PUPIL)
      c.drawCircle(r * 0.96f, -r * 0.28f, r * 0.048f, fill)
    }
    if (action == PetAction.SLEEP) WallpaperPetArt.drawSleepZzz(c, r * 0.34f, -r * 0.46f, r, p)
  }
}
