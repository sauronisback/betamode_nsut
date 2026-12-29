package com.betamode.app

import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.betamode.app.accessibility.GuideSessionManager
import com.betamode.app.audio.BetaAudioEngine
import com.betamode.app.data.AppLocaleState
import com.betamode.app.data.BetaModePrefs
import java.util.Locale
import com.betamode.app.ui.screens.CameraExplainerScreen
import com.betamode.app.ui.screens.CompletionScreen
import com.betamode.app.ui.screens.CreateFamilyPinScreen
import com.betamode.app.ui.screens.DemoReceiptScreen
import com.betamode.app.ui.screens.DidNotUnderstandScreen
import com.betamode.app.ui.screens.ElderHomeScreen
import com.betamode.app.ui.screens.FakePinScreen
import com.betamode.app.ui.screens.FamilyDashboardScreen
import com.betamode.app.ui.screens.FamilyPinGateScreen
import com.betamode.app.ui.screens.HelperOffScreen
import com.betamode.app.ui.screens.LanguageSettingsScreen
import com.betamode.app.ui.screens.ListeningScreen
import com.betamode.app.ui.screens.MicUnavailableScreen
import com.betamode.app.ui.screens.OfflineFallbackScreen
import com.betamode.app.ui.screens.PermissionChecklistScreen
import com.betamode.app.ui.screens.PracticeHubScreen
import com.betamode.app.ui.screens.QrScanningScreen
import com.betamode.app.ui.screens.RealPaymentVoiceGuideScreen
import com.betamode.app.ui.screens.RecipientAmountScreen
import com.betamode.app.ui.screens.ScamDrillScreen
import com.betamode.app.ui.screens.SetupCompleteScreen
import com.betamode.app.ui.screens.UnsupportedTaskScreen
import com.betamode.app.ui.screens.VoiceConfirmationScreen
import com.betamode.app.ui.screens.VoiceRecordingScreen
import com.betamode.app.ui.screens.WelcomeScreen
import com.betamode.app.ui.screens.WhatAiSeesScreen
import com.betamode.app.ui.theme.BetaColors
import com.betamode.app.ui.theme.BetaModeTheme

private object Routes {
    const val WELCOME = "welcome"
    const val CHECKLIST = "checklist"
    const val CREATE_PIN = "create_pin"
    const val VOICE_RECORD = "voice_record"
    const val SETUP_COMPLETE = "setup_complete"
    const val HOME = "home"
    const val LISTENING = "listening"
    const val CONFIRM = "confirm"
    const val COMPLETION = "completion"
    const val NOT_UNDERSTOOD = "not_understood"
    const val MIC_UNAVAILABLE = "mic_unavailable"
    const val OFFLINE_FALLBACK = "offline_fallback"
    const val HELPER_OFF = "helper_off"
    const val UNSUPPORTED = "unsupported"
    const val PRACTICE_HUB = "practice_hub"
    const val CAMERA_EXPLAINER = "camera_explainer"
    const val QR_SCAN = "qr_scan"
    const val RECIPIENT_AMOUNT = "recipient_amount"
    const val FAKE_PIN = "fake_pin"
    const val DEMO_RECEIPT = "demo_receipt"
    const val REAL_PAY = "real_pay"
    const val SCAM_DRILL = "scam_drill"
    const val FAMILY_PIN = "family_pin"
    const val FAMILY_DASH = "family_dash"
    const val FAMILY_LANGUAGE = "family_language"
    const val WHAT_AI_SEES = "what_ai_sees"
}

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: BetaModePrefs
    private lateinit var audio: BetaAudioEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = BetaModePrefs(this)
        audio = BetaAudioEngine(this, prefs)

        setContent {
            val activeLang by AppLocaleState.languageTag.collectAsState()
            val localizedPair = remember(activeLang) {
                val config = Configuration(resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(activeLang))
                }
                val localizedRes = createConfigurationContext(config).resources
                val wrapper = object : ContextWrapper(this@MainActivity) {
                    override fun getResources(): Resources = localizedRes
                }
                wrapper to localizedRes.configuration
            }

            CompositionLocalProvider(
                LocalContext provides localizedPair.first,
                LocalConfiguration provides localizedPair.second,
            ) {
                BetaModeTheme {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding(),
                        color = BetaColors.Background,
                    ) {
                    val navController = rememberNavController()
                    val session by GuideSessionManager.session.collectAsState()

                    var pendingTranscript by remember { mutableStateOf("राहुल को फोटो भेजना है") }
                    var demoRecipient by remember { mutableStateOf("Beti (Demo)") }

                    LaunchedEffect(session.isCompleted) {
                        if (session.isCompleted) {
                            navController.navigate(Routes.COMPLETION) {
                                launchSingleTop = true
                            }
                        }
                    }

                    val startRoute = remember {
                        if (prefs.isSetupComplete && prefs.familyPin.length == 4) Routes.HOME else Routes.WELCOME
                    }

                    NavHost(navController = navController, startDestination = startRoute) {
                        composable(Routes.WELCOME) {
                            WelcomeScreen(
                                prefs = prefs,
                                onStartSetup = { navController.navigate(Routes.CHECKLIST) },
                                onOpenHome = {
                                    when {
                                        !com.betamode.app.ui.screens.isAccessibilityEnabled(this@MainActivity) -> {
                                            navController.navigate(Routes.CHECKLIST)
                                        }
                                        prefs.familyPin.length != 4 -> {
                                            navController.navigate(Routes.CREATE_PIN)
                                        }
                                        else -> {
                                            prefs.isSetupComplete = true
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.WELCOME) { inclusive = true }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                        composable(Routes.CHECKLIST) {
                            PermissionChecklistScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                                onContinue = {
                                    if (prefs.isSetupComplete) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate(Routes.CREATE_PIN)
                                    }
                                },
                            )
                        }
                        composable(Routes.CREATE_PIN) {
                            CreateFamilyPinScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                                onPinSaved = { navController.navigate(Routes.VOICE_RECORD) },
                            )
                        }
                        composable(Routes.VOICE_RECORD) {
                            VoiceRecordingScreen(
                                prefs = prefs,
                                audio = audio,
                                onBack = { navController.popBackStack() },
                                onFinish = {
                                    if (prefs.isSetupComplete) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate(Routes.SETUP_COMPLETE)
                                    }
                                },
                            )
                        }
                        composable(Routes.SETUP_COMPLETE) {
                            SetupCompleteScreen(
                                prefs = prefs,
                                onOpenHome = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.WELCOME) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable(Routes.HOME) {
                            ElderHomeScreen(
                                prefs = prefs,
                                onOpenFamilyLock = { navController.navigate(Routes.FAMILY_PIN) },
                                onTapSpeak = { navController.navigate(Routes.LISTENING) },
                                onQuickStartTask = { query ->
                                    pendingTranscript = query
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onOpenPaymentHub = { navController.navigate(Routes.PRACTICE_HUB) },
                                onOpenLearnMore = { navController.navigate(Routes.OFFLINE_FALLBACK) },
                                onOpenHelperOff = { navController.navigate(Routes.HELPER_OFF) },
                            )
                        }
                        composable(Routes.LISTENING) {
                            ListeningScreen(
                                prefs = prefs,
                                onTranscriptReady = { heard ->
                                    pendingTranscript = heard
                                    navController.navigate(Routes.CONFIRM) {
                                        popUpTo(Routes.LISTENING) { inclusive = true }
                                    }
                                },
                                onNotUnderstood = {
                                    navController.navigate(Routes.NOT_UNDERSTOOD) {
                                        popUpTo(Routes.LISTENING) { inclusive = true }
                                    }
                                },
                                onMicUnavailable = {
                                    navController.navigate(Routes.MIC_UNAVAILABLE) {
                                        popUpTo(Routes.LISTENING) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Routes.CONFIRM) {
                            VoiceConfirmationScreen(
                                transcript = pendingTranscript,
                                onConfirm = {
                                    navController.popBackStack(Routes.HOME, inclusive = false)
                                },
                                onSpeakAgain = {
                                    navController.navigate(Routes.LISTENING) {
                                        popUpTo(Routes.CONFIRM) { inclusive = true }
                                    }
                                },
                                onUnsupported = {
                                    navController.navigate(Routes.UNSUPPORTED) {
                                        popUpTo(Routes.CONFIRM) { inclusive = true }
                                    }
                                },
                                onOpenPayment = {
                                    navController.navigate(Routes.PRACTICE_HUB) {
                                        popUpTo(Routes.HOME) { inclusive = false }
                                    }
                                },
                            )
                        }
                        composable(Routes.COMPLETION) {
                            CompletionScreen(
                                goalIntent = session.completedGoalIntent,
                                targetName = session.completedName,
                                onGoHome = {
                                    GuideSessionManager.clearCompletion()
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.HOME) { inclusive = true }
                                    }
                                },
                                onLearnMore = {
                                    GuideSessionManager.clearCompletion()
                                    navController.navigate(Routes.OFFLINE_FALLBACK) {
                                        popUpTo(Routes.HOME) { inclusive = false }
                                    }
                                },
                            )
                        }
                        composable(Routes.NOT_UNDERSTOOD) {
                            DidNotUnderstandScreen(
                                onSpeakAgain = {
                                    navController.navigate(Routes.LISTENING) {
                                        popUpTo(Routes.NOT_UNDERSTOOD) { inclusive = true }
                                    }
                                },
                                onGoHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                            )
                        }
                        composable(Routes.MIC_UNAVAILABLE) {
                            MicUnavailableScreen(
                                onPickPhoto = {
                                    pendingTranscript = "फोटो भेजना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContact = {
                                    pendingTranscript = "नंबर सेव करना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVideoCall = {
                                    pendingTranscript = "WhatsApp video call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceCall = {
                                    pendingTranscript = "WhatsApp call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickMessage = {
                                    pendingTranscript = "WhatsApp message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceMsg = {
                                    pendingTranscript = "WhatsApp voice message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContactCall = {
                                    pendingTranscript = "Contacts se call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onOpenFamilyLock = { navController.navigate(Routes.FAMILY_PIN) },
                            )
                        }
                        composable(Routes.OFFLINE_FALLBACK) {
                            OfflineFallbackScreen(
                                onPickPhoto = {
                                    pendingTranscript = "फोटो भेजना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContact = {
                                    pendingTranscript = "नंबर सेव करना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVideoCall = {
                                    pendingTranscript = "WhatsApp video call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceCall = {
                                    pendingTranscript = "WhatsApp call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickMessage = {
                                    pendingTranscript = "WhatsApp message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceMsg = {
                                    pendingTranscript = "WhatsApp voice message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContactCall = {
                                    pendingTranscript = "Contacts se call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onOpenPayment = { navController.navigate(Routes.PRACTICE_HUB) },
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Routes.HELPER_OFF) {
                            HelperOffScreen(
                                onOpenFamilyPin = { navController.navigate(Routes.FAMILY_PIN) },
                                onGoHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                            )
                        }
                        composable(Routes.UNSUPPORTED) {
                            UnsupportedTaskScreen(
                                onPickPhoto = {
                                    pendingTranscript = "फोटो भेजना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContact = {
                                    pendingTranscript = "नंबर सेव करना है"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVideoCall = {
                                    pendingTranscript = "WhatsApp video call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceCall = {
                                    pendingTranscript = "WhatsApp call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickMessage = {
                                    pendingTranscript = "WhatsApp message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickVoiceMsg = {
                                    pendingTranscript = "WhatsApp voice message bhejna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                                onPickContactCall = {
                                    pendingTranscript = "Contacts se call karna hai"
                                    navController.navigate(Routes.CONFIRM)
                                },
                            )
                        }
                        composable(Routes.PRACTICE_HUB) {
                            PracticeHubScreen(
                                onBack = { navController.popBackStack() },
                                onOpenQrDemo = { navController.navigate(Routes.CAMERA_EXPLAINER) },
                                onOpenScamDrill = { navController.navigate(Routes.SCAM_DRILL) },
                                onOpenRealPayGuide = { navController.navigate(Routes.REAL_PAY) },
                            )
                        }
                        composable(Routes.CAMERA_EXPLAINER) {
                            CameraExplainerScreen(
                                onBack = { navController.popBackStack() },
                                onOpenCamera = { navController.navigate(Routes.QR_SCAN) },
                            )
                        }
                        composable(Routes.QR_SCAN) {
                            QrScanningScreen(
                                onBack = { navController.popBackStack() },
                                onScanned = { name ->
                                    demoRecipient = name
                                    navController.navigate(Routes.RECIPIENT_AMOUNT)
                                },
                            )
                        }
                        composable(Routes.RECIPIENT_AMOUNT) {
                            RecipientAmountScreen(
                                recipientName = demoRecipient,
                                onBack = { navController.popBackStack() },
                                onContinue = { navController.navigate(Routes.FAKE_PIN) },
                            )
                        }
                        composable(Routes.FAKE_PIN) {
                            FakePinScreen(
                                onBack = { navController.popBackStack() },
                                onPinDone = { navController.navigate(Routes.DEMO_RECEIPT) },
                            )
                        }
                        composable(Routes.DEMO_RECEIPT) {
                            DemoReceiptScreen(
                                recipientName = demoRecipient,
                                onGoHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                                onPracticeAgain = {
                                    navController.popBackStack(Routes.PRACTICE_HUB, inclusive = false)
                                },
                            )
                        }
                        composable(Routes.REAL_PAY) {
                            RealPaymentVoiceGuideScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SCAM_DRILL) {
                            ScamDrillScreen(
                                onBack = { navController.popBackStack() },
                                onGoHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                            )
                        }
                        composable(Routes.FAMILY_PIN) {
                            FamilyPinGateScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                                onUnlocked = {
                                    navController.navigate(Routes.FAMILY_DASH) {
                                        popUpTo(Routes.FAMILY_PIN) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable(Routes.FAMILY_DASH) {
                            FamilyDashboardScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                                onOpenChecklist = { navController.navigate(Routes.CHECKLIST) },
                                onOpenVoiceClips = { navController.navigate(Routes.VOICE_RECORD) },
                                onOpenLanguage = { navController.navigate(Routes.FAMILY_LANGUAGE) },
                                onOpenWhatAiSees = { navController.navigate(Routes.WHAT_AI_SEES) },
                                onLockAndGoHome = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.HOME) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable(Routes.FAMILY_LANGUAGE) {
                            LanguageSettingsScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Routes.WHAT_AI_SEES) {
                            WhatAiSeesScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
                }
            }
        }
    }

    override fun onDestroy() {
        if (::audio.isInitialized) audio.release()
        super.onDestroy()
    }
}

