package com.betamode.app.safety

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GeneralHelperAuditSnapshot(
    val hasPayload: Boolean = false,
    val wasSentToCloud: Boolean = false,
    val appPackage: String = "",
    val blockedReason: String? = null,
    val exactJsonPayload: String = "",
    val controlCount: Int = 0,
    val droppedBanned: Int = 0,
    val droppedUnsafeOrUnknown: Int = 0,
    val droppedInputs: Int = 0,
    val droppedNonInteractiveOrText: Int = 0,
    val droppedDuplicatesOrCap: Int = 0,
) {
    val totalDropped: Int
        get() = droppedBanned + droppedUnsafeOrUnknown + droppedInputs +
            droppedNonInteractiveOrText + droppedDuplicatesOrCap
}

/**
 * Tracks the exact payload prepared (or sent) by General Helper (beta).
 * In Step A, wasSentToCloud is always false and What AI Sees displays "Not sent".
 */
object GeneralHelperAuditStore {
    private val _snapshot = MutableStateFlow(GeneralHelperAuditSnapshot())
    val snapshot: StateFlow<GeneralHelperAuditSnapshot> = _snapshot.asStateFlow()

    fun recordPreparedPayload(
        appPackage: String,
        result: SafetyBuildResult,
        wasSentToCloud: Boolean = false,
    ) {
        _snapshot.value = GeneralHelperAuditSnapshot(
            hasPayload = true,
            wasSentToCloud = wasSentToCloud && !result.isBlocked,
            appPackage = appPackage,
            blockedReason = result.blockedReason?.name,
            exactJsonPayload = result.exactJsonPayload,
            controlCount = result.payload?.controls?.size ?: 0,
            droppedBanned = result.droppedBanned,
            droppedUnsafeOrUnknown = result.droppedUnsafeOrUnknown,
            droppedInputs = result.droppedInputs,
            droppedNonInteractiveOrText = result.droppedNonInteractiveOrText,
            droppedDuplicatesOrCap = result.droppedDuplicatesOrCap,
        )
    }

    fun clear() {
        _snapshot.value = GeneralHelperAuditSnapshot()
    }
}

