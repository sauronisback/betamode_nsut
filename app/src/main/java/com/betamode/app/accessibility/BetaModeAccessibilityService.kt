package com.betamode.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.betamode.app.MainActivity
import com.betamode.app.BuildConfig
import com.betamode.app.R
import com.betamode.app.ai.GuideDecision
import com.betamode.app.ai.OfflineFallbackEngine
import com.betamode.app.audio.BetaAudioEngine
import com.betamode.app.guide.YouTubeBhajanGuide
import com.betamode.app.data.BetaModePrefs
import com.betamode.app.data.VoiceClipType
import com.betamode.app.privacy.PrivacyAuditStore
import com.betamode.app.privacy.RawUiNode
import com.betamode.app.privacy.RemoteAccessGuard
import com.betamode.app.privacy.SensitivePackageGuard
import com.betamode.app.privacy.StrictAllowlistRedactor
import com.betamode.app.safety.GeneralHelperAuditStore
import com.betamode.app.safety.GeneralHelperChoice
import com.betamode.app.safety.GeneralHelperGroqClient
import com.betamode.app.safety.GeneralHelperSafetyLayer
import com.betamode.app.safety.GeneralHelperSession
import com.betamode.app.safety.GeneralHelperStopReason
import com.betamode.app.safety.NotSureReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.Locale

class BetaModeAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var evalJob: Job? = null
    private var ghEvalJob: Job? = null
    private val generalHelperClient = GeneralHelperGroqClient()
    private var ghLastCueText: String = ""
    private var ghLastSpokenSig: String = ""
    private var ghRetriedEmpty: Boolean = false
    private var ghLastWindowClass: String = ""

    private lateinit var prefs: BetaModePrefs
    private lateinit var audio: BetaAudioEngine
    private lateinit var overlay: SpotlightOverlayController

    private var lastCueText: String = ""
    private var lastUseRecordedTapClip: Boolean = false
    private var lastClipType: VoiceClipType = VoiceClipType.TAP_HERE
    private var lastTargetIndex: Int = -1
    private var lastTargetRect: Rect? = null
    private var lastAppPackage: String = ""
    private var lastSpokenSignature: String = ""
    private var voiceRecordingUiSeen: Boolean = false

    private var activeScamPackage: String? = null
    private var snoozedScamPackage: String? = null
    private var lastScamSpokenSignature: String = ""
    private var isPreviewScamActive: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        activeInstance = WeakReference(this)
        prefs = BetaModePrefs(this)
        audio = BetaAudioEngine(this, prefs)
        overlay = SpotlightOverlayController(
            context = this,
            prefs = prefs,
            onGoBack = {
                lastSpokenSignature = ""
                performGlobalAction(GLOBAL_ACTION_BACK)
            },
            onShowNextCandidate = {
                if (lastTargetIndex >= 0) {
                    lastSpokenSignature = ""
                    val s = GuideSessionManager.session.value
                    if ((isWhatsAppGoal(s.goalIntent) || s.goalIntent == "call_contact") && s.candidateCountShown >= 2) {
                        GuideSessionManager.clearSuppressed()
                    } else {
                        GuideSessionManager.suppressIndex(lastTargetIndex)
                    }
                    scheduleEvaluation(delayMs = 50L)
                }
            },
            onReplayVoice = {
                if (GeneralHelperSession.state.value.isActive && ghLastCueText.isNotBlank()) {
                    Log.d("BetaModeGeneral", "stage=overlay status=REPLAY_TAP screen=$ghLastWindowClass")
                    audio.speakTextOnly(ghLastCueText)
                } else {
                    speakCurrentStep(force = true)
                }
            },
            onCloseGuide = {
                if (GeneralHelperSession.state.value.isActive) {
                    Log.d("BetaModeGeneral", "stage=overlay status=USER_CLOSE screen=$ghLastWindowClass")
                }
                lastSpokenSignature = ""
                lastTargetRect = null
                voiceRecordingUiSeen = false
                ghEvalJob?.cancel()
                ghLastCueText = ""
                ghLastSpokenSig = ""
                ghRetriedEmpty = false
                ghLastWindowClass = ""
                GeneralHelperSession.stop()
                overlay.resetDragPosition()
                GuideSessionManager.stopSession()
                overlay.hideAll()
                audio.stopPlayback()
            },
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString().orEmpty()

        // 1. Live Scam / Screen-Share Red-Flag Guard runs even outside active guide sessions
        if (prefs.scamShieldEnabled || isPreviewScamActive) {
            if (pkg == "com.betamode.app") {
                val cls = event.className?.toString().orEmpty()
                val isBetaModeActivity = cls.startsWith("com.betamode.app.")
                if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    isBetaModeActivity && !isPreviewScamActive
                ) {
                    clearScamShieldState(resetSnooze = true)
                }
                return
            }

            if (isPreviewScamActive) {
                if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    !isTransientSystemUi(pkg)
                ) {
                    val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
                    if (rootPkg.isNotBlank() && rootPkg != "com.betamode.app") {
                        clearScamShieldState(resetSnooze = true)
                    } else {
                        return
                    }
                } else {
                    return
                }
            }

            val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
            val flaggedPkg = when {
                RemoteAccessGuard.identifyApp(pkg) != null -> pkg
                RemoteAccessGuard.identifyApp(rootPkg) != null -> rootPkg
                else -> null
            }

            if (flaggedPkg != null) {
                if (snoozedScamPackage != flaggedPkg) {
                    val appLabel = RemoteAccessGuard.identifyApp(flaggedPkg) ?: "Screen Share"
                    if (GuideSessionManager.session.value.isActive) {
                        GuideSessionManager.stopSession()
                    }
                    showRedFlagShield(appLabel = appLabel, flaggedPkg = flaggedPkg, isPreview = false)
                }
                return
            } else if (activeScamPackage != null || snoozedScamPackage != null) {
                if (isTransientSystemUi(pkg)) {
                    return
                }
                if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    (rootPkg.isBlank() || (rootPkg != activeScamPackage && rootPkg != snoozedScamPackage))
                ) {
                    clearScamShieldState(resetSnooze = true)
                } else {
                    return
                }
            }
        } else if (activeScamPackage != null) {
            clearScamShieldState(resetSnooze = true)
        }

        if (pkg == "com.betamode.app" || isTransientSystemUi(pkg)) return

        if (SensitivePackageGuard.isBlockedPackage(pkg)) {
            if (GeneralHelperSession.state.value.isActive) {
                ghEvalJob?.cancel()
                val blockedRes = GeneralHelperSafetyLayer.buildSafePayload(pkg, emptyList(), "")
                GeneralHelperAuditStore.recordPreparedPayload(pkg, blockedRes, wasSentToCloud = false)
                GeneralHelperSession.stop(GeneralHelperStopReason.BLOCKED_SCREEN)
            }
            clearScamShieldState(resetSnooze = true)
            lastSpokenSignature = ""
            overlay.hideAll()
            return
        }

        val session = GuideSessionManager.session.value
        if (!session.isActive) {
            if (prefs.generalHelperBetaEnabled && GeneralHelperSession.state.value.isActive) {
                handleGeneralHelperEvent(event, pkg)
                return
            }
            lastSpokenSignature = ""
            voiceRecordingUiSeen = false
            overlay.hideGuideOverlay()
            return
        }
        if (overlay.isStopCardShowing()) {
            overlay.hideStopCard()
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED && session.goalIntent == "whatsapp_voice_msg") {
            val srcDesc = event.source?.contentDescription?.toString().orEmpty().lowercase()
            val srcId = event.source?.viewIdResourceName.orEmpty().lowercase()
            val srcRect = Rect()
            val hasSrcRect = event.source?.let { s -> s.getBoundsInScreen(srcRect); true } ?: false
            val inBottomRightMicSlot = hasSrcRect &&
                srcRect.left >= (resources.displayMetrics.widthPixels * 0.65).toInt() &&
                srcRect.top > 1000
            val isPlaybackBubble = srcId.contains("control_btn") || srcDesc.contains("play voice")
            if (!isPlaybackBubble && (
                    srcId.contains("voice_note") ||
                        srcId.contains("ptt") ||
                        srcDesc == "voice message" ||
                        srcDesc.contains("voice note") ||
                        inBottomRightMicSlot
                    )
            ) {
                GuideSessionManager.markVoiceRecordingActive()
            }
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            lastSpokenSignature = ""
            if (session.suppressedIndices.isNotEmpty()) {
                GuideSessionManager.clearSuppressed()
            }
            val clickedText = event.text.joinToString(" ")
            val desc = event.contentDescription?.toString().orEmpty()
            val srcDesc = event.source?.contentDescription?.toString().orEmpty()
            val srcId = event.source?.viewIdResourceName.orEmpty().lowercase()
            val combined = "$clickedText $desc $srcDesc".lowercase()
            val srcRect = Rect()
            val hasSrcRect = event.source?.let { s -> s.getBoundsInScreen(srcRect); true } ?: false
            val tappedLastTarget = hasSrcRect && lastTargetRect?.let { Rect.intersects(it, srcRect) } == true

            if (session.goalIntent == "send_photo" && (combined.contains("send") || srcId.contains("send"))) {
                GuideSessionManager.markAwaitingSendFinish()
            } else if (session.goalIntent == "whatsapp_message" && !srcId.contains("meta_ai") &&
                (session.shownMessageSendStep && tappedLastTarget ||
                    ((srcId.endsWith("/send") || srcId.contains("send_btn") || desc.equals("Send", ignoreCase = true) || srcDesc.equals("Send", ignoreCase = true)) && session.shownMessageSendStep))
            ) {
                GuideSessionManager.markAwaitingMessageFinish()
            } else if (session.goalIntent == "whatsapp_voice_msg") {
                val isTrashOrCancel = srcId.contains("trash") || srcId.contains("cancel") || srcId.contains("discard") ||
                    srcId.contains("delete") || combined.contains("delete") || combined.contains("discard") || combined.trim() == "cancel"
                if (isTrashOrCancel) {
                    voiceRecordingUiSeen = false
                    GuideSessionManager.markVoiceDraftCancelled()
                } else if (!srcId.contains("meta_ai") && !srcId.contains("action_button") && (
                        (session.shownVoiceSendStep && tappedLastTarget) ||
                            ((srcId.contains("send") || combined.contains("send voice") || desc.equals("Send", ignoreCase = true)) &&
                                (session.voiceRecordingActive || session.shownVoiceSendStep))
                        )
                ) {
                    GuideSessionManager.markAwaitingVoiceFinish()
                }
            } else if (isCallGoal(session.goalIntent) && (
                    combined.contains("video call") ||
                        combined.contains("voice call") ||
                        combined.contains("audio call") ||
                        combined.trim() == "call" ||
                        combined.contains("sim 1") ||
                        combined.contains("sim 2") ||
                        srcId.contains("call") ||
                        srcId.endsWith("button1")
                    )
            ) {
                GuideSessionManager.markAwaitingCallStart()
            } else if (session.goalIntent == "save_contact" && (combined.contains("save") || srcId.contains("menu_done"))) {
                GuideSessionManager.markAwaitingSaveFinish()
            } else if (session.goalIntent == "send_photo" && (
                    srcId.contains("input_attach") ||
                        srcId.contains("pickfiletype_gallery") ||
                        srcId.contains("pick_gallery") ||
                        desc.equals("attach", ignoreCase = true) ||
                        srcDesc.equals("attach", ignoreCase = true) ||
                        desc.equals("gallery", ignoreCase = true) ||
                        clickedText.equals("gallery", ignoreCase = true)
                    )
            ) {
                GuideSessionManager.resetGalleryState()
            }
        }

        if (session.goalIntent == "send_photo") {
            val inPickerPkg = pkg.contains("providers.media") || pkg.contains("gallery3d") || pkg.contains("apps.photos")
            val isClickingItem = event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
            if (isClickingItem && inPickerPkg) {
                val desc = event.contentDescription?.toString().orEmpty().lowercase()
                val txt = event.text.joinToString(" ").lowercase()
                if (!txt.contains("photos") && !txt.contains("albums") && !desc.contains("navigate")) {
                    GuideSessionManager.markPhotoPicked()
                }
            } else if (isClickingItem && pkg.startsWith("com.whatsapp")) {
                val desc = event.contentDescription?.toString().orEmpty().lowercase()
                val srcId = event.source?.viewIdResourceName.orEmpty().lowercase()
                if (srcId.contains("media_item_view") ||
                    desc.startsWith("photo,") ||
                    desc.startsWith("photo taken")
                ) {
                    GuideSessionManager.markPhotoPicked()
                }
            }
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (pkg != lastAppPackage) {
                lastSpokenSignature = ""
                GuideSessionManager.clearSuppressed()
            }
        }

        lastAppPackage = pkg
        val debounceMs = when {
            event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED -> 160L
            event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> 420L
            else -> 220L
        }
        scheduleEvaluation(delayMs = debounceMs)
    }

    private fun scheduleEvaluation(delayMs: Long) {
        evalJob?.cancel()
        evalJob = scope.launch {
            delay(delayMs)
            evaluateCurrentScreen()
        }
    }

    private suspend fun evaluateCurrentScreen() {
        val session = GuideSessionManager.session.value
        if (!session.isActive) {
            overlay.hideGuideOverlay()
            return
        }

        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg == "com.betamode.app" || SensitivePackageGuard.isBlockedPackage(pkg)) {
            overlay.hideGuideOverlay()
            return
        }

        val rawNodes = extractVisibleNodes(root)

        // Capture actual typed contact name on Contacts Edit screen so Completion screen never shows misheard ASR text
        if (session.goalIntent == "save_contact" && pkg.contains("contacts")) {
            val typedName = rawNodes.firstOrNull { n ->
                n.isEditable && !n.isShowingHintText && n.text.isNotBlank() &&
                    ("${n.hintText} ${n.contentDescription} ${n.resourceId}".lowercase().contains("name") ||
                        n.index == rawNodes.firstOrNull { it.isEditable }?.index)
            }?.text
            if (!typedName.isNullOrBlank()) {
                GuideSessionManager.updateTypedContactName(typedName)
            }
        }

        if (pkg.startsWith("com.whatsapp") && session.goalIntent == "send_photo") {
            val hasCaptionNow = rawNodes.any {
                val h = "${it.text} ${it.hintText} ${it.contentDescription} ${it.resourceId}".lowercase()
                h.contains("caption") || h.contains("media_preview") || h.contains("crop") || h.contains("doodle")
            }
            val stillInGallery = rawNodes.any {
                it.resourceId.contains("media_item_view", true) ||
                    it.resourceId.contains("gallery_spinner", true) ||
                    it.resourceId.contains("gallery_picker", true) ||
                    it.resourceId.contains("media_picker", true)
            }
            val hasSendMediaBtn = rawNodes.any {
                val d = it.contentDescription.lowercase()
                it.resourceId.contains("send_media", true) ||
                    (d.startsWith("send ") && !d.contains("voice") && !d.contains("message"))
            }
            val backInChat = rawNodes.any {
                it.contentDescription.equals("Attach", ignoreCase = true) ||
                    it.resourceId.contains("input_attach", ignoreCase = true)
            }
            if ((session.awaitingSendFinish || session.shownSendStep) &&
                !hasCaptionNow && !stillInGallery && !hasSendMediaBtn && backInChat
            ) {
                completeAndReturnHome()
                return
            }
            if (!session.awaitingSendFinish && !session.shownSendStep &&
                session.photoWasPicked && !hasCaptionNow && !stillInGallery && !hasSendMediaBtn && backInChat
            ) {
                GuideSessionManager.resetGalleryState()
            }
        }
        if (pkg.startsWith("com.whatsapp") && session.goalIntent == "whatsapp_message") {
            val entry = OfflineFallbackEngine.findWhatsAppChatComposer(rawNodes)
            val hasText = OfflineFallbackEngine.isComposerHasText(entry)
            if (session.awaitingMessageFinish && entry != null && !hasText) {
                completeAndReturnHome()
                return
            }
            if (!session.awaitingMessageFinish && session.shownMessageSendStep && entry != null && !hasText) {
                // Elder cleared typed message instead of sending -> prompt typing again
                GuideSessionManager.resetMessageSendState()
            }
        }
        if (pkg.startsWith("com.whatsapp") && session.goalIntent == "whatsapp_voice_msg") {
            val screenW = resources.displayMetrics.widthPixels
            val recordingNow = OfflineFallbackEngine.isWhatsAppVoiceRecordingActive(rawNodes)
            val idleMicVisible = rawNodes.any { n ->
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val leftX = n.bounds.getOrNull(0) ?: 0
                (n.isClickable || n.isLongClickable) && leftX >= (screenW * 0.65).toInt() &&
                    !desc.contains("play") && !rid.contains("control_btn") &&
                    (rid.contains("voice_note_btn") || rid.contains("ptt_btn") || desc == "voice message")
            } || OfflineFallbackEngine.computeWhatsAppMicFallbackRect(rawNodes, screenW) != null
            if (recordingNow) {
                voiceRecordingUiSeen = true
                GuideSessionManager.markVoiceRecordingActive()
            } else if ((session.awaitingVoiceFinish || (voiceRecordingUiSeen && !session.voiceDraftCancelled)) && idleMicVisible) {
                completeAndReturnHome()
                return
            }
        }
        if (session.awaitingSaveFinish && pkg.contains("contacts")) {
            val stillEditing = rawNodes.any { it.isEditable }
            if (!stillEditing) {
                completeAndReturnHome()
                return
            }
        }

        if (!GuideSessionManager.isAllowedGuidePackage(pkg)) {
            showWrongScreenRecovery(pkg)
            return
        }

        if ((session.goalIntent == "whatsapp_video_call" || session.goalIntent == "whatsapp_voice_call") &&
            pkg.startsWith("com.whatsapp") && OfflineFallbackEngine.isWhatsAppInCallScreen(rawNodes)
        ) {
            finishCallGuideQuietly(isContactsCall = false)
            return
        }
        if (session.goalIntent == "call_contact" && OfflineFallbackEngine.isPhoneInCallScreen(pkg, rawNodes)) {
            finishCallGuideQuietly(isContactsCall = true)
            return
        }

        val currentSession = GuideSessionManager.session.value
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        // Separate Task 1 workflow: YouTube bhajan (100% local rules, zero AI, does not touch 7 core workflows)
        if (currentSession.goalIntent == YouTubeBhajanGuide.GOAL_INTENT) {
            val ytDecision = YouTubeBhajanGuide.decide(
                nodes = rawNodes.filter { it.index !in currentSession.suppressedIndices },
                screenWidth = screenW,
                screenHeight = screenH,
            )
            Log.d("BetaModeA11y", "DECISION source=youtube_local: $ytDecision (nodes=${rawNodes.size})")
            when {
                ytDecision.action == "wait_transition" -> {
                    scheduleEvaluation(delayMs = 220L)
                }
                ytDecision.done || ytDecision.action == "done" -> {
                    finishYouTubeGuideQuietly()
                }
                ytDecision.action == "youtube_offline" || ytDecision.action == "ask_user_choose" -> {
                    val (primary, secondary) = resolveCuePair(ytDecision.instruction_key, null, currentSession.goalIntent)
                    lastTargetIndex = -1
                    lastTargetRect = null
                    lastClipType = VoiceClipType.TAP_HERE
                    lastUseRecordedTapClip = false
                    lastCueText = primary
                    overlay.showSpotlight(
                        targetRect = null,
                        primaryText = primary,
                        secondaryText = secondary,
                        showAlternativeButton = false,
                        forceTopBanner = true,
                    )
                    speakIfChanged("$pkg|${ytDecision.action}|${ytDecision.instruction_key}")
                }
                else -> {
                    val ytTarget = rawNodes.firstOrNull { it.index == ytDecision.target_index }
                    if (ytTarget == null) {
                        val (primary, secondary) = resolveCuePair("youtube_choose_video", null, currentSession.goalIntent)
                        lastTargetIndex = -1
                        lastTargetRect = null
                        lastCueText = primary
                        overlay.showSpotlight(null, primary, secondary, showAlternativeButton = false, forceTopBanner = true)
                        speakIfChanged("$pkg|ask_user_choose|youtube_choose_video")
                    } else {
                        val ytRect = ytTarget.toRect()
                        lastTargetIndex = ytTarget.index
                        lastTargetRect = ytRect
                        val (primary, secondary) = resolveCuePair(ytDecision.instruction_key, null, currentSession.goalIntent)
                        lastClipType = VoiceClipType.TAP_HERE
                        lastUseRecordedTapClip = false
                        lastCueText = primary
                        overlay.showSpotlight(
                            targetRect = ytRect,
                            primaryText = primary,
                            secondaryText = secondary,
                            showAlternativeButton = ytDecision.instruction_key == "youtube_pick_video",
                            forceTopBanner = true,
                        )
                        speakIfChanged("$pkg|${ytDecision.instruction_key}|${ytRect.left / 25}|${ytRect.top / 25}")
                    }
                }
            }
            return
        }

        val stepHint = when {
            currentSession.photoWasPicked -> "photo_picked"
            currentSession.voiceRecordingActive -> "voice_recording"
            currentSession.voiceDraftCancelled -> "voice_cancelled"
            else -> "active"
        }

        val (payload, audit) = StrictAllowlistRedactor.scrub(
            goalIntent = currentSession.goalIntent,
            localTarget = currentSession.localTargetName,
            appPackage = pkg,
            stepHint = stepHint,
            rawNodes = rawNodes,
        )
        PrivacyAuditStore.recordLiveAudit(audit)

        // Log structural node snapshot (no raw message text) + decision to Logcat for tuning
        Log.d(
            "BetaModeA11y",
            "pkg=$pkg goal=${currentSession.goalIntent} photoPicked=${currentSession.photoWasPicked} voiceRec=${currentSession.voiceRecordingActive} voiceUiSeen=$voiceRecordingUiSeen nodes=${rawNodes.size}",
        )
        rawNodes.filter {
            it.isClickable || it.isLongClickable || it.isEditable ||
                it.text.equals("Phone", true) || (it.bounds.getOrNull(1) ?: 0) >= 2000
        }.take(65).forEach { n ->
            Log.d(
                "BetaModeA11y",
                "  [${n.index}] click=${n.isClickable} longClick=${n.isLongClickable} edit=${n.isEditable} hintShow=${n.isShowingHintText} id=${n.resourceId.substringAfterLast('/')} hint='${n.hintText}' desc='${n.contentDescription.take(20)}' txtLen=${n.text.length} bounds=${n.bounds}",
            )
        }

        var activeSuppressed = currentSession.suppressedIndices
        var localRule = OfflineFallbackEngine.decide(
            goalIntent = currentSession.goalIntent,
            appPackage = pkg,
            rawNodes = rawNodes,
            localTargetName = currentSession.localTargetName,
            suppressedIndices = activeSuppressed,
            photoWasPicked = currentSession.photoWasPicked,
            voiceRecordingActive = currentSession.voiceRecordingActive,
            voiceDraftCancelled = currentSession.voiceDraftCancelled,
            screenWidth = screenW,
        )

        // Wrap candidate cycling cleanly back to Search bar if all candidates on screen were suppressed
        if (activeSuppressed.isNotEmpty() && localRule.action in setOf("wrong_screen", "scroll_up")) {
            GuideSessionManager.clearSuppressed()
            activeSuppressed = emptySet()
            localRule = OfflineFallbackEngine.decide(
                goalIntent = currentSession.goalIntent,
                appPackage = pkg,
                rawNodes = rawNodes,
                localTargetName = currentSession.localTargetName,
                suppressedIndices = emptySet(),
                photoWasPicked = currentSession.photoWasPicked,
                voiceRecordingActive = currentSession.voiceRecordingActive,
                voiceDraftCancelled = currentSession.voiceDraftCancelled,
                screenWidth = screenW,
            )
        }

        // Skip transient animation/loading frames or already-completed in-call screens
        if (localRule.action == "wait_transition") {
            scheduleEvaluation(delayMs = 220L)
            return
        }
        val decision = localRule
        Log.d("BetaModeA11y", "DECISION source=offline_local: $decision")

        if (decision.done || decision.action == "done") {
            if (isCallGoal(currentSession.goalIntent)) {
                finishCallGuideQuietly(isContactsCall = currentSession.goalIntent == "call_contact")
            } else {
                completeAndReturnHome()
            }
            return
        }

        if (decision.action == "wrong_screen") {
            showWrongScreenRecovery(pkg)
            return
        }

        val hasEditableOnScreen = rawNodes.any { it.isEditable }

        if (decision.action == "scroll_up") {
            val (primary, secondary) = resolveCuePair(decision.instruction_key, currentSession.localTargetName, currentSession.goalIntent)
            lastTargetIndex = -1
            lastTargetRect = null
            lastClipType = VoiceClipType.TAP_HERE
            lastUseRecordedTapClip = false
            lastCueText = primary
            overlay.showSpotlight(
                targetRect = null,
                primaryText = primary,
                secondaryText = secondary,
                showAlternativeButton = false,
                forceTopBanner = true,
                isScrollCue = true,
            )
            speakIfChanged("$pkg|scroll_up|${decision.instruction_key}")
            return
        }

        val rect = if (decision.target_index == -2) {
            OfflineFallbackEngine.computeWhatsAppMicFallbackRect(rawNodes, screenW)
                ?.let { Rect(it[0], it[1], it[2], it[3]) }
        } else {
            rawNodes.firstOrNull { it.index == decision.target_index }?.toRect()
        }
        if (rect == null) {
            showWrongScreenRecovery(pkg)
            return
        }

        when (decision.instruction_key) {
            "send_photo" -> GuideSessionManager.markSendStepShown()
            "send_message" -> GuideSessionManager.markMessageSendStepShown()
            "send_voice_msg" -> GuideSessionManager.markVoiceSendStepShown()
        }

        lastTargetIndex = if (decision.target_index >= 0) decision.target_index else -1
        lastTargetRect = rect
        val (primary, secondary) = resolveCuePair(decision.instruction_key, currentSession.localTargetName, currentSession.goalIntent)
        lastClipType = VoiceClipType.TAP_HERE
        lastUseRecordedTapClip = (decision.instruction_key == "tap_here")
        lastCueText = primary

        overlay.showSpotlight(
            targetRect = rect,
            primaryText = primary,
            secondaryText = secondary,
            showAlternativeButton = decision.instruction_key in setOf(
                "tap_search", "pick_contact_or_search", "pick_contact_call", "tap_name", "tap_here",
            ),
            forceTopBanner = hasEditableOnScreen || decision.action == "type_hint",
        )

        val stepSig = "$pkg|${decision.instruction_key}|${rect.left / 25}|${rect.top / 25}"
        speakIfChanged(stepSig)
    }

    private fun speakIfChanged(signature: String) {
        if (signature == lastSpokenSignature) return
        lastSpokenSignature = signature
        speakCurrentStep(force = false)
    }

    private fun speakCurrentStep(force: Boolean) {
        if (lastClipType == VoiceClipType.WRONG_TAP) {
            audio.playClipOrSpeak(VoiceClipType.WRONG_TAP, lastCueText)
        } else if (lastUseRecordedTapClip && !force) {
            // Use family recorded "Yahan dabaiye" only for generic tap cues, TTS for specific instructions
            audio.playClipOrSpeak(VoiceClipType.TAP_HERE, lastCueText)
        } else {
            audio.speakTextOnly(lastCueText)
        }
    }

    private fun showWrongScreenRecovery(pkg: String) {
        lastTargetIndex = -1
        lastTargetRect = null
        lastClipType = VoiceClipType.WRONG_TAP
        lastUseRecordedTapClip = false
        val res = localizedResources()
        lastCueText = res.getString(R.string.wrong_title)
        overlay.showSpotlight(
            targetRect = null,
            primaryText = lastCueText,
            secondaryText = res.getString(R.string.wrong_reassure),
            showAlternativeButton = false,
            forceTopBanner = true,
            isWrongTap = true,
        )
        speakIfChanged("$pkg|wrong_screen")
    }

    private fun finishYouTubeGuideQuietly() {
        lastSpokenSignature = ""
        lastTargetRect = null
        overlay.resetDragPosition()
        overlay.hideGuideOverlay()
        audio.stopPlayback()
        GuideSessionManager.stopSession()
        Toast.makeText(this, localizedResources().getString(R.string.youtube_started_toast), Toast.LENGTH_LONG).show()
    }

    private fun finishCallGuideQuietly(isContactsCall: Boolean = false) {
        lastSpokenSignature = ""
        lastTargetRect = null
        voiceRecordingUiSeen = false
        overlay.resetDragPosition()
        overlay.hideGuideOverlay()
        audio.stopPlayback()
        GuideSessionManager.stopSession()
        val msg = localizedResources().getString(
            if (isContactsCall) R.string.phone_call_started_toast else R.string.call_started_toast,
        )
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun isWhatsAppGoal(goalIntent: String): Boolean =
        goalIntent == "send_photo" ||
            goalIntent == "whatsapp_message" ||
            goalIntent == "whatsapp_voice_msg" ||
            goalIntent == "whatsapp_video_call" ||
            goalIntent == "whatsapp_voice_call"

    private fun isCallGoal(goalIntent: String): Boolean =
        goalIntent == "whatsapp_video_call" || goalIntent == "whatsapp_voice_call" || goalIntent == "call_contact"

    private fun completeAndReturnHome() {
        lastSpokenSignature = ""
        lastTargetRect = null
        voiceRecordingUiSeen = false
        overlay.resetDragPosition()
        overlay.hideAll()
        GuideSessionManager.markCompleted()
        val doneText = localizedResources().getString(R.string.voice_clip_done)
        audio.playClipOrSpeak(VoiceClipType.DONE, doneText)

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun localizedResources(): Resources {
        val config = Configuration(resources.configuration).apply {
            setLocale(Locale.forLanguageTag(prefs.languageTag))
        }
        return createConfigurationContext(config).resources
    }

    private fun resolveCuePair(key: String, targetName: String?, goalIntent: String): Pair<String, String> {
        val res = localizedResources()
        val isHindi = prefs.languageTag == "hi"
        val safeName = targetName?.takeIf { it.isNotBlank() } ?: res.getString(R.string.guide_default_person)
        val (primary, roman) = when (key) {
            "pick_contact_or_search" -> when {
                isCallGoal(goalIntent) -> res.getString(R.string.guide_pick_contact_call) to
                    res.getString(R.string.guide_pick_contact_call_roman)
                goalIntent == "whatsapp_message" -> res.getString(R.string.guide_pick_contact_msg) to
                    res.getString(R.string.guide_pick_contact_msg_roman)
                goalIntent == "whatsapp_voice_msg" -> res.getString(R.string.guide_pick_contact_voice) to
                    res.getString(R.string.guide_pick_contact_voice_roman)
                else -> res.getString(R.string.guide_pick_contact_or_search) to
                    res.getString(R.string.guide_pick_contact_or_search_roman)
            }
            "pick_contact_call" -> res.getString(R.string.guide_pick_contact_call) to
                res.getString(R.string.guide_pick_contact_call_roman)
            "tap_search" -> res.getString(R.string.guide_tap_search) to
                res.getString(R.string.guide_tap_search_roman)
            "type_search" -> res.getString(R.string.guide_type_search) to
                res.getString(R.string.guide_type_search_roman)
            "tap_name" -> res.getString(R.string.guide_tap_name, safeName) to
                res.getString(R.string.guide_tap_name_roman, safeName)
            "tap_attach" -> res.getString(R.string.guide_tap_attach) to
                res.getString(R.string.guide_tap_attach_roman)
            "pick_gallery" -> res.getString(R.string.guide_pick_gallery) to
                res.getString(R.string.guide_pick_gallery_roman)
            "pick_photo" -> res.getString(R.string.guide_pick_photo) to
                res.getString(R.string.guide_pick_photo_roman)
            "confirm_photo" -> res.getString(R.string.guide_confirm_photo) to
                res.getString(R.string.guide_confirm_photo_roman)
            "send_photo" -> res.getString(R.string.guide_send_photo) to
                res.getString(R.string.guide_send_photo_roman)
            "type_message" -> res.getString(R.string.guide_type_message) to
                res.getString(R.string.guide_type_message_roman)
            "send_message" -> res.getString(R.string.guide_send_message) to
                res.getString(R.string.guide_send_message_roman)
            "message_unavailable_back" -> res.getString(R.string.guide_message_unavailable_back) to
                res.getString(R.string.guide_message_unavailable_back_roman)
            "record_voice_msg" -> res.getString(R.string.guide_record_voice_msg) to
                res.getString(R.string.guide_record_voice_msg_roman)
            "record_voice_again" -> res.getString(R.string.guide_record_voice_again) to
                res.getString(R.string.guide_record_voice_again_roman)
            "send_voice_msg" -> res.getString(R.string.guide_send_voice_msg) to
                res.getString(R.string.guide_send_voice_msg_roman)
            "stop_voice_record" -> res.getString(R.string.guide_stop_voice_record) to
                res.getString(R.string.guide_stop_voice_record_roman)
            "clear_text_for_voice" -> res.getString(R.string.guide_clear_text_for_voice) to
                res.getString(R.string.guide_clear_text_for_voice_roman)
            "voice_unavailable_back" -> res.getString(R.string.guide_voice_unavailable_back) to
                res.getString(R.string.guide_voice_unavailable_back_roman)
            "tap_video_call" -> res.getString(R.string.guide_tap_video_call) to
                res.getString(R.string.guide_tap_video_call_roman)
            "tap_voice_call" -> res.getString(R.string.guide_tap_voice_call) to
                res.getString(R.string.guide_tap_voice_call_roman)
            "tap_phone_call" -> res.getString(R.string.guide_tap_phone_call) to
                res.getString(R.string.guide_tap_phone_call_roman)
            "select_sim" -> res.getString(R.string.guide_select_sim) to
                res.getString(R.string.guide_select_sim_roman)
            "tap_contacts_tab" -> res.getString(R.string.guide_tap_contacts_tab) to
                res.getString(R.string.guide_tap_contacts_tab_roman)
            "contact_no_number_back" -> res.getString(R.string.guide_contact_no_number_back) to
                res.getString(R.string.guide_contact_no_number_back_roman)
            "no_contact_found" -> res.getString(R.string.guide_no_contact_found) to
                res.getString(R.string.guide_no_contact_found_roman)
            "confirm_call" -> res.getString(R.string.guide_confirm_call) to
                res.getString(R.string.guide_confirm_call_roman)
            "allow_permission" -> res.getString(R.string.guide_allow_permission) to
                res.getString(R.string.guide_allow_permission_roman)
            "call_unavailable_back" -> res.getString(R.string.guide_call_unavailable_back) to
                res.getString(R.string.guide_call_unavailable_back_roman)
            "tap_chats_tab" -> res.getString(R.string.guide_tap_chats_tab) to
                res.getString(R.string.guide_tap_chats_tab_roman)
            "tap_back" -> res.getString(R.string.guide_tap_back) to
                res.getString(R.string.guide_tap_back_roman)
            "open_contacts" -> res.getString(R.string.guide_open_contacts) to
                res.getString(R.string.guide_open_contacts_roman)
            "add_contact" -> res.getString(R.string.guide_add_contact) to
                res.getString(R.string.guide_add_contact_roman)
            "type_name" -> res.getString(R.string.guide_type_name) to
                res.getString(R.string.guide_type_name_roman)
            "type_number" -> res.getString(R.string.guide_type_number) to
                res.getString(R.string.guide_type_number_roman)
            "save_contact" -> res.getString(R.string.guide_save) to
                res.getString(R.string.guide_save_roman)
            "scroll_up" -> res.getString(R.string.guide_scroll_up) to
                res.getString(R.string.guide_scroll_up_roman)
            "youtube_pick_video" -> res.getString(R.string.youtube_pick_video) to
                res.getString(R.string.youtube_pick_video_roman)
            "youtube_skip_ad" -> res.getString(R.string.youtube_skip_ad) to
                res.getString(R.string.youtube_skip_ad_roman)
            "youtube_choose_video" -> res.getString(R.string.youtube_choose_video) to
                res.getString(R.string.youtube_choose_video_roman)
            "youtube_offline_msg" -> res.getString(R.string.youtube_offline_msg) to
                res.getString(R.string.youtube_offline_msg_roman)
            else -> res.getString(R.string.guide_tap_here) to
                res.getString(R.string.guide_tap_here_roman)
        }
        return if (!isHindi) {
            primary to ""
        } else if (prefs.romanFirst && roman.isNotBlank()) {
            roman to primary
        } else {
            primary to roman
        }
    }

    private fun extractVisibleNodes(root: AccessibilityNodeInfo): List<RawUiNode> {
        val results = mutableListOf<RawUiNode>()
        val displayMetrics = resources.displayMetrics
        val screenW = displayMetrics.widthPixels
        val screenH = displayMetrics.heightPixels

        fun collectChildLabel(container: AccessibilityNodeInfo): String {
            val parts = mutableListOf<String>()
            fun walk(n: AccessibilityNodeInfo?, depth: Int) {
                if (n == null || depth > 4 || parts.size >= 2) return
                val t = n.text?.toString()?.trim().orEmpty()
                val d = n.contentDescription?.toString()?.trim().orEmpty()
                val pick = when {
                    t.isNotBlank() && t.length <= 36 -> t
                    d.isNotBlank() && d.length <= 36 -> d
                    else -> ""
                }
                if (pick.isNotBlank() && pick !in parts) {
                    parts.add(pick)
                }
                for (i in 0 until n.childCount) {
                    if (parts.size >= 2) break
                    walk(n.getChild(i), depth + 1)
                }
            }
            walk(container, 0)
            return parts.joinToString(" · ").take(48)
        }

        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || !node.isVisibleToUser) return
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val onScreen = rect.width() > 4 && rect.height() > 4 &&
                rect.right > 0 && rect.bottom > 0 && rect.left < screenW && rect.top < screenH

            if (onScreen) {
                val rawText = node.text?.toString().orEmpty()
                val rawDesc = node.contentDescription?.toString().orEmpty()
                val childLabel = if ((node.isClickable || node.isCheckable) && !node.isEditable &&
                    rawText.isBlank() && rawDesc.isBlank()
                ) {
                    collectChildLabel(node)
                } else {
                    ""
                }
                results.add(
                    RawUiNode(
                        index = results.size,
                        className = node.className?.toString().orEmpty(),
                        resourceId = node.viewIdResourceName.orEmpty(),
                        text = rawText,
                        contentDescription = rawDesc,
                        hintText = node.hintText?.toString().orEmpty(),
                        isShowingHintText = node.isShowingHintText,
                        isFocused = node.isFocused,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isScrollable = node.isScrollable,
                        isPassword = node.isPassword,
                        bounds = listOf(rect.left, rect.top, rect.right, rect.bottom),
                        isCheckable = node.isCheckable,
                        isChecked = node.isChecked,
                        descendantLabel = childLabel,
                        isLongClickable = node.isLongClickable,
                    )
                )
            }
            for (i in 0 until node.childCount) {
                if (results.size >= 180) break
                traverse(node.getChild(i))
            }
        }

        traverse(root)
        return results
    }

    private fun isTransientSystemUi(pkg: String): Boolean {
        val p = pkg.lowercase()
        return p.isBlank() ||
            p == "com.android.systemui" ||
            p == "com.samsung.android.honeyboard" ||
            p.contains("inputmethod") ||
            p.contains("gboard")
    }

    private fun clearScamShieldState(resetSnooze: Boolean) {
        activeScamPackage = null
        isPreviewScamActive = false
        lastScamSpokenSignature = ""
        if (resetSnooze) snoozedScamPackage = null
        if (::overlay.isInitialized && overlay.isScamShieldShowing()) {
            overlay.hideScamShield()
        }
    }

    private fun showRedFlagShield(appLabel: String, flaggedPkg: String, isPreview: Boolean) {
        if (!::overlay.isInitialized) return
        if (activeScamPackage == flaggedPkg && overlay.isScamShieldShowing()) return

        val firstEntryForPkg = activeScamPackage != flaggedPkg
        activeScamPackage = flaggedPkg
        isPreviewScamActive = isPreview
        if (!isPreview && firstEntryForPkg) {
            prefs.recordScamAlert(appLabel)
        }
        Log.w("BetaModeA11y", "SCAM SHIELD TRIGGERED: pkg=$flaggedPkg app=$appLabel preview=$isPreview")

        val res = localizedResources()
        val useRoman = prefs.romanFirst && prefs.languageTag == "hi"
        val badgeText = res.getString(R.string.scam_shield_badge, appLabel)
        val titleHi = res.getString(R.string.scam_shield_title)
        val titleRoman = res.getString(R.string.scam_shield_title_roman)
        val titleText = if (useRoman && titleRoman.isNotBlank()) titleRoman else titleHi

        val bodyHi = res.getString(R.string.scam_shield_body, appLabel)
        val bodyRoman = res.getString(R.string.scam_shield_body_roman, appLabel)
        val bodyText = if (useRoman && bodyRoman.isNotBlank()) bodyRoman else bodyHi

        val exitHi = res.getString(R.string.scam_shield_exit)
        val exitRoman = res.getString(R.string.scam_shield_exit_roman)
        val exitText = if (useRoman && exitRoman.isNotBlank()) exitRoman else exitHi

        val allowHi = res.getString(R.string.scam_shield_allow)
        val allowRoman = res.getString(R.string.scam_shield_allow_roman)
        val allowText = if (useRoman && allowRoman.isNotBlank()) allowRoman else allowHi

        val voiceText = res.getString(R.string.scam_shield_voice)

        overlay.showScamShield(
            badgeText = badgeText,
            titleText = titleText,
            bodyText = bodyText,
            exitBtnText = exitText,
            dismissBtnText = allowText,
            onExitHome = {
                lastScamSpokenSignature = ""
                activeScamPackage = null
                snoozedScamPackage = null
                isPreviewScamActive = false
                audio.stopPlayback()
                overlay.hideScamShield()
                performGlobalAction(GLOBAL_ACTION_HOME)
            },
            onAllowOnce = {
                lastScamSpokenSignature = ""
                if (!isPreview) snoozedScamPackage = flaggedPkg
                activeScamPackage = null
                isPreviewScamActive = false
                audio.stopPlayback()
                overlay.hideScamShield()
            },
        )

        val sig = "$flaggedPkg|$appLabel"
        if (lastScamSpokenSignature != sig) {
            lastScamSpokenSignature = sig
            audio.speakTextOnly(voiceText)
        }
    }

    fun triggerPreviewScamShield() {
        scope.launch {
            activeScamPackage = null
            snoozedScamPackage = null
            showRedFlagShield(
                appLabel = "AnyDesk (Demo)",
                flaggedPkg = "preview.anydesk",
                isPreview = true,
            )
        }
    }

    override fun onInterrupt() {
        lastSpokenSignature = ""
        overlay.hideAll()
    }

    private fun handleGeneralHelperEvent(event: AccessibilityEvent, pkg: String) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val cls = event.className?.toString()?.substringAfterLast('.').orEmpty()
            if (cls.isNotBlank()) ghLastWindowClass = cls
        }
        if (GeneralHelperSafetyLayer.isBlockedPackage(pkg)) {
            Log.d("BetaModeGeneral", "stage=payload status=BLOCKED reason=SENSITIVE_APP screen=$ghLastWindowClass pkg=$pkg")
            ghEvalJob?.cancel()
            val blockedRes = GeneralHelperSafetyLayer.buildSafePayload(pkg, emptyList(), "")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, blockedRes, wasSentToCloud = false)
            GeneralHelperSession.stop(GeneralHelperStopReason.BLOCKED_SCREEN)
            overlay.hideAll()
            audio.speakTextOnly(localizedResources().getString(R.string.general_helper_blocked))
            return
        }
        val delayMs = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> 450L
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> 350L
            else -> return
        }
        ghEvalJob?.cancel()
        ghEvalJob = scope.launch {
            delay(delayMs)
            evaluateGeneralHelper()
        }
    }

    private suspend fun evaluateGeneralHelper() {
        val gh = GeneralHelperSession.state.value
        if (!gh.isActive || !prefs.generalHelperBetaEnabled) return

        val root = rootInActiveWindow ?: run {
            Log.d("BetaModeGeneral", "stage=screen_capture status=NULL_ROOT screen=$ghLastWindowClass")
            return
        }
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg == "com.betamode.app" || isTransientSystemUi(pkg)) {
            Log.d("BetaModeGeneral", "stage=screen_capture status=SKIPPED_PKG screen=$ghLastWindowClass pkg=$pkg")
            return
        }

        val rawNodes = extractVisibleNodes(root)
        if (rawNodes.size <= 2 && !ghRetriedEmpty) {
            Log.d("BetaModeGeneral", "stage=screen_capture status=RETRY_FEW_NODES screen=$ghLastWindowClass pkg=$pkg nodes=${rawNodes.size}")
            ghRetriedEmpty = true
            delay(300L)
            evaluateGeneralHelper()
            return
        }
        ghRetriedEmpty = false
        Log.d("BetaModeGeneral", "stage=screen_capture status=OK screen=$ghLastWindowClass pkg=$pkg nodes=${rawNodes.size}")

        val safeGoal = GeneralHelperSafetyLayer.scrubGoal(gh.scrubbedGoal)
        if (safeGoal == null) {
            Log.d("BetaModeGeneral", "stage=goal_scrub status=REJECTED reason=DEFENSE_IN_DEPTH")
            stopGeneralHelper(R.string.general_helper_not_sure, GeneralHelperStopReason.UNSAFE_GOAL)
            return
        }

        val result = GeneralHelperSafetyLayer.buildSafePayload(pkg, rawNodes, safeGoal)
        if (result.isBlocked) {
            Log.d("BetaModeGeneral", "stage=payload status=BLOCKED reason=${result.blockedReason} screen=$ghLastWindowClass pkg=$pkg")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = false)
            GeneralHelperSession.stop(GeneralHelperStopReason.BLOCKED_SCREEN)
            overlay.hideAll()
            audio.speakTextOnly(localizedResources().getString(R.string.general_helper_blocked))
            return
        }

        val payload = result.payload ?: return
        val labels = payload.controls.map { it.label }.toSet()
        val tabHint = when {
            pkg.contains("clock") && "Add alarm" in labels -> "alarm_tab"
            pkg.contains("clock") && "Lap" in labels && "Start" in labels -> "stopwatch_tab"
            pkg.contains("clock") && "Save" in labels && "Cancel" in labels -> "alarm_edit"
            pkg.contains("clock") && "Start timer" in labels -> "timer_tab"
            pkg.contains("clock") && "Add city" in labels -> "world_clock_tab"
            else -> "default"
        }
        val sig = GeneralHelperSession.screenSignature(payload)
        if (GeneralHelperSession.verifyScreenChangedIfAwaiting(sig) == GeneralHelperStopReason.MAX_MISSES) {
            Log.d("BetaModeGeneral", "stage=payload status=MAX_MISSES screen=$ghLastWindowClass tab=$tabHint pkg=$pkg controls=${payload.controls.size}")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = false)
            stopGeneralHelper(R.string.general_helper_not_sure, GeneralHelperStopReason.MAX_MISSES)
            return
        }

        if (!GeneralHelperSession.isOnline(this)) {
            Log.d("BetaModeGeneral", "stage=payload status=OFFLINE screen=$ghLastWindowClass tab=$tabHint pkg=$pkg controls=${payload.controls.size}")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = false)
            stopGeneralHelper(R.string.general_helper_offline, GeneralHelperStopReason.OFFLINE)
            return
        }

        if (GeneralHelperSession.state.value.stepCount >= GeneralHelperSession.MAX_STEPS) {
            Log.d("BetaModeGeneral", "stage=payload status=MAX_STEPS screen=$ghLastWindowClass tab=$tabHint pkg=$pkg controls=${payload.controls.size}")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = false)
            stopGeneralHelper(R.string.general_helper_stopped_steps, GeneralHelperStopReason.MAX_STEPS)
            return
        }

        if (payload.controls.isEmpty()) {
            Log.d("BetaModeGeneral", "stage=payload status=EMPTY screen=$ghLastWindowClass tab=$tabHint pkg=$pkg controls=0")
            GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = false)
            stopGeneralHelper(R.string.general_helper_not_sure, GeneralHelperStopReason.MODEL_NOT_SURE)
            return
        }

        val hasApiKey = BuildConfig.GROQ_API_KEY.isNotBlank()
        GeneralHelperAuditStore.recordPreparedPayload(pkg, result, wasSentToCloud = hasApiKey)
        Log.d(
            "BetaModeGeneral",
            "stage=payload status=READY screen=$ghLastWindowClass tab=$tabHint pkg=$pkg controls=${payload.controls.size} step=${GeneralHelperSession.state.value.stepCount} hasApiKey=$hasApiKey",
        )

        val choice = generalHelperClient.decideNextStep(payload, result.exactJsonPayload)
        val latest = GeneralHelperSession.state.value
        if (!latest.isActive) return

        val res = localizedResources()
        when (choice) {
            is GeneralHelperChoice.Tap -> {
                val ctrl = payload.controls.firstOrNull { it.n == choice.controlNumber }
                val nodeIdx = result.indexByControlNumber[choice.controlNumber]
                val target = nodeIdx?.let { idx -> rawNodes.firstOrNull { it.index == idx } }
                if (ctrl == null || target == null) {
                    Log.d("BetaModeGeneral", "stage=overlay status=TARGET_MISSING screen=$ghLastWindowClass tab=$tabHint n=${choice.controlNumber}")
                    stopGeneralHelper(R.string.general_helper_not_sure, GeneralHelperStopReason.BAD_RESPONSE)
                    return
                }
                if (GeneralHelperSession.recordGuidedStep(sig) == GeneralHelperStopReason.MAX_STEPS) {
                    stopGeneralHelper(R.string.general_helper_stopped_steps, GeneralHelperStopReason.MAX_STEPS)
                    return
                }
                val cue = if (ctrl.label == "SEARCH_BOX") {
                    res.getString(R.string.general_helper_tap_search_box)
                } else {
                    res.getString(R.string.general_helper_tap_label, ctrl.label)
                }
                ghLastCueText = cue
                overlay.showSpotlight(
                    targetRect = target.toRect(),
                    primaryText = cue,
                    secondaryText = "",
                    showAlternativeButton = false,
                    forceTopBanner = ctrl.role == "search_box" || rawNodes.any { it.isEditable },
                )
                Log.d(
                    "BetaModeGeneral",
                    "stage=overlay status=SHOWN screen=$ghLastWindowClass tab=$tabHint controls=${payload.controls.size} step=${GeneralHelperSession.state.value.stepCount} n=${ctrl.n} role=${ctrl.role} label='${ctrl.label}'",
                )
                val stepSig = "${latest.scrubbedGoal}|${latest.stepCount}|$pkg|tap|${ctrl.n}|${ctrl.label}"
                if (stepSig != ghLastSpokenSig) {
                    ghLastSpokenSig = stepSig
                    audio.speakTextOnly(cue)
                }
            }
            GeneralHelperChoice.Scroll -> {
                if (GeneralHelperSession.recordGuidedStep(sig) == GeneralHelperStopReason.MAX_STEPS) {
                    stopGeneralHelper(R.string.general_helper_stopped_steps, GeneralHelperStopReason.MAX_STEPS)
                    return
                }
                val cue = res.getString(R.string.general_helper_scroll)
                ghLastCueText = cue
                overlay.showSpotlight(
                    targetRect = null,
                    primaryText = cue,
                    secondaryText = "",
                    showAlternativeButton = false,
                    forceTopBanner = true,
                    isScrollCue = true,
                )
                Log.d(
                    "BetaModeGeneral",
                    "stage=overlay status=SHOWN screen=$ghLastWindowClass tab=$tabHint controls=${payload.controls.size} step=${GeneralHelperSession.state.value.stepCount} choice=SCROLL",
                )
                val stepSig = "${latest.scrubbedGoal}|${latest.stepCount}|$pkg|scroll"
                if (stepSig != ghLastSpokenSig) {
                    ghLastSpokenSig = stepSig
                    audio.speakTextOnly(cue)
                }
            }
            GeneralHelperChoice.Back -> {
                if (GeneralHelperSession.recordGuidedStep(sig) == GeneralHelperStopReason.MAX_STEPS) {
                    stopGeneralHelper(R.string.general_helper_stopped_steps, GeneralHelperStopReason.MAX_STEPS)
                    return
                }
                val cue = res.getString(R.string.general_helper_back)
                ghLastCueText = cue
                overlay.showSpotlight(
                    targetRect = null,
                    primaryText = cue,
                    secondaryText = "",
                    showAlternativeButton = false,
                    forceTopBanner = true,
                )
                Log.d(
                    "BetaModeGeneral",
                    "stage=overlay status=SHOWN screen=$ghLastWindowClass tab=$tabHint controls=${payload.controls.size} step=${GeneralHelperSession.state.value.stepCount} choice=BACK",
                )
                val stepSig = "${latest.scrubbedGoal}|${latest.stepCount}|$pkg|back"
                if (stepSig != ghLastSpokenSig) {
                    ghLastSpokenSig = stepSig
                    audio.speakTextOnly(cue)
                }
            }
            is GeneralHelperChoice.NotSure -> {
                val msgRes = if (choice.reason == NotSureReason.OFFLINE) {
                    R.string.general_helper_offline
                } else {
                    R.string.general_helper_not_sure
                }
                stopGeneralHelper(msgRes, GeneralHelperSession.mapNotSureReason(choice.reason))
            }
        }
    }

    private fun stopGeneralHelper(messageResId: Int, reason: GeneralHelperStopReason) {
        Log.d("BetaModeGeneral", "stage=overlay status=STOPPED screen=$ghLastWindowClass reason=$reason")
        ghEvalJob?.cancel()
        ghLastSpokenSig = ""
        ghLastCueText = ""
        ghRetriedEmpty = false
        GeneralHelperSession.stop(reason)
        val res = localizedResources()
        val msg = res.getString(messageResId)
        val callLabel = res.getString(R.string.general_helper_call_family)
        val closeLabel = res.getString(R.string.general_helper_close)
        overlay.showGeneralHelperStopCard(
            titleText = msg,
            callFamilyText = callLabel,
            closeText = closeLabel,
            onCallFamily = {
                Log.d("BetaModeGeneral", "stage=overlay status=STOP_CARD_CALL_FAMILY")
                audio.stopPlayback()
                overlay.hideStopCard()
                launchCallFamilyDialer()
            },
            onClose = {
                Log.d("BetaModeGeneral", "stage=overlay status=STOP_CARD_CLOSE")
                audio.stopPlayback()
                overlay.hideAll()
            },
        )
        audio.speakTextOnly(msg)
    }

    private fun launchCallFamilyDialer() {
        // Strictly local ACTION_DIAL with PIN-locked family number. NEVER log or transmit the number.
        val num = prefs.dialableFamilyNumber()
        val intent = Intent(Intent.ACTION_DIAL).apply {
            if (num.isNotBlank()) data = Uri.parse("tel:$num")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    override fun onDestroy() {
        _isConnected.value = false
        activeInstance = null
        evalJob?.cancel()
        ghEvalJob?.cancel()
        GeneralHelperSession.stop()
        scope.cancel()
        if (::overlay.isInitialized) overlay.hideAll()
        if (::audio.isInitialized) audio.release()
        super.onDestroy()
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private var activeInstance: WeakReference<BetaModeAccessibilityService>? = null

        fun triggerScamPreview(): Boolean {
            val svc = activeInstance?.get() ?: return false
            svc.triggerPreviewScamShield()
            return true
        }
    }
}
