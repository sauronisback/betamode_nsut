package com.betamode.app.accessibility

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveGuideSession(
    val isActive: Boolean = false,
    val goalIntent: String = "",
    val targetAppPackage: String = "",
    val localTargetName: String? = null,
    val localContactNumber: String? = null,
    val typedContactName: String? = null,
    val photoWasPicked: Boolean = false,
    val shownSendStep: Boolean = false,
    val awaitingSendFinish: Boolean = false,
    val shownMessageSendStep: Boolean = false,
    val awaitingMessageFinish: Boolean = false,
    val voiceRecordingActive: Boolean = false,
    val shownVoiceSendStep: Boolean = false,
    val awaitingVoiceFinish: Boolean = false,
    val voiceDraftCancelled: Boolean = false,
    val awaitingSaveFinish: Boolean = false,
    val awaitingCallStart: Boolean = false,
    val suppressedIndices: Set<Int> = emptySet(),
    val candidateCountShown: Int = 0,
    val isCompleted: Boolean = false,
    val completedGoalIntent: String = "",
    val completedName: String? = null,
)

object GuideSessionManager {
    private val _session = MutableStateFlow(ActiveGuideSession())
    val session: StateFlow<ActiveGuideSession> = _session.asStateFlow()

    fun startSession(
        goalIntent: String,
        targetAppPackage: String,
        localTargetName: String? = null,
        localContactNumber: String? = null,
    ) {
        _session.value = ActiveGuideSession(
            isActive = true,
            goalIntent = goalIntent,
            targetAppPackage = targetAppPackage,
            localTargetName = localTargetName,
            localContactNumber = localContactNumber,
        )
    }

    fun markPhotoPicked() {
        _session.value = _session.value.copy(photoWasPicked = true, suppressedIndices = emptySet())
    }

    fun markSendStepShown() {
        _session.value = _session.value.copy(shownSendStep = true)
    }

    fun resetGalleryState() {
        _session.value = _session.value.copy(
            photoWasPicked = false,
            shownSendStep = false,
            awaitingSendFinish = false,
            suppressedIndices = emptySet(),
        )
    }

    fun markAwaitingSendFinish() {
        _session.value = _session.value.copy(awaitingSendFinish = true)
    }

    fun markMessageSendStepShown() {
        _session.value = _session.value.copy(shownMessageSendStep = true)
    }

    fun resetMessageSendState() {
        _session.value = _session.value.copy(
            shownMessageSendStep = false,
            awaitingMessageFinish = false,
        )
    }

    fun markAwaitingMessageFinish() {
        _session.value = _session.value.copy(awaitingMessageFinish = true)
    }

    fun markVoiceRecordingActive() {
        _session.value = _session.value.copy(
            voiceRecordingActive = true,
            voiceDraftCancelled = false,
        )
    }

    fun markVoiceSendStepShown() {
        _session.value = _session.value.copy(
            shownVoiceSendStep = true,
            voiceRecordingActive = true,
            voiceDraftCancelled = false,
        )
    }

    fun markVoiceDraftCancelled() {
        _session.value = _session.value.copy(
            voiceRecordingActive = false,
            shownVoiceSendStep = false,
            awaitingVoiceFinish = false,
            voiceDraftCancelled = true,
        )
    }

    fun resetVoiceState() {
        _session.value = _session.value.copy(
            voiceRecordingActive = false,
            shownVoiceSendStep = false,
            awaitingVoiceFinish = false,
            voiceDraftCancelled = false,
        )
    }

    fun markAwaitingVoiceFinish() {
        _session.value = _session.value.copy(
            awaitingVoiceFinish = true,
            voiceDraftCancelled = false,
        )
    }

    fun markAwaitingSaveFinish() {
        _session.value = _session.value.copy(awaitingSaveFinish = true)
    }

    fun markAwaitingCallStart() {
        _session.value = _session.value.copy(awaitingCallStart = true)
    }

    fun suppressIndex(index: Int) {
        val current = _session.value
        _session.value = current.copy(
            suppressedIndices = current.suppressedIndices + index,
            candidateCountShown = current.candidateCountShown + 1,
        )
    }

    fun clearSuppressed() {
        _session.value = _session.value.copy(suppressedIndices = emptySet(), candidateCountShown = 0)
    }

    fun updateTypedContactName(name: String) {
        val clean = name.trim()
        if (clean.length >= 2) {
            _session.value = _session.value.copy(typedContactName = clean)
        }
    }

    fun markCompleted() {
        val current = _session.value
        val finalName = current.typedContactName?.takeIf { it.isNotBlank() } ?: current.localTargetName
        _session.value = ActiveGuideSession(
            isActive = false,
            isCompleted = true,
            completedGoalIntent = current.goalIntent,
            completedName = finalName,
        )
    }

    fun clearCompletion() {
        _session.value = ActiveGuideSession()
    }

    fun stopSession() {
        _session.value = ActiveGuideSession()
    }

    fun isAllowedGuidePackage(pkg: String): Boolean {
        if (pkg.isBlank() || pkg == "com.betamode.app") return false
        val session = _session.value
        if (!session.isActive) return false
        return when (session.goalIntent) {
            "send_photo" -> {
                pkg.startsWith("com.whatsapp") ||
                    pkg.contains("providers.media") ||
                    pkg.contains("gallery3d") ||
                    pkg.contains("apps.photos") ||
                    pkg.contains("permissioncontroller")
            }
            "whatsapp_message", "whatsapp_voice_msg",
            "whatsapp_video_call", "whatsapp_voice_call" -> {
                pkg.startsWith("com.whatsapp") ||
                    pkg.contains("permissioncontroller")
            }
            "save_contact" -> {
                pkg.contains("contacts") || pkg.contains("dialer")
            }
            "call_contact" -> {
                pkg.contains("contacts") ||
                    pkg.contains("dialer") ||
                    pkg.contains("incallui") ||
                    pkg.contains("telecom") ||
                    pkg.contains("permissioncontroller")
            }
            "youtube_bhajan" -> {
                pkg == "com.google.android.youtube" || pkg.startsWith("com.google.android.youtube")
            }
            else -> false
        }
    }

    fun launchTargetApp(context: Context, goalIntent: String): Boolean {
        val pm = context.packageManager
        val intent: Intent? = when (goalIntent) {
            "send_photo", "whatsapp_message", "whatsapp_voice_msg",
            "whatsapp_video_call", "whatsapp_voice_call" -> {
                pm.getLaunchIntentForPackage("com.whatsapp")
                    ?: pm.getLaunchIntentForPackage("com.whatsapp.w4b")
            }
            "save_contact", "call_contact" -> {
                pm.getLaunchIntentForPackage("com.samsung.android.app.contacts")
                    ?: pm.getLaunchIntentForPackage("com.google.android.contacts")
                    ?: pm.getLaunchIntentForPackage("com.android.contacts")
                    ?: Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
            }
            else -> null
        }
        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            try {
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
    }
}

