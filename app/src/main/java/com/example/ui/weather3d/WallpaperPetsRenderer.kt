package com.example.ui.weather3d

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.data.model.PetMovement
import com.example.data.model.WallpaperPetType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rich behavioral states for wallpaper pets so each species does far more
 * than simply walking or flying back and forth.
 */
enum class PetAction {
  MOVE,
  REST,
  SLEEP,
  EAT,
  GROOM,
  PLAY,
}

/**
 * Autonomous free-roaming behavior controller for up to 2 lifelike wallpaper pets.
 * Drives natural movement (opposite-phase gait, parabolic hops, soaring/darting flight),
 * species-specific behaviors (sleeping curled up, grooming, grazing/eating, playing,
 * croaking/tongue-flick, belly-sliding, bamboo nibbling, flower nectar sipping,
 * shell-tucking, hooting, chirping), curious head-tilts, blinking, ear twitches,
 * and brief friendly encounters when two pets cross paths.
 */
class WallpaperPetsRenderer(seed: Int = 2026) {

  private class PetAgent(
    var x: Float,
    var y: Float,
    var targetX: Float,
    var targetY: Float,
    var facingRight: Boolean,
    var phase: Float,
    var action: PetAction = PetAction.MOVE,
    var actionTimerSec: Float = 0f,
    var actionDurationSec: Float = 0f,
    var blinkTimer: Float,
    var earTwitchTimer: Float,
    var lookTargetDeg: Float = 0f,
    var lookCurrentDeg: Float = 0f,
    var lookSwitchTimer: Float = 1.4f,
    var interactCooldownSec: Float = 0f,
    var socialSparkleSec: Float = 0f,
    var lastType: WallpaperPetType = WallpaperPetType.NONE,
  )

  private val rng = Random(seed)
  private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private var lastShadowRadius = -1f
  private var cachedGroundShadow: RadialGradient? = null

  private val agent1 = PetAgent(
    x = 0.28f,
    y = 0.80f,
    targetX = 0.72f,
    targetY = 0.80f,
    facingRight = true,
    phase = 0f,
    blinkTimer = 1.8f,
    earTwitchTimer = 2.6f,
  )
  private val agent2 = PetAgent(
    x = 0.74f,
    y = 0.76f,
    targetX = 0.24f,
    targetY = 0.76f,
    facingRight = false,
    phase = 1.6f,
    blinkTimer = 2.9f,
    earTwitchTimer = 1.9f,
  )

  fun step(
    dtSeconds: Float,
    pet1: WallpaperPetType,
    pet2: WallpaperPetType,
  ) {
    // Allow larger dt (up to ~0.085s) so 15 FPS stepping advances smoothly without slow-motion
    val dt = dtSeconds.coerceIn(0f, 0.085f)
    if (dt <= 0f) return
    stepAgent(agent1, pet1, dt)
    stepAgent(agent2, pet2, dt)

    // Brief friendly encounter + gentle separation when two active pets meet
    if (pet1 != WallpaperPetType.NONE && pet2 != WallpaperPetType.NONE) {
      val dx = agent2.x - agent1.x
      val dy = agent2.y - agent1.y
      val dist = hypot(dx, dy)
      if (dist in 0.001f..0.18f) {
        if (agent1.interactCooldownSec <= 0f && agent2.interactCooldownSec <= 0f &&
          agent1.action != PetAction.SLEEP && agent2.action != PetAction.SLEEP
        ) {
          agent1.facingRight = dx > 0f
          agent2.facingRight = dx < 0f
          agent1.socialSparkleSec = 2.0f
          agent2.socialSparkleSec = 2.0f
          agent1.interactCooldownSec = 14f
          agent2.interactCooldownSec = 14f
          agent1.action = PetAction.PLAY
          agent1.actionDurationSec = 2.4f
          agent1.actionTimerSec = 2.4f
          agent2.action = PetAction.PLAY
          agent2.actionDurationSec = 2.4f
          agent2.actionTimerSec = 2.4f
        }
        if (dist < 0.145f) {
          val push = (0.145f - dist) * dt * 0.55f
          val nx = dx / dist
          agent1.x = (agent1.x - nx * push).coerceIn(0.08f, 0.92f)
          agent2.x = (agent2.x + nx * push).coerceIn(0.08f, 0.92f)
        }
      }
    }
  }

  private fun stepAgent(agent: PetAgent, type: WallpaperPetType, dt: Float) {
    if (type == WallpaperPetType.NONE) {
      agent.lastType = type
      return
    }
    if (agent.lastType != type) {
      agent.lastType = type
      val isFly = type.movement == PetMovement.FLY
      agent.y = if (isFly) 0.28f + rng.nextFloat() * 0.36f else 0.72f + rng.nextFloat() * 0.16f
      pickNewTarget(agent, type)
      agent.action = PetAction.MOVE
      agent.actionTimerSec = 0f
      agent.actionDurationSec = 0f
      agent.lookCurrentDeg = 0f
      agent.lookTargetDeg = 0f
      agent.socialSparkleSec = 0f
    }

    if (agent.interactCooldownSec > 0f) agent.interactCooldownSec -= dt
    if (agent.socialSparkleSec > 0f) agent.socialSparkleSec -= dt

    // Natural blinking cadence
    agent.blinkTimer -= dt
    if (agent.blinkTimer <= -0.17f) {
      agent.blinkTimer = 2.1f + rng.nextFloat() * 3.2f
    }

    // Periodic quick ear flick micro-animation
    agent.earTwitchTimer -= dt
    if (agent.earTwitchTimer <= -0.26f) {
      agent.earTwitchTimer = 2.4f + rng.nextFloat() * 4.0f
    }

    // Active stationary/signature behavior
    if (agent.action != PetAction.MOVE && agent.actionTimerSec > 0f) {
      agent.actionTimerSec -= dt
      val speedMult = when (agent.action) {
        PetAction.SLEEP -> 1.15f
        PetAction.PLAY -> if (type == WallpaperPetType.PENGUIN) 4.4f else 4.8f
        PetAction.EAT -> 3.6f
        PetAction.GROOM -> 3.4f
        else -> if (type.movement == PetMovement.FLY) 5.2f else 2.2f
      }
      agent.phase += dt * speedMult

      // Penguin belly-slides forward smoothly during PLAY!
      if (type == WallpaperPetType.PENGUIN && agent.action == PetAction.PLAY) {
        val dir = if (agent.facingRight) 1f else -1f
        val nextX = agent.x + dir * dt * 0.088f
        if (nextX !in 0.09f..0.91f) {
          agent.facingRight = !agent.facingRight
        } else {
          agent.x = nextX
        }
      }

      // Bee buzzes around a tiny blooming flower in a figure-8 during EAT/PLAY
      if ((type == WallpaperPetType.BEE || type == WallpaperPetType.BUTTERFLY) &&
        (agent.action == PetAction.EAT || agent.action == PetAction.PLAY)
      ) {
        // gentle hover wobble handled in drawAgent
      }

      // Curious look-around head tilts during rest pauses
      if (agent.action == PetAction.REST || agent.action == PetAction.PLAY) {
        agent.lookSwitchTimer -= dt
        if (agent.lookSwitchTimer <= 0f) {
          agent.lookSwitchTimer = 0.65f + rng.nextFloat() * 1.1f
          val roll = rng.nextFloat()
          agent.lookTargetDeg = when {
            roll < 0.38f -> -10f - rng.nextFloat() * 6f
            roll < 0.76f -> 10f + rng.nextFloat() * 6f
            else -> 0f
          }
        }
      } else {
        agent.lookTargetDeg = 0f
      }
      agent.lookCurrentDeg += (agent.lookTargetDeg - agent.lookCurrentDeg) * (dt * 4.5f).coerceAtMost(1f)

      if (agent.actionTimerSec <= 0f) {
        agent.action = PetAction.MOVE
        agent.actionDurationSec = 0f
        pickNewTarget(agent, type)
      }
      return
    }

    // Smoothly center head when resuming movement
    agent.lookCurrentDeg += (0f - agent.lookCurrentDeg) * (dt * 5.2f).coerceAtMost(1f)

    val dx = agent.targetX - agent.x
    val dy = agent.targetY - agent.y
    val dist = hypot(dx, dy)

    if (dist < 0.025f) {
      val nextAction = pickSpeciesAction(type)
      val duration = when (nextAction) {
        PetAction.SLEEP -> 5.0f + rng.nextFloat() * 3.8f
        PetAction.EAT -> 3.0f + rng.nextFloat() * 2.2f
        PetAction.GROOM -> 2.8f + rng.nextFloat() * 1.8f
        PetAction.PLAY -> 2.6f + rng.nextFloat() * 2.0f
        PetAction.REST -> 1.8f + rng.nextFloat() * 1.6f
        PetAction.MOVE -> 0f
      }
      agent.action = nextAction
      agent.actionDurationSec = duration
      agent.actionTimerSec = duration
      agent.lookSwitchTimer = 0.25f
      if (nextAction == PetAction.MOVE) {
        pickNewTarget(agent, type)
      }
      return
    }

    val speed = when (type) {
      WallpaperPetType.TURTLE -> 0.036f
      WallpaperPetType.BEE, WallpaperPetType.BIRD -> 0.140f
      WallpaperPetType.BUTTERFLY, WallpaperPetType.OWL -> 0.098f
      WallpaperPetType.RABBIT, WallpaperPetType.FROG -> 0.095f
      WallpaperPetType.DEER -> 0.088f
      WallpaperPetType.FOX, WallpaperPetType.DOG -> 0.084f
      else -> 0.068f
    }

    val stepDist = (speed * dt).coerceAtMost(dist)
    agent.x = (agent.x + (dx / dist) * stepDist).coerceIn(0.07f, 0.93f)
    agent.y = (agent.y + (dy / dist) * stepDist).coerceIn(
      if (type.movement == PetMovement.FLY) 0.16f else 0.64f,
      if (type.movement == PetMovement.FLY) 0.76f else 0.89f,
    )
    if (abs(dx) > 0.004f) {
      agent.facingRight = dx > 0f
    }
    agent.phase += dt * when (type.movement) {
      PetMovement.FLY -> 6.4f
      PetMovement.HOP -> 5.8f
      PetMovement.WALK -> 5.6f
    }
  }

  private fun pickSpeciesAction(type: WallpaperPetType): PetAction {
    val r = rng.nextFloat()
    return when (type) {
      WallpaperPetType.CAT -> when {
        r < 0.26f -> PetAction.GROOM
        r < 0.50f -> PetAction.SLEEP
        r < 0.74f -> PetAction.PLAY // stretch / pounce crouch
        r < 0.88f -> PetAction.EAT
        else -> PetAction.REST
      }
      WallpaperPetType.DOG -> when {
        r < 0.34f -> PetAction.PLAY // play bow / wag
        r < 0.60f -> PetAction.EAT // sniff & nibble
        r < 0.78f -> PetAction.SLEEP
        r < 0.90f -> PetAction.GROOM
        else -> PetAction.REST
      }
      WallpaperPetType.FOX -> when {
        r < 0.32f -> PetAction.PLAY // agile pounce
        r < 0.56f -> PetAction.SLEEP // tail-wrapped curl
        r < 0.76f -> PetAction.EAT // sniff ground
        r < 0.90f -> PetAction.GROOM
        else -> PetAction.REST
      }
      WallpaperPetType.RABBIT -> when {
        r < 0.34f -> PetAction.EAT // graze grass
        r < 0.64f -> PetAction.PLAY // stand tall alert look
        r < 0.84f -> PetAction.GROOM // wash face
        else -> PetAction.SLEEP
      }
      WallpaperPetType.PANDA -> when {
        r < 0.42f -> PetAction.EAT // chew fresh bamboo
        r < 0.68f -> PetAction.SLEEP // nap on tummy
        r < 0.88f -> PetAction.PLAY // happy bamboo wave
        else -> PetAction.REST
      }
      WallpaperPetType.BEAR -> when {
        r < 0.34f -> PetAction.PLAY // stand tall & wave
        r < 0.62f -> PetAction.EAT // forage berry/grass
        r < 0.84f -> PetAction.SLEEP
        else -> PetAction.REST
      }
      WallpaperPetType.HAMSTER -> when {
        r < 0.44f -> PetAction.EAT // hold & nibble sunflower seed
        r < 0.68f -> PetAction.GROOM // rub cheeks
        r < 0.88f -> PetAction.SLEEP
        else -> PetAction.PLAY
      }
      WallpaperPetType.DEER -> when {
        r < 0.44f -> PetAction.EAT // graze calmly
        r < 0.68f -> PetAction.PLAY // proud prance
        r < 0.86f -> PetAction.SLEEP
        else -> PetAction.REST
      }
      WallpaperPetType.PENGUIN -> when {
        r < 0.42f -> PetAction.PLAY // joyful belly-slide!
        r < 0.68f -> PetAction.GROOM // flap flippers / shake
        r < 0.86f -> PetAction.REST
        else -> PetAction.SLEEP
      }
      WallpaperPetType.DUCK -> when {
        r < 0.34f -> PetAction.PLAY // flap & splash droplets
        r < 0.66f -> PetAction.EAT // peck ground
        r < 0.84f -> PetAction.GROOM // preen wing
        else -> PetAction.SLEEP
      }
      WallpaperPetType.OWL -> when {
        r < 0.38f -> PetAction.PLAY // hoot with soft sound rings
        r < 0.66f -> PetAction.SLEEP // tucked perched nap
        r < 0.86f -> PetAction.GROOM // ruffle feathers
        else -> PetAction.REST
      }
      WallpaperPetType.BIRD -> when {
        r < 0.42f -> PetAction.PLAY // sing musical notes
        r < 0.72f -> PetAction.EAT // peck seed
        r < 0.88f -> PetAction.GROOM
        else -> PetAction.REST
      }
      WallpaperPetType.BUTTERFLY, WallpaperPetType.BEE -> when {
        r < 0.48f -> PetAction.EAT // sip nectar from blooming flower
        r < 0.76f -> PetAction.PLAY // figure-8 dance with sparkles
        else -> PetAction.REST
      }
      WallpaperPetType.TURTLE -> when {
        r < 0.38f -> PetAction.PLAY // peek/retract inside shell
        r < 0.68f -> PetAction.EAT // munch leaf
        r < 0.88f -> PetAction.SLEEP
        else -> PetAction.REST
      }
      WallpaperPetType.FROG -> when {
        r < 0.40f -> PetAction.PLAY // croak sac + tongue flick
        r < 0.68f -> PetAction.EAT // catch tiny fly
        r < 0.86f -> PetAction.REST
        else -> PetAction.SLEEP
      }
      WallpaperPetType.NONE -> PetAction.REST
    }
  }

  private fun pickNewTarget(agent: PetAgent, type: WallpaperPetType) {
    agent.targetX = 0.09f + rng.nextFloat() * 0.82f
    agent.targetY =
      if (type.movement == PetMovement.FLY) {
        0.18f + rng.nextFloat() * 0.54f
      } else {
        0.65f + rng.nextFloat() * 0.22f
      }
  }

  private fun ensureGroundShadow(radius: Float) {
    if (abs(radius - lastShadowRadius) > 0.5f || cachedGroundShadow == null) {
      lastShadowRadius = radius
      cachedGroundShadow = RadialGradient(
        0f, 0f, radius.coerceAtLeast(2f),
        intArrayOf(
          AndroidColor.argb(115, 2, 6, 23),
          AndroidColor.argb(52, 2, 6, 23),
          AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
  }

  fun draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    pet1: WallpaperPetType,
    pet2: WallpaperPetType,
    sizeScale: Float,
    parallaxX: Float = 0f,
    parallaxY: Float = 0f,
  ) {
    if (pet1 == WallpaperPetType.NONE && pet2 == WallpaperPetType.NONE) return
    val baseRadius = (minOf(width, height) * 0.076f).coerceIn(22f, 72f) * sizeScale.coerceIn(0.55f, 1.85f)

    // Draw higher/further pet first for natural depth layering
    val first = Pair(agent1, pet1)
    val second = Pair(agent2, pet2)
    val ordered = if (agent1.y <= agent2.y) listOf(first, second) else listOf(second, first)

    ordered.forEach { (agent, type) ->
      if (type != WallpaperPetType.NONE) {
        drawAgent(canvas, width, height, agent, type, baseRadius, parallaxX, parallaxY)
      }
    }
  }

  private fun drawAgent(
    canvas: Canvas,
    width: Float,
    height: Float,
    agent: PetAgent,
    type: WallpaperPetType,
    baseRadius: Float,
    parallaxX: Float,
    parallaxY: Float,
  ) {
    val isMoving = agent.action == PetAction.MOVE
    val isBlinking = agent.blinkTimer < 0f || agent.action == PetAction.SLEEP
    val actionProgress =
      if (agent.actionDurationSec > 0f) {
        (1f - agent.actionTimerSec / agent.actionDurationSec).coerceIn(0f, 1f)
      } else {
        0f
      }
    val earTwitch =
      if (agent.earTwitchTimer < 0f && agent.action != PetAction.SLEEP) {
        val t = (-agent.earTwitchTimer / 0.26f).coerceIn(0f, 1f)
        sin(t * PI.toFloat() * 3f) * (1f - t) * 14f
      } else {
        0f
      }

    var px = agent.x * width + parallaxX * width * 0.028f
    val groundY = agent.y * height + parallaxY * height * 0.018f

    var offsetY = when (type.movement) {
      PetMovement.FLY -> sin(agent.phase * 0.9f) * baseRadius * 0.34f
      PetMovement.HOP -> if (isMoving) -abs(sin(agent.phase * 0.85f)) * baseRadius * 0.82f else 0f
      PetMovement.WALK -> if (isMoving) -abs(sin(agent.phase)) * baseRadius * 0.09f else 0f
    }

    // Extra expressive displacement for specific actions
    if (agent.action == PetAction.PLAY && type == WallpaperPetType.DEER) {
      offsetY = -abs(sin(agent.phase * 1.15f)) * baseRadius * 0.52f
    } else if (agent.action == PetAction.PLAY && (type == WallpaperPetType.BEE || type == WallpaperPetType.BUTTERFLY)) {
      px += sin(agent.phase * 0.85f) * baseRadius * 0.45f
      offsetY = sin(agent.phase * 1.7f) * baseRadius * 0.24f
    } else if (agent.action == PetAction.EAT && (type == WallpaperPetType.BEE || type == WallpaperPetType.BUTTERFLY)) {
      offsetY = sin(agent.phase * 0.9f) * baseRadius * 0.08f
    } else if (agent.action == PetAction.SLEEP && type.movement != PetMovement.FLY) {
      offsetY = baseRadius * 0.14f
    } else if (agent.action == PetAction.PLAY && type == WallpaperPetType.PENGUIN) {
      offsetY = baseRadius * 0.22f
    }

    // Soft feathered radial shadow grounded beneath each pet
    ensureGroundShadow(baseRadius * 0.92f)
    shadowPaint.shader = cachedGroundShadow
    val shadowWidthScale = when {
      agent.action == PetAction.SLEEP -> 1.18f
      type == WallpaperPetType.PENGUIN && agent.action == PetAction.PLAY -> 1.24f
      else -> 1.05f
    }
    if (type.movement != PetMovement.FLY) {
      val airFactor = (1f - (abs(offsetY) / (baseRadius * 1.6f))).coerceIn(0.45f, 1f)
      shadowPaint.alpha = (airFactor * 240f).toInt()
      canvas.save()
      canvas.translate(px, groundY + baseRadius * 0.56f)
      canvas.scale(airFactor * shadowWidthScale, 0.23f * airFactor)
      canvas.drawCircle(0f, 0f, baseRadius * 0.92f, shadowPaint)
      canvas.restore()
    } else {
      shadowPaint.alpha = 52
      canvas.save()
      canvas.translate(px, groundY + baseRadius * 1.35f)
      canvas.scale(0.68f, 0.16f)
      canvas.drawCircle(0f, 0f, baseRadius * 0.92f, shadowPaint)
      canvas.restore()
    }

    canvas.save()
    canvas.translate(px, groundY + offsetY)
    if (!agent.facingRight && type != WallpaperPetType.BUTTERFLY && type != WallpaperPetType.FROG && type != WallpaperPetType.OWL) {
      canvas.scale(-1f, 1f)
    }

    // Subtle organic squash/stretch while hopping or breathing gently while sleeping/resting
    if (type.movement == PetMovement.HOP && isMoving) {
      val stretch = 1f + sin(agent.phase * 1.7f) * 0.08f
      canvas.scale(1f / stretch, stretch)
    } else if (agent.action == PetAction.SLEEP) {
      val breath = sin(agent.phase * 1.35f) * 0.036f
      canvas.scale(1f + breath * 0.45f, 1f - breath)
    } else if (!isMoving) {
      val breath = sin(agent.phase * 1.3f) * 0.018f
      canvas.scale(1f - breath * 0.4f, 1f + breath)
    }

    WallpaperPetArt.drawPet(
      canvas = canvas,
      type = type,
      r = baseRadius,
      phase = agent.phase,
      isBlinking = isBlinking,
      isMoving = isMoving,
      lookAngle = agent.lookCurrentDeg,
      earTwitch = earTwitch,
      action = agent.action,
      actionProgress = actionProgress,
    )
    canvas.restore()

    // Unflipped world-space social sparkle when two pets greet each other
    if (agent.socialSparkleSec > 0f) {
      val alpha = (agent.socialSparkleSec / 2.0f).coerceIn(0f, 1f)
      WallpaperPetArt.drawFriendlySparkle(canvas, px, groundY + offsetY - baseRadius * 0.95f, baseRadius * 0.28f, alpha, agent.phase)
    }
  }

  /** Helper for Robolectric/testing to read pet1/pet2 normalized position. */
  fun debugPosition(slot: Int): Pair<Float, Float> =
    if (slot == 1) agent1.x to agent1.y else agent2.x to agent2.y

  /** Helper for Robolectric/testing to inspect pet1/pet2 active behavioral state. */
  fun debugAction(slot: Int): PetAction =
    if (slot == 1) agent1.action else agent2.action

  companion object {
    /** Draws a centered animated avatar preview for the Studio pet selector chips. */
    fun drawStaticPreview(
      canvas: Canvas,
      cx: Float,
      cy: Float,
      size: Float,
      type: WallpaperPetType,
      animTimeSec: Float = 0f,
    ) {
      if (type == WallpaperPetType.NONE) return
      val phase = (animTimeSec / 2.4f) * (2.0 * PI).toFloat()
      val look = sin(phase * 0.5f) * 5f
      val twitch = if (sin(phase * 1.5f) > 0.92f) sin(phase * 6f) * 8f else 0f
      canvas.save()
      canvas.translate(cx, cy)
      WallpaperPetArt.drawPet(
        canvas = canvas,
        type = type,
        r = size * 0.44f,
        phase = phase,
        isBlinking = false,
        isMoving = true,
        lookAngle = look,
        earTwitch = twitch,
        action = PetAction.MOVE,
        actionProgress = 0.5f,
      )
      canvas.restore()
    }
  }
}
