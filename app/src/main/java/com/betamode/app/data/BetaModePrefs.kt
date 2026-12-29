package com.betamode.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

object AppLocaleState {
    private val _languageTag = MutableStateFlow("hi")
    val languageTag: StateFlow<String> = _languageTag.asStateFlow()

    fun setLanguage(tag: String) {
        _languageTag.value = tag
    }
}

object ScamShieldState {
    private val _alertCount = MutableStateFlow(0)
    val alertCount: StateFlow<Int> = _alertCount.asStateFlow()

    private val _lastApp = MutableStateFlow("")
    val lastApp: StateFlow<String> = _lastApp.asStateFlow()

    fun sync(count: Int, lastAppName: String) {
        _alertCount.value = count
        _lastApp.value = lastAppName
    }
}

enum class VoiceClipType(val fileName: String) {
    TAP_HERE("clip_tap_here.m4a"),
    WRONG_TAP("clip_wrong_tap.m4a"),
    DONE("clip_done.m4a"),
}

data class SupportedLanguage(
    val tag: String,
    val nativeLabel: String,
    val englishLabel: String,
) {
    val displayLabel: String get() = "$nativeLabel · $englishLabel"
}

object LanguageCatalog {
    val all = listOf(
        SupportedLanguage("hi", "हिन्दी", "Hindi"),
        SupportedLanguage("en", "English", "English"),
        SupportedLanguage("bn", "বাংলা", "Bengali"),
        SupportedLanguage("gu", "ગુજરાતી", "Gujarati"),
        SupportedLanguage("kn", "ಕನ್ನಡ", "Kannada"),
        SupportedLanguage("mr", "मराठी", "Marathi"),
        SupportedLanguage("ta", "தமிழ்", "Tamil"),
        SupportedLanguage("te", "తెలుగు", "Telugu"),
    )

    fun byTag(tag: String): SupportedLanguage =
        all.firstOrNull { it.tag == tag } ?: all.first()
}

class BetaModePrefs(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("beta_mode_prefs", Context.MODE_PRIVATE)

    var isSetupComplete: Boolean
        get() = prefs.getBoolean(KEY_SETUP_COMPLETE, false)
        set(value) = prefs.edit().putBoolean(KEY_SETUP_COMPLETE, value).apply()

    var elderName: String
        get() = prefs.getString(KEY_ELDER_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ELDER_NAME, value.trim()).apply()

    var languageTag: String
        get() = prefs.getString(KEY_LANGUAGE_TAG, "hi") ?: "hi"
        set(value) = prefs.edit().putString(KEY_LANGUAGE_TAG, value).apply()

    var romanFirst: Boolean
        get() = prefs.getBoolean(KEY_ROMAN_FIRST, false)
        set(value) = prefs.edit().putBoolean(KEY_ROMAN_FIRST, value).apply()

    var largestText: Boolean
        get() = prefs.getBoolean(KEY_LARGEST_TEXT, false)
        set(value) = prefs.edit().putBoolean(KEY_LARGEST_TEXT, value).apply()

    var familyPin: String
        get() = prefs.getString(KEY_FAMILY_PIN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FAMILY_PIN, value).apply()

    var restrictedSettingsAck: Boolean
        get() = prefs.getBoolean(KEY_RESTRICTED_ACK, false)
        set(value) = prefs.edit().putBoolean(KEY_RESTRICTED_ACK, value).apply()

    var scamShieldEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCAM_SHIELD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SCAM_SHIELD_ENABLED, value).apply()

    var scamAlertsTriggered: Int
        get() = prefs.getInt(KEY_SCAM_ALERTS_TRIGGERED, 0)
        set(value) = prefs.edit().putInt(KEY_SCAM_ALERTS_TRIGGERED, value).apply()

    var lastScamAppName: String
        get() = prefs.getString(KEY_LAST_SCAM_APP, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_SCAM_APP, value).apply()

    // General Helper (beta): OFF by default; requires explicit family consent before enabling
    var generalHelperBetaEnabled: Boolean
        get() = prefs.getBoolean(KEY_GENERAL_HELPER_BETA, false)
        set(value) = prefs.edit().putBoolean(KEY_GENERAL_HELPER_BETA, value).apply()

    var generalHelperConsentAccepted: Boolean
        get() = prefs.getBoolean(KEY_GENERAL_HELPER_CONSENT, false)
        set(value) = prefs.edit().putBoolean(KEY_GENERAL_HELPER_CONSENT, value).apply()

    // Stored locally only for ACTION_DIAL "Call family" button. NEVER sent or logged.
    var familyPhoneNumber: String
        get() = prefs.getString(KEY_FAMILY_PHONE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FAMILY_PHONE, value.trim()).apply()

    fun dialableFamilyNumber(): String =
        familyPhoneNumber.filter { it.isDigit() || it == '+' }

    fun recordScamAlert(appName: String) {
        val next = scamAlertsTriggered + 1
        scamAlertsTriggered = next
        lastScamAppName = appName
        ScamShieldState.sync(next, appName)
    }

    fun clipFile(type: VoiceClipType): File {
        val dir = File(context.filesDir, "voice_clips").apply { mkdirs() }
        return File(dir, type.fileName)
    }

    fun hasRecordedClip(type: VoiceClipType): Boolean {
        val file = clipFile(type)
        return file.exists() && file.length() > 512L
    }

    init {
        AppLocaleState.setLanguage(languageTag)
        ScamShieldState.sync(scamAlertsTriggered, lastScamAppName)
    }

    fun applyLocale(tag: String) {
        languageTag = tag
        AppLocaleState.setLanguage(tag)
    }

    companion object {
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_ELDER_NAME = "elder_name"
        private const val KEY_LANGUAGE_TAG = "language_tag"
        private const val KEY_ROMAN_FIRST = "roman_first"
        private const val KEY_LARGEST_TEXT = "largest_text"
        private const val KEY_FAMILY_PIN = "family_pin"
        private const val KEY_RESTRICTED_ACK = "restricted_ack"
        private const val KEY_SCAM_SHIELD_ENABLED = "scam_shield_enabled"
        private const val KEY_SCAM_ALERTS_TRIGGERED = "scam_alerts_triggered"
        private const val KEY_LAST_SCAM_APP = "last_scam_app"
        private const val KEY_GENERAL_HELPER_BETA = "general_helper_beta_enabled"
        private const val KEY_GENERAL_HELPER_CONSENT = "general_helper_consent_accepted"
        private const val KEY_FAMILY_PHONE = "family_phone_number"
    }
}

