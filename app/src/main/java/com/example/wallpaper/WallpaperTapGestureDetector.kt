package com.example.wallpaper

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Multi-tap gesture events emitted by [WallpaperTapGestureDetector].
 */
enum class TapGesture {
  SINGLE,
  DOUBLE,
  TRIPLE,
}

/**
 * Smart multi-tap detector for Android Live Wallpaper surfaces that distinguishes
 * deliberate single, double, and triple taps from launcher page swipe gestures.
 *
 * Pure Kotlin (no Android framework timers) so behavior is deterministic and unit-testable.
 * The host engine schedules [flushPendingGesture] using a Handler after [MULTI_TAP_WINDOW_MS].
 */
class WallpaperTapGestureDetector(
  private val multiTapWindowMs: Long = MULTI_TAP_WINDOW_MS,
  private val maxTapSlopPx: Float = MAX_TAP_SLOP_PX,
  private val swipeSuppressWindowMs: Long = SWIPE_SUPPRESS_WINDOW_MS,
  private val refreshCooldownMs: Long = MANUAL_REFRESH_COOLDOWN_MS,
) {

  private var lastSwipeOffset = Float.NaN
  private var lastSwipeUptimeMs = Long.MIN_VALUE / 2

  private var tapCount = 0
  private var anchorX = 0f
  private var anchorY = 0f
  private var lastTapUptimeMs = Long.MIN_VALUE / 2

  private var lastManualRefreshUptimeMs = Long.MIN_VALUE / 2

  /**
   * Notifies the detector of launcher horizontal page offset changes so accidental taps
   * triggered during or immediately after a swipe are ignored.
   */
  fun onSwipeOffsetChanged(xOffset: Float, uptimeMs: Long) {
    if (!lastSwipeOffset.isNaN() && abs(xOffset - lastSwipeOffset) > 0.012f) {
      lastSwipeUptimeMs = uptimeMs
      // Cancel any in-flight tap sequence if the user begins swiping between home pages
      if (tapCount > 0 && uptimeMs - lastTapUptimeMs <= multiTapWindowMs) {
        resetPending()
      }
    }
    lastSwipeOffset = xOffset
  }

  /**
   * Processes a wallpaper tap at ([x], [y]) and timestamp [uptimeMs].
   *
   * Returns a [TapResult]:
   * - [TapResult.Immediate]: fire [TapGesture.TRIPLE] right away (no need to wait longer).
   * - [TapResult.Pending]: wait [multiTapWindowMs] from [uptimeMs], then call [flushPendingGesture].
   * - [TapResult.Ignored]: tap occurred during/just after a swipe or invalid bounce.
   */
  fun onTap(x: Float, y: Float, uptimeMs: Long): TapResult {
    // Ignore taps triggered during or right after horizontal page scrolling
    if (uptimeMs - lastSwipeUptimeMs < swipeSuppressWindowMs) {
      resetPending()
      return TapResult.Ignored
    }

    val withinWindow = tapCount > 0 && (uptimeMs - lastTapUptimeMs) in MIN_TAP_GAP_MS..multiTapWindowMs
    val withinSlop = tapCount > 0 && hypot((x - anchorX).toDouble(), (y - anchorY).toDouble()) <= maxTapSlopPx

    if (withinWindow && withinSlop) {
      tapCount++
      lastTapUptimeMs = uptimeMs
      if (tapCount >= 3) {
        resetPending()
        return TapResult.Immediate(TapGesture.TRIPLE)
      }
      return TapResult.Pending(multiTapWindowMs)
    }

    // Ignore ultra-rapid duplicate hardware bounce (< 40 ms)
    if (tapCount > 0 && (uptimeMs - lastTapUptimeMs) in 0L until MIN_TAP_GAP_MS) {
      return TapResult.Ignored
    }

    // Start a fresh tap sequence anchored at this point
    tapCount = 1
    anchorX = x
    anchorY = y
    lastTapUptimeMs = uptimeMs
    return TapResult.Pending(multiTapWindowMs)
  }

  /**
   * Flushes a pending single or double tap once [multiTapWindowMs] has elapsed.
   * Returns null if no tap is pending or the window has not yet expired.
   */
  fun flushPendingGesture(uptimeMs: Long): TapGesture? {
    if (tapCount <= 0) return null
    if (uptimeMs - lastTapUptimeMs < multiTapWindowMs - 5L) return null
    val resolved = when (tapCount) {
      1 -> TapGesture.SINGLE
      2 -> TapGesture.DOUBLE
      else -> TapGesture.TRIPLE
    }
    resetPending()
    return resolved
  }

  /** Checks whether a single-tap manual refresh is allowed under the 30-second cooldown. */
  fun canTriggerManualRefresh(uptimeMs: Long): Boolean =
    (uptimeMs - lastManualRefreshUptimeMs) >= refreshCooldownMs

  /** Records that a manual refresh started at [uptimeMs]. */
  fun markManualRefreshTriggered(uptimeMs: Long) {
    lastManualRefreshUptimeMs = uptimeMs
  }

  /** Remaining cooldown in whole seconds (ceiling), or 0 when ready. */
  fun remainingCooldownSeconds(uptimeMs: Long): Int {
    val elapsed = uptimeMs - lastManualRefreshUptimeMs
    val remaining = refreshCooldownMs - elapsed
    if (remaining <= 0L) return 0
    return ((remaining + 999L) / 1000L).toInt().coerceAtLeast(1)
  }

  fun resetPending() {
    tapCount = 0
    lastTapUptimeMs = Long.MIN_VALUE / 2
  }

  sealed interface TapResult {
    data object Ignored : TapResult
    data class Pending(val flushDelayMs: Long) : TapResult
    data class Immediate(val gesture: TapGesture) : TapResult
  }

  companion object {
    const val MULTI_TAP_WINDOW_MS = 340L
    const val MIN_TAP_GAP_MS = 40L
    const val MAX_TAP_SLOP_PX = 96f
    const val SWIPE_SUPPRESS_WINDOW_MS = 200L
    const val MANUAL_REFRESH_COOLDOWN_MS = 30_000L
  }
}
