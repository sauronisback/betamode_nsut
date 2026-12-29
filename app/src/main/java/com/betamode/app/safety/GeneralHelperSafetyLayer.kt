package com.betamode.app.safety

import com.betamode.app.privacy.RawUiNode
import com.betamode.app.privacy.SensitivePackageGuard
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ScreenBlockReason {
    SENSITIVE_APP,
    PASSWORD_FIELD,
    OTP_CVV_PIN_PAYMENT_SCREEN,
}

@Serializable
data class SafeUiControl(
    val n: Int,
    val role: String, // "button", "tab", "switch", "icon"
    val label: String,
)

@Serializable
data class GeneralHelperPayload(
    val app: String,
    val controls: List<SafeUiControl>,
)

data class SafetyBuildResult(
    val isBlocked: Boolean,
    val blockedReason: ScreenBlockReason?,
    val payload: GeneralHelperPayload?,
    val exactJsonPayload: String,
    val indexByControlNumber: Map<Int, Int>,
    val droppedBanned: Int,
    val droppedUnsafeOrUnknown: Int,
    val droppedInputs: Int,
    val droppedNonInteractiveOrText: Int,
    val droppedDuplicatesOrCap: Int,
) {
    val totalDropped: Int
        get() = droppedBanned + droppedUnsafeOrUnknown + droppedInputs +
            droppedNonInteractiveOrText + droppedDuplicatesOrCap
}

/**
 * Isolated safety & privacy layer for General Helper (beta).
 * Does NOT modify or depend on OfflineFallbackEngine, StrictAllowlistRedactor rules,
 * or the 7 core workflows + YouTube bhajan. Zero network calls.
 */
object GeneralHelperSafetyLayer {
    const val MAX_CONTROLS = 30
    private const val MAX_LABEL_CHARS = 28
    private const val MAX_LABEL_WORDS = 3

    private val json = Json { encodeDefaults = true }

    private val extraBlockedPackageKeywords = listOf(
        "paytm", "phonepe", "gpay", "paisa", "bhim", "netbanking", "cred", "yono",
        "imobile", "mobikwik", "freecharge", "razorpay", "stripe", "paypal", "bharatpe",
        "sms", "mms", "messaging", "otp", "keepass", "lastpass", "dashlane", "1password",
        "bitwarden", "authenticator", "digilocker", "aadhaar", "uidai", "knox", "securefolder",
    )

    // Whole-screen refusal cues checked across ALL visible nodes (interactive + non-interactive, EN + HI)
    private val sensitiveScreenWordRegex = Regex(
        """\b(otp|cvv|cvc|pin|mpin|atm pin|upi pin|passcode|password|ifsc|cvv2|iban)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val sensitiveScreenPhrases = listOf(
        "one time password", "one-time password", "verification code", "security code",
        "enter otp", "enter pin", "enter password", "enter cvv", "card number", "expiry date",
        "valid thru", "debit card", "credit card", "net banking", "netbanking", "bank account",
        "account number", "transaction pin", "proceed to pay", "pay now", "make payment",
        "complete payment", "payment method", "upi id", "aadhaar", "pan number", "pan card",
        "ओटीपी", "सीवीवी", "पिन डालें", "पिन दर्ज", "यूपीआई पिन", "पासवर्ड", "कार्ड नंबर",
        "बैंक खाता", "खाता संख्या", "भुगतान करें", "पेमेंट करें", "आधार", "पैन कार्ड",
    )

    // Banned control labels / IDs (English + Hindi + Hinglish) — never offered to the model or user
    private val bannedActionWordRegex = Regex(
        """\b(pay|payment|payments|buy|purchase|order|checkout|delete|uninstall|install|allow|grant|permit|transfer|erase|wipe|subscribe|donate|withdraw|deposit|recharge)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val bannedActionPhrases = listOf(
        "send money", "place order", "add to cart", "buy now", "pay now", "factory reset",
        "give permission", "allow access", "delete all", "remove account", "clear data",
        "transfer money", "pay bill", "paise bhej", "paise bhejo", "paise bheje", "paisa bhej",
        "khareed", "kharid", "khareede", "hataye", "hatao", "mita", "mitaye", "anumati",
        "भुगतान", "पेमेंट", "पैसे भेजें", "पैसे भेजो", "पैसा भेजें", "रुपये भेजें", "ट्रांसफर",
        "खरीदें", "खरीद", "ऑर्डर", "कार्ट", "डिलीट", "हटाएँ", "हटाएं", "हटाओ",
        "मिटाएँ", "मिटाएं", "मिटाओ", "अनइंस्टॉल", "इंस्टॉल", "अलाउ", "अनुमति", "ग्रांट",
    )
    private val bannedResourceIdTokens = listOf(
        "delete", "uninstall", "install", "permission_allow", "grant", "allow_btn",
        "pay_btn", "pay_button", "buy_btn", "buy_button", "order_btn", "checkout",
        "send_money", "transfer_btn", "factory_reset",
    )

    private val unsafeCharsRegex = Regex("""[\d@₹$€£¥/:;\\?!=#%^&*_+<>{}|\[\]"'`]""")
    private val urlRegex = Regex("""https?://|www\.|\.com\b|\.in\b|\.org\b""", RegexOption.IGNORE_CASE)

    // Strict positive allowlist of short, non-personal UI button, tab, icon, and system setting labels.
    // If unsure whether a label is safe, it is dropped.
    private val safeShortUiLabels: Set<String> = setOf(
        // Common UI buttons, tabs, icons
        "search", "back", "navigate up", "close", "cancel", "done", "ok", "next", "previous",
        "more options", "more", "menu", "options", "settings", "home", "share", "save", "add",
        "create", "edit", "refresh", "retry", "clear", "reset", "help", "info", "about",
        "filter", "sort", "tabs", "new tab", "bookmarks", "history", "downloads", "open",
        "start", "stop", "pause", "resume", "play", "mute", "unmute", "volume", "brightness",
        "fullscreen", "exit", "skip", "yes", "no", "on", "off", "turn on", "turn off",
        "enabled", "disabled", "change", "select", "view", "details", "expand", "collapse",
        "up", "down", "today", "now", "all", "new", "voice", "voice search", "microphone",
        // Settings
        "connections", "wi-fi", "wifi", "bluetooth", "mobile networks", "flight mode",
        "airplane mode", "data usage", "hotspot", "tethering", "mobile hotspot", "sound",
        "vibration", "notifications", "display", "dark mode", "light mode", "dark", "light",
        "screen timeout", "font size", "wallpaper", "themes", "home screen", "lock screen",
        "security", "privacy", "location", "battery", "device care", "storage", "memory",
        "apps", "accessibility", "general management", "language", "software update",
        "about phone", "accounts", "backup", "google", "digital wellbeing", "advanced features",
        "sim manager", "nfc", "modes", "routines", "network", "internet", "connected devices",
        "device", "system", "safety", "emergency", "gestures", "shortcuts", "fonts", "zoom",
        // Clock
        "alarm", "alarms", "world clock", "stopwatch", "timer", "timers", "bedtime", "clock",
        "add alarm", "lap", "snooze", "dismiss", "repeat", "alert", "ringtone", "am", "pm",
        "add city", "start timer", "pause timer", "reset timer", "create alarm",
        // Google Maps (no "ATM", no addresses, no place names)
        "explore", "go", "you", "saved", "contribute", "directions", "navigate", "layers",
        "recenter", "traffic", "transit", "satellite", "terrain", "restaurants", "petrol",
        "gas", "hospitals", "pharmacies", "hotels", "groceries", "coffee", "parking",
        "search here", "route", "preview", "steps", "driving", "walking", "train", "bus",
        "swap", "start navigation", "map", "maps", "compass", "updates", "recents",
    )

    fun isBlockedPackage(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isBlank() || pkg == "com.betamode.app") return false
        if (SensitivePackageGuard.isBlockedPackage(pkg)) return true
        return extraBlockedPackageKeywords.any { pkg.contains(it) }
    }

    fun isSensitiveScreenContent(rawNodes: List<RawUiNode>): ScreenBlockReason? {
        for (n in rawNodes) {
            if (n.isPassword) return ScreenBlockReason.PASSWORD_FIELD
            val meta = "${n.text} ${n.contentDescription} ${n.hintText} ${n.descendantLabel}"
            if (meta.isBlank()) continue
            val lower = meta.lowercase()
            if (sensitiveScreenWordRegex.containsMatchIn(meta) ||
                sensitiveScreenPhrases.any { lower.contains(it) }
            ) {
                return ScreenBlockReason.OTP_CVV_PIN_PAYMENT_SCREEN
            }
        }
        return null
    }

    fun isBannedActionNode(node: RawUiNode): Boolean {
        val rid = node.resourceId.substringAfterLast('/').lowercase()
        if (bannedResourceIdTokens.any { rid.contains(it) }) return true
        return isBannedActionLabel("${node.text} ${node.contentDescription} ${node.descendantLabel}")
    }

    fun isBannedActionLabel(rawLabel: String): Boolean {
        val text = rawLabel.trim()
        if (text.isEmpty()) return false
        val lower = text.lowercase()
        return bannedActionWordRegex.containsMatchIn(text) ||
            bannedActionPhrases.any { lower.contains(it) }
    }

    /**
     * Validates a candidate label strictly: short button/tab/icon label only.
     * Returns normalized label if clearly safe, or null to drop it.
     */
    private fun sanitizeSafeControlLabel(raw: String): String? {
        val cleaned = raw
            .replace(", Button", "", ignoreCase = true)
            .replace(", Tab", "", ignoreCase = true)
            .replace(", Switch", "", ignoreCase = true)
            .replace(", selected", "", ignoreCase = true)
            .replace(", not selected", "", ignoreCase = true)
            .replace(", On", "", ignoreCase = true)
            .replace(", Off", "", ignoreCase = true)
            .trim()
        if (cleaned.length !in 2..MAX_LABEL_CHARS) return null
        if (isBannedActionLabel(cleaned)) return null
        if (unsafeCharsRegex.containsMatchIn(cleaned)) return null
        if (urlRegex.containsMatchIn(cleaned)) return null

        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > MAX_LABEL_WORDS) return null

        val lower = cleaned.lowercase()
        return if (lower in safeShortUiLabels) {
            cleaned.replaceFirstChar { it.uppercase() }
        } else {
            null
        }
    }

    private fun inferRole(node: RawUiNode): String {
        val cls = node.className.lowercase()
        val rid = node.resourceId.substringAfterLast('/').lowercase()
        return when {
            node.isCheckable || cls.contains("switch") || cls.contains("checkbox") -> "switch"
            rid.contains("tab") || cls.contains("tab") || node.contentDescription.contains(", Tab", ignoreCase = true) -> "tab"
            cls.contains("imagebutton") || cls.contains("imageview") || rid.contains("icon") -> "icon"
            else -> "button"
        }
    }

    fun buildSafePayload(
        appPackage: String,
        rawNodes: List<RawUiNode>,
    ): SafetyBuildResult {
        if (isBlockedPackage(appPackage)) {
            return blockedResult(appPackage, ScreenBlockReason.SENSITIVE_APP, rawNodes.size)
        }
        val contentBlock = isSensitiveScreenContent(rawNodes)
        if (contentBlock != null) {
            return blockedResult(appPackage, contentBlock, rawNodes.size)
        }

        val controls = mutableListOf<SafeUiControl>()
        val indexMap = mutableMapOf<Int, Int>()
        val seenKeys = mutableSetOf<String>()

        var droppedBanned = 0
        var droppedUnsafeOrUnknown = 0
        var droppedInputs = 0
        var droppedNonInteractiveOrText = 0
        var droppedDuplicatesOrCap = 0

        for (node in rawNodes) {
            if (node.isEditable) {
                droppedInputs++
                continue
            }
            val interactive = node.isClickable || node.isLongClickable || node.isCheckable
            if (!interactive) {
                if (node.text.isNotBlank() || node.contentDescription.isNotBlank() || node.descendantLabel.isNotBlank()) {
                    droppedNonInteractiveOrText++
                }
                continue
            }

            if (isBannedActionNode(node)) {
                droppedBanned++
                continue
            }

            // Pick the cleanest short label candidate; if none is strictly allowlisted, drop the control
            val candidates = listOf(node.contentDescription, node.text, node.descendantLabel)
                .filter { it.isNotBlank() }
            if (candidates.isEmpty()) {
                droppedUnsafeOrUnknown++
                continue
            }

            val safeLabel = candidates.firstNotNullOfOrNull { sanitizeSafeControlLabel(it) }
            if (safeLabel == null) {
                droppedUnsafeOrUnknown++
                continue
            }

            val role = inferRole(node)
            val dedupeKey = "$role:${safeLabel.lowercase()}"
            if (dedupeKey in seenKeys) {
                droppedDuplicatesOrCap++
                continue
            }
            if (controls.size >= MAX_CONTROLS) {
                droppedDuplicatesOrCap++
                continue
            }

            seenKeys.add(dedupeKey)
            val num = controls.size + 1
            controls.add(SafeUiControl(n = num, role = role, label = safeLabel))
            indexMap[num] = node.index
        }

        val payload = GeneralHelperPayload(
            app = appPackage,
            controls = controls,
        )
        val exactJson = json.encodeToString(payload)
        return SafetyBuildResult(
            isBlocked = false,
            blockedReason = null,
            payload = payload,
            exactJsonPayload = exactJson,
            indexByControlNumber = indexMap,
            droppedBanned = droppedBanned,
            droppedUnsafeOrUnknown = droppedUnsafeOrUnknown,
            droppedInputs = droppedInputs,
            droppedNonInteractiveOrText = droppedNonInteractiveOrText,
            droppedDuplicatesOrCap = droppedDuplicatesOrCap,
        )
    }

    private fun blockedResult(
        appPackage: String,
        reason: ScreenBlockReason,
        nodeCount: Int,
    ): SafetyBuildResult {
        return SafetyBuildResult(
            isBlocked = true,
            blockedReason = reason,
            payload = null,
            exactJsonPayload = "",
            indexByControlNumber = emptyMap(),
            droppedBanned = 0,
            droppedUnsafeOrUnknown = 0,
            droppedInputs = 0,
            droppedNonInteractiveOrText = nodeCount,
            droppedDuplicatesOrCap = 0,
        )
    }
}

