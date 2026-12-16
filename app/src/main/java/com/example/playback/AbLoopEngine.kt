package com.example.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AbLoopState(
    val isEnabled: Boolean = false,
    val pointAMs: Long? = null,
    val pointBMs: Long? = null
) {
    val isReady: Boolean
        get() = isEnabled && pointAMs != null && pointBMs != null && pointBMs > pointAMs + 300L
}

/**
 * Shared real-time coordinator between PlaybackService, PlayerController, and UI sheets for:
 * - A-B Loop verse/chorus section looping
 * - Smooth Sleep Timer exponential volume fade-out factor (1.0 -> 0.0 over final 8s)
 * - Notification / Lock Screen Favorite + Repeat callbacks
 */
object PlaybackControlBridge {

    private val _abLoopState = MutableStateFlow(AbLoopState())
    val abLoopState: StateFlow<AbLoopState> = _abLoopState.asStateFlow()

    @Volatile
    var sleepFadeMultiplier: Float = 1.0f
        private set

    @Volatile
    var notificationFavoriteHandler: (() -> Unit)? = null

    fun setPointA(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _abLoopState.update { current ->
            val currentB = current.pointBMs
            if (currentB != null && currentB <= clamped + 400L) {
                AbLoopState(isEnabled = false, pointAMs = clamped, pointBMs = null)
            } else {
                current.copy(
                    pointAMs = clamped,
                    isEnabled = currentB != null && currentB > clamped + 400L
                )
            }
        }
    }

    fun setPointB(positionMs: Long, durationMs: Long = Long.MAX_VALUE) {
        val clamped = positionMs.coerceIn(400L, durationMs.coerceAtLeast(400L))
        _abLoopState.update { current ->
            val a = current.pointAMs ?: 0L
            val safeA = if (a >= clamped - 400L) (clamped - 2_000L).coerceAtLeast(0L) else a
            AbLoopState(
                isEnabled = true,
                pointAMs = safeA,
                pointBMs = clamped
            )
        }
    }

    fun nudgeA(deltaMs: Long, durationMs: Long) {
        _abLoopState.update { current ->
            val a = current.pointAMs ?: return@update current
            val maxA = ((current.pointBMs ?: durationMs) - 400L).coerceAtLeast(0L)
            current.copy(pointAMs = (a + deltaMs).coerceIn(0L, maxA))
        }
    }

    fun nudgeB(deltaMs: Long, durationMs: Long) {
        _abLoopState.update { current ->
            val b = current.pointBMs ?: return@update current
            val minB = ((current.pointAMs ?: 0L) + 400L)
            val maxB = durationMs.coerceAtLeast(minB)
            current.copy(pointBMs = (b + deltaMs).coerceIn(minB, maxB))
        }
    }

    fun toggleEnabled() {
        _abLoopState.update { current ->
            if (current.pointAMs != null && current.pointBMs != null &&
                current.pointBMs > current.pointAMs + 300L
            ) {
                current.copy(isEnabled = !current.isEnabled)
            } else {
                current
            }
        }
    }

    fun clearAbLoop() {
        _abLoopState.value = AbLoopState()
    }

    fun updateSleepFadeMultiplier(multiplier: Float) {
        sleepFadeMultiplier = multiplier.coerceIn(0f, 1f)
    }

    fun resetSleepFade() {
        sleepFadeMultiplier = 1f
    }
}
