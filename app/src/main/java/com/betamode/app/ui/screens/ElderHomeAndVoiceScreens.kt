package com.betamode.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.betamode.app.R
import com.betamode.app.accessibility.BetaModeAccessibilityService
import com.betamode.app.accessibility.GuideSessionManager
import com.betamode.app.ai.LocalQueryParser
import com.betamode.app.data.BetaModePrefs
import com.betamode.app.guide.YouTubeBhajanGuide
import com.betamode.app.safety.GeneralHelperSafetyLayer
import com.betamode.app.safety.GeneralHelperSession
import com.betamode.app.ui.components.BetaBadgeIllustration
import com.betamode.app.ui.components.BetaPrimaryButton
import com.betamode.app.ui.components.BetaSecondaryButton
import com.betamode.app.ui.components.bilingualLine
import com.betamode.app.ui.theme.BetaColors

// E1: Elder Home (Standard & Largest Text modes)
@Composable
fun ElderHomeScreen(
    prefs: BetaModePrefs,
    onOpenFamilyLock: () -> Unit,
    onTapSpeak: () -> Unit,
    onQuickStartTask: (String) -> Unit,
    onOpenPaymentHub: () -> Unit,
    onOpenLearnMore: () -> Unit,
    onOpenHelperOff: () -> Unit,
) {
    val context = LocalContext.current
    val helperConnected by BetaModeAccessibilityService.isConnected.collectAsState()
    val helperActive = helperConnected || isAccessibilityEnabled(context)

    val isHindi = prefs.languageTag == "hi"
    val micPrompt = if (isHindi && prefs.romanFirst) {
        stringResource(R.string.home_mic_prompt_roman)
    } else {
        stringResource(R.string.home_mic_prompt)
    }
    val greetingText = if (prefs.elderName.isNotBlank()) {
        stringResource(R.string.home_greeting_name, prefs.elderName)
    } else {
        stringResource(R.string.home_greeting)
    }

    if (prefs.largestText) {
        // E1 Home, largest text variant: Mic + one prompt line + Aur Seekhein
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BetaColors.Background)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_greeting),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.TitleNavy,
                )
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenFamilyLock),
                    shape = CircleShape,
                    color = BetaColors.Surface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Family Lock", tint = BetaColors.InkMuted)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(216.dp)
                    .clip(CircleShape)
                    .background(BetaColors.BlueMist),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(176.dp)
                        .clip(CircleShape)
                        .background(BetaColors.Primary)
                        .clickable {
                            if (helperActive) onTapSpeak() else onOpenHelperOff()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Mic,
                        contentDescription = micPrompt,
                        tint = Color.White,
                        modifier = Modifier.size(72.dp),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = micPrompt,
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = BetaColors.TitleNavy,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            Spacer(Modifier.weight(1f))

            LargeStackTile(
                icon = Icons.Outlined.FormatListBulleted,
                iconBg = BetaColors.BlueMist,
                iconTint = BetaColors.Primary,
                cardBg = BetaColors.Surface,
                label = stringResource(R.string.home_learn_more),
                onClick = onOpenLearnMore,
            )
        }
        return
    }

    // Standard E1 Senior Home: clean greeting + centered Mic + one prompt line + Aur Seekhein
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = BetaColors.TitleNavy,
        ) {
            Box(modifier = Modifier.padding(20.dp)) {
                Column(modifier = Modifier.padding(end = 52.dp)) {
                    Text(
                        text = greetingText,
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.home_question),
                        fontSize = 17.sp,
                        color = BetaColors.BannerSub,
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenFamilyLock),
                    shape = CircleShape,
                    color = BetaColors.Surface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Family Lock", tint = BetaColors.TitleNavy)
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(BetaColors.BlueMist),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .clip(CircleShape)
                    .background(BetaColors.Primary)
                    .clickable {
                        if (helperActive) onTapSpeak() else onOpenHelperOff()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = micPrompt,
                    tint = Color.White,
                    modifier = Modifier.size(72.dp),
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(
            text = micPrompt,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(Modifier.weight(1f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenLearnMore),
            shape = RoundedCornerShape(22.dp),
            color = BetaColors.Surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BetaColors.BlueMist),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.FormatListBulleted, contentDescription = null, tint = BetaColors.Primary)
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.home_learn_more),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.TitleNavy,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(BetaColors.BlueMist),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BetaColors.Primary)
                }
            }
        }
    }
}

@Composable
private fun LargeStackTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    cardBg: Color,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint)
            }
            Spacer(Modifier.width(16.dp))
            Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
        }
    }
}

// E2a: Offline Speech Listening
@Composable
fun ListeningScreen(
    prefs: BetaModePrefs,
    onTranscriptReady: (String) -> Unit,
    onNotUnderstood: () -> Unit,
    onMicUnavailable: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val (title, sub) = bilingualLine(prefs.romanFirst, R.string.listening, R.string.listening_roman)
    val (examplePrimary, exampleSecondary) = bilingualLine(
        prefs.romanFirst,
        R.string.listening_example,
        R.string.listening_example_roman,
    )

    var recognizerStarted by remember { mutableStateOf(false) }
    var partialHeard by remember { mutableStateOf("") }
    var usedDialogFallback by remember { mutableStateOf(false) }

    val speechLang = remember(prefs.languageTag) {
        when (prefs.languageTag) {
            "en" -> "en-IN"
            "bn" -> "bn-IN"
            "gu" -> "gu-IN"
            "kn" -> "kn-IN"
            "mr" -> "mr-IN"
            "ta" -> "ta-IN"
            "te" -> "te-IN"
            else -> "hi-IN"
        }
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val heard = matches?.firstOrNull()?.trim().orEmpty()
            Log.d("BetaModeMic", "Dialog onResult matches=$matches")
            if (heard.isBlank()) onNotUnderstood() else onTranscriptReady(heard)
        } else {
            Log.d("BetaModeMic", "Dialog cancelled code=${result.resultCode}")
            onBack()
        }
    }

    fun launchSystemSpeechDialog() {
        val dlgIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang)
            putExtra(RecognizerIntent.EXTRA_PROMPT, examplePrimary)
        }
        if (dlgIntent.resolveActivity(context.packageManager) != null) {
            usedDialogFallback = true
            Log.d("BetaModeMic", "Launching system speech dialog lang=$speechLang")
            speechActivityLauncher.launch(dlgIntent)
        } else {
            Log.w("BetaModeMic", "No system RECOGNIZE_SPEECH activity available")
            onMicUnavailable()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        Log.d("BetaModeMic", "RECORD_AUDIO granted=$granted")
        if (!granted) onMicUnavailable() else recognizerStarted = true
    }

    val pulse = rememberInfiniteTransition(label = "micPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "scale",
    )

    DisposableEffect(recognizerStarted) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            Log.d("BetaModeMic", "Requesting RECORD_AUDIO permission")
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            onDispose { }
        } else if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.w("BetaModeMic", "SpeechRecognizer.isRecognitionAvailable=false")
            if (!usedDialogFallback) launchSystemSpeechDialog() else onMicUnavailable()
            onDispose { }
        } else {
            Log.d("BetaModeMic", "Starting SpeechRecognizer lang=$speechLang")
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    Log.d("BetaModeMic", "onReadyForSpeech")
                }
                override fun onBeginningOfSpeech() {
                    Log.d("BetaModeMic", "onBeginningOfSpeech")
                }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    Log.d("BetaModeMic", "onEndOfSpeech")
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotBlank()) partialHeard = partial
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    Log.w("BetaModeMic", "SpeechRecognizer onError=$error usedDialogFallback=$usedDialogFallback")
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                        SpeechRecognizer.ERROR_AUDIO -> onMicUnavailable()
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> onNotUnderstood()
                        else -> if (!usedDialogFallback) {
                            runCatching { sr.destroy() }
                            launchSystemSpeechDialog()
                        } else {
                            onMicUnavailable()
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    Log.d("BetaModeMic", "onResults matches=$matches")
                    val heard = matches?.firstOrNull()?.trim().orEmpty()
                    if (heard.isBlank()) onNotUnderstood() else onTranscriptReady(heard)
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching {
                sr.startListening(intent)
            }.onFailure {
                Log.w("BetaModeMic", "startListening failed: ${it.message}")
                if (!usedDialogFallback) launchSystemSpeechDialog() else onMicUnavailable()
            }
            onDispose {
                sr.destroy()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        if (sub.isNotBlank()) {
            Text(sub, fontSize = 17.sp, color = BetaColors.InkMuted)
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(196.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(BetaColors.BlueMist),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .clip(CircleShape)
                    .background(BetaColors.Primary)
                    .clickable {
                        if (!usedDialogFallback) launchSystemSpeechDialog()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(62.dp))
            }
        }

        if (partialHeard.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "“$partialHeard…”",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = BetaColors.Primary,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onTranscriptReady(examplePrimary) },
            shape = RoundedCornerShape(20.dp),
            color = BetaColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.listening_example_label), fontSize = 14.sp, color = BetaColors.InkMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "“$examplePrimary”",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.Ink,
                    textAlign = TextAlign.Center,
                )
                if (exampleSecondary.isNotBlank()) {
                    Text(exampleSecondary, fontSize = 14.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        BetaSecondaryButton(text = "<  ${stringResource(R.string.back_btn)}", onClick = onBack)
    }
}

// E2b: Voice Confirmation Screen
@Composable
fun VoiceConfirmationScreen(
    transcript: String,
    onConfirm: (LocalQueryParser.ParsedQuery) -> Unit,
    onSpeakAgain: () -> Unit,
    onUnsupported: () -> Unit,
    onOpenPayment: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { BetaModePrefs(context) }
    val parsed = remember(transcript) { LocalQueryParser.parse(transcript) }
    val isAlarmBetaOverride = prefs.generalHelperBetaEnabled &&
        parsed.goalIntent == "call_contact" &&
        GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest(transcript)
    val useGeneralHelperBeta = prefs.generalHelperBetaEnabled && (!parsed.isSupported || isAlarmBetaOverride)
    var statusNotice by remember(transcript) { mutableStateOf<String?>(null) }
    var showCallFamilyBtn by remember(transcript) { mutableStateOf(false) }
    val ytOfflineMsg = stringResource(R.string.youtube_offline_msg)
    val ytMissingMsg = stringResource(R.string.youtube_missing_msg)
    val ghNotSureMsg = stringResource(R.string.general_helper_not_sure)
    val ghOfflineMsg = stringResource(R.string.general_helper_offline)

    LaunchedEffect(transcript, parsed.isSupported, prefs.generalHelperBetaEnabled) {
        Log.d(
            "BetaModeGeneral",
            "stage=parser supported=${parsed.isSupported} intent=${parsed.goalIntent} betaEnabled=${prefs.generalHelperBetaEnabled} alarmOverride=$isAlarmBetaOverride betaFallback=$useGeneralHelperBeta",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.heard_title), fontSize = 20.sp, color = BetaColors.Ink)
        Spacer(Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = BetaColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "“$transcript”",
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.TitleNavy,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Text(stringResource(R.string.heard_question), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = BetaColors.Ink)
        Spacer(Modifier.height(4.dp))
        val noteRes = when {
            useGeneralHelperBeta -> R.string.heard_note_general_beta
            parsed.goalIntent == "save_contact" || parsed.goalIntent == "call_contact" -> R.string.heard_note_contacts
            parsed.goalIntent == "practice_payment" -> R.string.heard_note_payment
            parsed.goalIntent == "youtube_bhajan" -> R.string.heard_note_youtube
            else -> R.string.heard_note
        }
        Text(
            text = stringResource(noteRes),
            fontSize = 15.sp,
            color = BetaColors.InkMuted,
        )

        statusNotice?.let { notice ->
            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = BetaColors.AmberMist,
            ) {
                Text(
                    text = notice,
                    modifier = Modifier.padding(14.dp),
                    fontSize = 16.sp,
                    color = BetaColors.AmberInk,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.weight(1f))

        BetaPrimaryButton(
            text = "✓  ${stringResource(R.string.yes_go)}",
            containerColor = BetaColors.Success,
            onClick = {
                when {
                    useGeneralHelperBeta -> {
                        val safeGoal = GeneralHelperSafetyLayer.scrubGoal(transcript)
                        if (safeGoal == null) {
                            val reason = when {
                                transcript.isBlank() -> "EMPTY"
                                transcript.trim().length > 60 -> "TOO_LONG"
                                transcript.contains('@') -> "HAS_AT"
                                transcript.any { it.isDigit() } -> "HAS_DIGIT"
                                else -> "FILTERED_OR_UNKNOWN"
                            }
                            Log.d("BetaModeGeneral", "stage=goal_scrub status=REJECTED reason=$reason")
                            statusNotice = ghNotSureMsg
                            showCallFamilyBtn = true
                        } else if (!GeneralHelperSession.isOnline(context)) {
                            Log.d("BetaModeGeneral", "stage=goal_scrub status=OK")
                            Log.d("BetaModeGeneral", "stage=app_launch status=OFFLINE")
                            statusNotice = ghOfflineMsg
                            showCallFamilyBtn = true
                        } else {
                            Log.d("BetaModeGeneral", "stage=goal_scrub status=OK")
                            val resolved = GeneralHelperSafetyLayer.resolveLaunchApp(context, transcript)
                            if (resolved == null) {
                                Log.d("BetaModeGeneral", "stage=app_launch status=NO_APP_MATCH")
                                statusNotice = ghNotSureMsg
                                showCallFamilyBtn = true
                            } else {
                                val (pkg, intent) = resolved
                                GeneralHelperSession.start(safeGoal, pkg)
                                val launched = runCatching { context.startActivity(intent) }.isSuccess
                                if (launched) {
                                    Log.d("BetaModeGeneral", "stage=app_launch status=LAUNCHED pkg=$pkg")
                                    onConfirm(parsed)
                                } else {
                                    Log.d("BetaModeGeneral", "stage=app_launch status=LAUNCH_FAILED pkg=$pkg")
                                    GeneralHelperSession.stop()
                                    statusNotice = ghNotSureMsg
                                    showCallFamilyBtn = true
                                }
                            }
                        }
                    }
                    !parsed.isSupported -> onUnsupported()
                    parsed.goalIntent == "practice_payment" -> onOpenPayment()
                    parsed.goalIntent == YouTubeBhajanGuide.GOAL_INTENT -> {
                        when (YouTubeBhajanGuide.launchSearch(context, parsed.localTargetName ?: "bhajan")) {
                            YouTubeBhajanGuide.LaunchOutcome.LAUNCHED -> {
                                GuideSessionManager.startSession(
                                    goalIntent = parsed.goalIntent,
                                    targetAppPackage = parsed.targetAppPackage,
                                    localTargetName = parsed.localTargetName,
                                )
                                onConfirm(parsed)
                            }
                            YouTubeBhajanGuide.LaunchOutcome.OFFLINE -> {
                                statusNotice = ytOfflineMsg
                            }
                            YouTubeBhajanGuide.LaunchOutcome.MISSING_APP -> {
                                statusNotice = ytMissingMsg
                            }
                        }
                    }
                    else -> {
                        GuideSessionManager.startSession(
                            goalIntent = parsed.goalIntent,
                            targetAppPackage = parsed.targetAppPackage,
                            localTargetName = parsed.localTargetName,
                            localContactNumber = parsed.localContactNumber,
                        )
                        val launched = GuideSessionManager.launchTargetApp(context, parsed.goalIntent)
                        if (launched) {
                            onConfirm(parsed)
                        } else {
                            onUnsupported()
                        }
                    }
                }
            },
        )
        if (showCallFamilyBtn) {
            Spacer(Modifier.height(12.dp))
            BetaPrimaryButton(
                text = stringResource(R.string.general_helper_call_family),
                leadingIcon = Icons.Outlined.Call,
                containerColor = BetaColors.Success,
                onClick = {
                    val num = prefs.dialableFamilyNumber()
                    val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                        if (num.isNotBlank()) data = Uri.parse("tel:$num")
                    }
                    runCatching { context.startActivity(dialIntent) }
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(
            text = stringResource(R.string.speak_again),
            leadingIcon = Icons.Outlined.Mic,
            onClick = onSpeakAgain,
        )
    }
}

// E8 / C6: Task Completion Screen
@Composable
fun CompletionScreen(
    goalIntent: String,
    targetName: String?,
    onGoHome: () -> Unit,
    onLearnMore: () -> Unit,
) {
    val title = when (goalIntent) {
        "save_contact" -> stringResource(R.string.done_number_title)
        "whatsapp_message" -> stringResource(R.string.done_message_title)
        "whatsapp_voice_msg" -> stringResource(R.string.done_voice_title)
        else -> stringResource(R.string.done_photo_title)
    }
    val sub = if (goalIntent == "save_contact") {
        stringResource(R.string.done_number_sub, targetName ?: "Contact")
    } else {
        stringResource(R.string.done_photo_sub)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = BetaColors.SuccessMist,
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BetaBadgeIllustration(
                    icon = Icons.Outlined.Check,
                    tint = BetaColors.Success,
                    containerColor = BetaColors.Surface,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = title,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(sub, fontSize = 16.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(
            text = stringResource(R.string.go_home_roman),
            leadingIcon = Icons.Outlined.Home,
            onClick = onGoHome,
        )
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(
            text = stringResource(R.string.learn_more),
            onClick = onLearnMore,
        )
    }
}

// S1: Did not understand
@Composable
fun DidNotUnderstandScreen(onSpeakAgain: () -> Unit, onGoHome: () -> Unit) {
    StatusFallbackScaffold(
        icon = Icons.Outlined.HelpOutline,
        iconTint = BetaColors.Primary,
        iconBg = BetaColors.BlueMist,
        title = stringResource(R.string.not_understood),
        subtitle = stringResource(R.string.speak_slowly),
        primaryText = stringResource(R.string.speak_again),
        primaryIcon = Icons.Outlined.Mic,
        onPrimary = onSpeakAgain,
        secondaryText = stringResource(R.string.go_home),
        secondaryIcon = Icons.Outlined.Home,
        onSecondary = onGoHome,
    )
}

// S2: Mic unavailable
@Composable
fun MicUnavailableScreen(
    onPickPhoto: () -> Unit,
    onPickContact: () -> Unit,
    onPickVideoCall: () -> Unit = {},
    onPickVoiceCall: () -> Unit = {},
    onPickMessage: () -> Unit = {},
    onPickVoiceMsg: () -> Unit = {},
    onPickContactCall: () -> Unit = {},
    onOpenFamilyLock: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BetaBadgeIllustration(
            icon = Icons.Outlined.MicOff,
            tint = BetaColors.AmberInk,
            containerColor = BetaColors.AmberMist,
        )
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.mic_off_title), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.mic_off_sub), fontSize = 17.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(text = stringResource(R.string.large_send_photo), leadingIcon = Icons.Outlined.PhotoLibrary, onClick = onPickPhoto)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_message), leadingIcon = Icons.Outlined.ChatBubbleOutline, onClick = onPickMessage)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_msg), leadingIcon = Icons.Outlined.Mic, onClick = onPickVoiceMsg)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_video_call), leadingIcon = Icons.Outlined.Videocam, onClick = onPickVideoCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_call), leadingIcon = Icons.Outlined.Call, onClick = onPickVoiceCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_contact_call), leadingIcon = Icons.Outlined.ContactPhone, onClick = onPickContactCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_save_number), leadingIcon = Icons.Outlined.PersonAddAlt, onClick = onPickContact)
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onOpenFamilyLock) {
            Text(stringResource(R.string.mic_off_family), fontSize = 15.sp, color = BetaColors.TitleNavy, fontWeight = FontWeight.SemiBold)
        }
    }
}

// S4: Offline fallback / Aur Seekhein task picker
@Composable
fun OfflineFallbackScreen(
    onPickPhoto: () -> Unit,
    onPickContact: () -> Unit,
    onPickVideoCall: () -> Unit = {},
    onPickVoiceCall: () -> Unit = {},
    onPickMessage: () -> Unit = {},
    onPickVoiceMsg: () -> Unit = {},
    onPickContactCall: () -> Unit = {},
    onOpenPayment: () -> Unit,
    onBack: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BetaBadgeIllustration(
            icon = Icons.Outlined.FormatListBulleted,
            tint = BetaColors.Primary,
            containerColor = BetaColors.BlueMist,
        )
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.offline_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.offline_sub), fontSize = 17.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(20.dp))
        BetaPrimaryButton(text = stringResource(R.string.offline_photo), leadingIcon = Icons.Outlined.PhotoLibrary, onClick = onPickPhoto)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_message), leadingIcon = Icons.Outlined.ChatBubbleOutline, onClick = onPickMessage)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_msg), leadingIcon = Icons.Outlined.Mic, onClick = onPickVoiceMsg)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_video_call), leadingIcon = Icons.Outlined.Videocam, onClick = onPickVideoCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_call), leadingIcon = Icons.Outlined.Call, onClick = onPickVoiceCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_contact_call), leadingIcon = Icons.Outlined.ContactPhone, onClick = onPickContactCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_save_number), leadingIcon = Icons.Outlined.PersonAddAlt, onClick = onPickContact)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_learn_payment), leadingIcon = Icons.Outlined.VerifiedUser, containerColor = BetaColors.Success, onClick = onOpenPayment)
        Spacer(Modifier.height(14.dp))
        BetaSecondaryButton(text = stringResource(R.string.back_btn), onClick = onBack)
    }
}

// S5: Helper off
@Composable
fun HelperOffScreen(onOpenFamilyPin: () -> Unit, onGoHome: () -> Unit) {
    StatusFallbackScaffold(
        icon = Icons.Outlined.HelpOutline,
        iconTint = BetaColors.AmberInk,
        iconBg = BetaColors.AmberMist,
        title = stringResource(R.string.helper_off_title),
        subtitle = stringResource(R.string.helper_off_sub),
        primaryText = stringResource(R.string.for_family),
        primaryIcon = Icons.Outlined.Lock,
        onPrimary = onOpenFamilyPin,
        secondaryText = stringResource(R.string.go_home),
        secondaryIcon = Icons.Outlined.Home,
        onSecondary = onGoHome,
    )
}

// S6: Unsupported task
@Composable
fun UnsupportedTaskScreen(
    onPickPhoto: () -> Unit,
    onPickContact: () -> Unit,
    onPickVideoCall: () -> Unit = {},
    onPickVoiceCall: () -> Unit = {},
    onPickMessage: () -> Unit = {},
    onPickVoiceMsg: () -> Unit = {},
    onPickContactCall: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BetaBadgeIllustration(
            icon = Icons.Outlined.Info,
            tint = BetaColors.Primary,
            containerColor = BetaColors.BlueMist,
        )
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.unsupported_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.unsupported_sub), fontSize = 17.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(text = stringResource(R.string.large_send_photo), leadingIcon = Icons.Outlined.PhotoLibrary, onClick = onPickPhoto)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_message), leadingIcon = Icons.Outlined.ChatBubbleOutline, onClick = onPickMessage)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_msg), leadingIcon = Icons.Outlined.Mic, onClick = onPickVoiceMsg)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_video_call), leadingIcon = Icons.Outlined.Videocam, onClick = onPickVideoCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_voice_call), leadingIcon = Icons.Outlined.Call, onClick = onPickVoiceCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_contact_call), leadingIcon = Icons.Outlined.ContactPhone, onClick = onPickContactCall)
        Spacer(Modifier.height(10.dp))
        BetaPrimaryButton(text = stringResource(R.string.large_save_number), leadingIcon = Icons.Outlined.PersonAddAlt, onClick = onPickContact)
    }
}

@Composable
private fun StatusFallbackScaffold(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    primaryText: String,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onPrimary: () -> Unit,
    secondaryText: String,
    secondaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onSecondary: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BetaBadgeIllustration(icon = icon, tint = iconTint, containerColor = iconBg)
        Spacer(Modifier.height(20.dp))
        Text(title, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, fontSize = 16.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(text = primaryText, leadingIcon = primaryIcon, onClick = onPrimary)
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(text = secondaryText, leadingIcon = secondaryIcon, onClick = onSecondary)
    }
}

