package com.example.ui.weather3d

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Shared gyroscope / rotation-vector tilt tracker producing smooth, screen-rotation-aware
 * 3D parallax coordinates in [-1f, 1f].
 *
 * Uses TYPE_GAME_ROTATION_VECTOR / TYPE_ROTATION_VECTOR when available for jitter-free
 * gyroscope fusion, and falls back to TYPE_GRAVITY / TYPE_ACCELEROMETER.
 * Auto-calibrates around the user's comfortable holding angle so tilts left/right/up/down
 * immediately produce unmistakable multi-layer depth.
 */
class DeviceTiltTracker(
  context: Context,
  private val onTiltChanged: ((x: Float, y: Float) -> Unit)? = null,
) : SensorEventListener {

  private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  private val displayManager = context.applicationContext.getSystemService(DisplayManager::class.java)
  private val rotationSensor: Sensor? =
    sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
      ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
  private val gravitySensor: Sensor? =
    if (rotationSensor == null) {
      sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } else {
      null
    }

  private val rotationMatrix = FloatArray(9)
  private val remappedMatrix = FloatArray(9)
  private val orientationAngles = FloatArray(3)

  private var registered = false
  private var calibrated = false
  private var neutralX = 0f
  private var neutralY = 0f
  private var targetX = 0f
  private var targetY = 0f
  private var smoothX = 0f
  private var smoothY = 0f

  val currentX: Float get() = smoothX
  val currentY: Float get() = smoothY
  val hasSensor: Boolean get() = rotationSensor != null || gravitySensor != null

  fun start() {
    val active = rotationSensor ?: gravitySensor ?: return
    if (registered) return
    calibrated = false
    try {
      sensorManager?.registerListener(this, active, SensorManager.SENSOR_DELAY_GAME)
      registered = true
    } catch (_: Throwable) {
      registered = false
    }
  }

  fun stop() {
    if (!registered) return
    try {
      sensorManager?.unregisterListener(this)
    } catch (_: Throwable) {
      // Ignore teardown errors
    }
    registered = false
    calibrated = false
    targetX = 0f
    targetY = 0f
  }

  fun resetNeutral() {
    calibrated = false
  }

  /** Smoothly interpolates toward the latest target tilt. Returns (smoothX, smoothY). */
  fun step(dt: Float, enabled: Boolean): Pair<Float, Float> {
    val damp = (dt * 9.5f).coerceIn(0f, 1f)
    val tx = if (enabled) targetX else 0f
    val ty = if (enabled) targetY else 0f
    smoothX += (tx - smoothX) * damp
    smoothY += (ty - smoothY) * damp
    return smoothX to smoothY
  }

  override fun onSensorChanged(event: SensorEvent?) {
    val e = event ?: return
    val rawTiltX: Float
    val rawTiltY: Float

    val displayRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    if (e.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR || e.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
      SensorManager.getRotationMatrixFromVector(rotationMatrix, e.values)
      val (axisX, axisY) =
        when (displayRotation) {
          Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
          Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
          Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
          else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
      SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
      SensorManager.getOrientation(remappedMatrix, orientationAngles)
      // orientationAngles[2] = roll (-PI..PI), [1] = pitch (-PI/2..PI/2)
      rawTiltX = orientationAngles[2]
      rawTiltY = orientationAngles[1]
    } else {
      if (e.values.size < 3) return
      val rawX = e.values[0]
      val rawY = e.values[1]
      val rawZ = e.values[2]
      val (rx, ry) =
        when (displayRotation) {
          Surface.ROTATION_90 -> -rawY to rawX
          Surface.ROTATION_180 -> -rawX to -rawY
          Surface.ROTATION_270 -> rawY to -rawX
          else -> rawX to rawY
        }
      rawTiltX = atan2(-rx, hypot(ry, rawZ).coerceAtLeast(0.1f))
      rawTiltY = atan2(ry, rawZ)
    }

    if (!calibrated) {
      neutralX = rawTiltX
      neutralY = rawTiltY
      calibrated = true
    } else {
      // Very gentle drift toward current posture so changing from sitting to lying down re-centers naturally
      neutralX += (rawTiltX - neutralX) * 0.008f
      neutralY += (rawTiltY - neutralY) * 0.008f
    }

    // Wrap delta cleanly around +/-PI and map ~19 degrees (0.33 rad) -> full +/-1.0 range
    val dx = wrapAngleRad(rawTiltX - neutralX)
    val dy = wrapAngleRad(rawTiltY - neutralY)
    val maxTiltRad = 0.33f
    targetX = (-dx / maxTiltRad).coerceIn(-1f, 1f)
    targetY = (dy / maxTiltRad).coerceIn(-1f, 1f)
    onTiltChanged?.invoke(targetX, targetY)
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

  private fun wrapAngleRad(angle: Float): Float {
    var a = angle
    val pi = Math.PI.toFloat()
    while (a > pi) a -= 2f * pi
    while (a < -pi) a += 2f * pi
    return a
  }
}

/**
 * Compose helper providing smooth, live gyroscope 3D parallax coordinates for in-app previews.
 */
@Composable
fun rememberDeviceTiltParallax(
  enabled: Boolean,
  strength: Float = 1.0f,
): State<Pair<Float, Float>> {
  val context = LocalContext.current
  val safeStrength = strength.coerceIn(0.20f, 2.00f)
  val state = remember { mutableStateOf(0f to 0f) }

  DisposableEffect(context, enabled, safeStrength) {
    if (!enabled) {
      state.value = 0f to 0f
      return@DisposableEffect onDispose {}
    }
    var sx = 0f
    var sy = 0f
    val tracker = DeviceTiltTracker(context) { tx, ty ->
      val scaledX = (tx * safeStrength).coerceIn(-1.45f, 1.45f)
      val scaledY = (ty * safeStrength).coerceIn(-1.20f, 1.20f)
      sx += (scaledX - sx) * 0.24f
      sy += (scaledY - sy) * 0.24f
      state.value = sx to sy
    }
    tracker.start()
    onDispose {
      tracker.stop()
    }
  }
  return state
}
