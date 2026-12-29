package com.betamode.app.safety

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GeneralHelperStopReason {
    MAX_STEPS,
    MAX_MISSES,
    MODEL_NOT_SURE,
    TIMEOUT,
    RATE_LIMIT,
    OFFLINE,
    BAD_RESPONSE,
    BLOCKED_SCREEN,
    UNSAFE_GOAL,
}

data class GeneralHelperSessionState(
    val isActive: Boolean = false,
    val scrubbedGoal: String = "",
    val targetPackage: String = "",
    val stepCount: Int = 0,
    val missCount: Int = 0,
    val awaitingScreenChange: Boolean = false,
    val lastScreenSig: String? = null,
    val stopReason: GeneralHelperStopReason? = null,
)

/**
 * Tracks opt-in General Helper (beta) session state independently of the 7 core workflows and YouTube.
 * Enforces max 8 steps and max 2 misses with screen-change verification after each tap.
 */
object GeneralHelperSession {
    const val MAX_STEPS = 8
    const val MAX_MISSES = 2

    private val _state = MutableStateFlow(GeneralHelperSessionState())
    val state: StateFlow<GeneralHelperSessionState> = _state.asStateFlow()

    fun start(scrubbedGoal: String, targetPackage: String) {
        _state.value = GeneralHelperSessionState(
            isActive = true,
            scrubbedGoal = scrubbedGoal,
            targetPackage = targetPackage,
        )
    }

    fun stop(reason: GeneralHelperStopReason? = null) {
        _state.value = GeneralHelperSessionState(
            isActive = false,
            stopReason = reason,
        )
    }

    fun screenSignature(payload: GeneralHelperPayload): String {
        return "${payload.app}|${payload.controls.joinToString(",") { "${it.n}:${it.role}:${it.label}" }}"
    }

    /**
     * Checks whether the screen changed after the previous prompt.
     * Returns null if still within limits, or GeneralHelperStopReason.MAX_MISSES if stopped.
     */
    fun verifyScreenChangedIfAwaiting(newScreenSig: String): GeneralHelperStopReason? {
        val current = _state.value
        if (!current.isActive || !current.awaitingScreenChange) return null
        val changed = current.lastScreenSig != null && newScreenSig != current.lastScreenSig
        return if (changed) {
            _state.value = current.copy(awaitingScreenChange = false, missCount = 0)
            null
        } else {
            val nextMisses = current.missCount + 1
            if (nextMisses >= MAX_MISSES) {
                stop(GeneralHelperStopReason.MAX_MISSES)
                GeneralHelperStopReason.MAX_MISSES
            } else {
                _state.value = current.copy(awaitingScreenChange = false, missCount = nextMisses)
                null
            }
        }
    }

    /**
     * Records a guided step prompt (TAP / SCROLL / BACK).
     * Returns MAX_STEPS if the cap is reached so caller stops cleanly.
     */
    fun recordGuidedStep(screenSig: String): GeneralHelperStopReason? {
        val current = _state.value
        if (!current.isActive) return GeneralHelperStopReason.MODEL_NOT_SURE
        val nextSteps = current.stepCount + 1
        return if (nextSteps > MAX_STEPS) {
            stop(GeneralHelperStopReason.MAX_STEPS)
            GeneralHelperStopReason.MAX_STEPS
        } else {
            _state.value = current.copy(
                stepCount = nextSteps,
                awaitingScreenChange = true,
                lastScreenSig = screenSig,
            )
            null
        }
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun mapNotSureReason(reason: NotSureReason): GeneralHelperStopReason = when (reason) {
        NotSureReason.TIMEOUT -> GeneralHelperStopReason.TIMEOUT
        NotSureReason.RATE_LIMIT -> GeneralHelperStopReason.RATE_LIMIT
        NotSureReason.OFFLINE -> GeneralHelperStopReason.OFFLINE
        NotSureReason.BAD_RESPONSE, NotSureReason.NO_API_KEY -> GeneralHelperStopReason.BAD_RESPONSE
        NotSureReason.MODEL_NOT_SURE -> GeneralHelperStopReason.MODEL_NOT_SURE
    }
}

