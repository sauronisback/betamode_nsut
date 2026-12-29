package com.betamode.app.privacy

import android.graphics.Rect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class RawUiNode(
    val index: Int,
    val className: String,
    val resourceId: String,
    val text: String,
    val contentDescription: String,
    val hintText: String = "",
    val isShowingHintText: Boolean = false,
    val isFocused: Boolean = false,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val isPassword: Boolean,
    val bounds: List<Int>, // [left, top, right, bottom]
    val isCheckable: Boolean = false,
    val isChecked: Boolean = false,
    val descendantLabel: String = "",
    val isLongClickable: Boolean = false,
) {
    fun toRect(): Rect = Rect(bounds[0], bounds[1], bounds[2], bounds[3])
}

@Serializable
data class ScrubbedUiNode(
    val i: Int,
    val id: String,
    val role: String,
    val label: String,
    val isEmpty: Boolean? = null,
)

@Serializable
data class ScrubbedPayload(
    val goal_intent: String,
    val target_token: String?,
    val app: String,
    val step_hint: String,
    val nodes: List<ScrubbedUiNode>,
)

data class PrivacyAuditSnapshot(
    val isIllustrative: Boolean,
    val appPackage: String,
    val sentSummaryItems: List<String>,
    val sentJsonPreview: String,
    val droppedNonInteractiveTexts: Int,
    val droppedContactNames: Int,
    val droppedPhoneNumbers: Int,
    val droppedTypedFields: Int,
    val droppedRedactedLabels: Int,
) {
    val totalSent: Int get() = sentSummaryItems.size
    val totalDropped: Int
        get() = droppedNonInteractiveTexts + droppedContactNames + droppedPhoneNumbers +
            droppedTypedFields + droppedRedactedLabels

    companion object {
        fun illustrative(): PrivacyAuditSnapshot = PrivacyAuditSnapshot(
            isIllustrative = true,
            appPackage = "com.whatsapp",
            sentSummaryItems = listOf(
                "Task: send a photo",
                "Button: \"Attach\"",
                "Button: \"Gallery\"",
            ),
            sentJsonPreview = """{"goal_intent":"send_photo","target_token":"[TARGET_MATCH]","app":"com.whatsapp","nodes":[{"i":0,"id":"menuitem_search","role":"button","label":"Search"},{"i":3,"id":"contact_row","role":"row","label":"[TARGET_MATCH]"},{"i":9,"id":"send_attach","role":"button","label":"Attach"}]}""",
            droppedNonInteractiveTexts = 2,
            droppedContactNames = 1,
            droppedPhoneNumbers = 1,
            droppedTypedFields = 1,
            droppedRedactedLabels = 0,
        )
    }
}

object PrivacyAuditStore {
    private val _snapshot = MutableStateFlow(PrivacyAuditSnapshot.illustrative())
    val snapshot: StateFlow<PrivacyAuditSnapshot> = _snapshot.asStateFlow()

    fun recordLiveAudit(snapshot: PrivacyAuditSnapshot) {
        _snapshot.value = snapshot.copy(isIllustrative = false)
    }

    fun resetToIllustrative() {
        _snapshot.value = PrivacyAuditSnapshot.illustrative()
    }
}

object SensitivePackageGuard {
    private val exactBlockedPackages = setOf(
        // UPI & Payment Apps
        "com.phonepe.app",
        "net.one97.paytm",
        "com.google.android.apps.nbu.paisa.user",
        "in.org.npci.upiapp",
        "com.dreamplug.androidapp", // CRED
        "com.amazon.mShop.android.shopping",
        "com.mobikwik_new",
        "com.freecharge.android",
        // SMS & OTP Apps
        "com.samsung.android.messaging",
        "com.google.android.apps.messaging",
        "com.android.mms",
        // Password Managers & Auth
        "com.samsung.android.samsungpass",
        "com.x8bit.bitwarden",
        "com.agilebits.onepassword",
        "com.google.android.apps.authenticator2",
    )

    private val blockedKeywords = listOf(
        "bank", "upi", "pay", "wallet", "passwd", "password", "authenticator", "sbi", "hdfc", "icici", "axis", "kotak",
    )

    fun isBlockedPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        if (pkg in exactBlockedPackages) return true
        // Never treat Beta Mode or WhatsApp or Contacts as banking
        if (pkg == "com.betamode.app" || pkg.startsWith("com.whatsapp") || pkg.contains("contacts")) {
            return false
        }
        return blockedKeywords.any { pkg.contains(it) }
    }
}

object RemoteAccessGuard {
    private val exactPackages = mapOf(
        "com.anydesk.anydeskandroid" to "AnyDesk",
        "com.anydesk.adcontrol.ad1" to "AnyDesk Control",
        "com.teamviewer.teamviewer.market.mobile" to "TeamViewer",
        "com.teamviewer.quicksupport.market" to "TeamViewer QuickSupport",
        "com.teamviewer.host.market" to "TeamViewer Host",
        "com.carriez.flutter_hbb" to "RustDesk",
        "com.sand.airdroid" to "AirDroid",
        "com.sand.airmirror" to "AirMirror",
        "com.zoho.assist.agent" to "Zoho Assist",
        "com.hoptodesk.app" to "HopToDesk",
        "com.aweray.awesun" to "AweSun",
        "com.awesun.control" to "AweSun",
        "com.splashtop.sos" to "Splashtop SOS",
        "com.splashtop.remote.pad.v2" to "Splashtop",
    )

    private val keywordLabels = listOf(
        "anydesk" to "AnyDesk",
        "teamviewer" to "TeamViewer",
        "quicksupport" to "QuickSupport",
        "rustdesk" to "RustDesk",
        "hoptodesk" to "HopToDesk",
        "airmirror" to "AirMirror",
        "airdroid" to "AirDroid",
        "zoho.assist" to "Zoho Assist",
        "splashtop.sos" to "Splashtop SOS",
        "awesun" to "AweSun",
    )

    fun identifyApp(packageName: String): String? {
        val pkg = packageName.trim().lowercase()
        if (pkg.isBlank() || pkg == "com.betamode.app") return null
        exactPackages[pkg]?.let { return it }
        if (pkg.startsWith("com.whatsapp") || pkg.contains("contacts") || pkg.contains("launcher") || pkg == "com.android.systemui") {
            return null
        }
        return keywordLabels.firstOrNull { (kw, _) -> pkg.contains(kw) }?.second
    }
}

object TargetMatcher {
    fun matches(candidateText: String, localTarget: String?): Boolean {
        val target = localTarget?.trim()?.lowercase().orEmpty()
        if (target.length < 2) return false
        val cleanCandidate = candidateText.trim().lowercase()
        if (cleanCandidate.isEmpty()) return false
        if (cleanCandidate.contains(target)) return true

        val latinTarget = transliterateDevanagari(target)
        val latinCandidate = transliterateDevanagari(cleanCandidate)
        if (latinTarget.length >= 2 && latinCandidate.contains(latinTarget)) return true

        // Compare consonant-skeleton tokens so Hindi ASR ("तन्नू", "राहुल", "पापा") matches English contacts ("Tannu", "Rahul", "Papa")
        val targetTokens = latinTarget.split(Regex("\\s+")).filter { it.length >= 2 }
        val candidateWords = latinCandidate
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

        for (tTok in targetTokens) {
            val tSkel = consonantSkeleton(tTok)
            for (cWord in candidateWords) {
                if (cWord.contains(tTok) || tTok.contains(cWord)) return true
                val cSkel = consonantSkeleton(cWord)
                if (tSkel.length >= 2 && cSkel == tSkel) return true
                if (tSkel.length >= 3 && (cSkel.startsWith(tSkel) || tSkel.startsWith(cSkel))) return true
            }
        }
        return false
    }

    private fun consonantSkeleton(word: String): String {
        val collapsed = word
            .replace("ph", "f")
            .replace("bh", "b")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace("chh", "c")
            .replace("ch", "c")
            .replace("jh", "j")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("sh", "s")
            .replace("v", "w")
            .replace(Regex("(.)\\1+"), "$1")
        return collapsed.filterIndexed { idx, ch -> idx == 0 || ch !in "aeiouy" }
    }

    private fun transliterateDevanagari(input: String): String {
        if (input.none { it in '\u0900'..'\u097F' }) return input
        val map = mapOf(
            "अ" to "a", "आ" to "aa", "इ" to "i", "ई" to "ee", "उ" to "u", "ऊ" to "oo",
            "ए" to "e", "ऐ" to "ai", "ओ" to "o", "औ" to "au",
            "क" to "k", "ख" to "kh", "ग" to "g", "घ" to "gh",
            "च" to "ch", "छ" to "chh", "ज" to "j", "झ" to "jh",
            "ट" to "t", "ठ" to "th", "ड" to "d", "ढ" to "dh", "ण" to "n",
            "त" to "t", "थ" to "th", "द" to "d", "ध" to "dh", "न" to "n",
            "प" to "p", "फ" to "ph", "ब" to "b", "भ" to "bh", "म" to "m",
            "य" to "y", "र" to "r", "ल" to "l", "व" to "v",
            "श" to "sh", "ष" to "sh", "स" to "s", "ह" to "h",
            "ा" to "a", "ि" to "i", "ी" to "i", "ु" to "u", "ू" to "u",
            "े" to "e", "ै" to "ai", "ो" to "o", "ौ" to "au",
            "ं" to "n", "ँ" to "n", "्" to "",
            "क़" to "k", "ख़" to "kh", "ग़" to "g", "ज़" to "z", "फ़" to "f",
            "\u0958" to "k", "\u0959" to "kh", "\u095A" to "g", "\u095B" to "z", "\u095E" to "f",
        )
        val out = StringBuilder(input.length * 2)
        var i = 0
        while (i < input.length) {
            if (i + 2 <= input.length) {
                val two = input.substring(i, i + 2)
                val m2 = map[two]
                if (m2 != null) {
                    out.append(m2)
                    i += 2
                    continue
                }
            }
            val one = input.substring(i, i + 1)
            out.append(map[one] ?: one)
            i += 1
        }
        return out.toString()
    }
}

object StrictAllowlistRedactor {

    private val safeUiVocabulary = setOf(
        "search", "search contacts", "ask meta ai or search", "attach", "gallery", "photos", "albums", "recent",
        "recents", "all", "whatsapp images", "send", "send message", "send voice message", "camera", "document",
        "audio", "location", "contact", "poll", "back", "navigate up", "more options", "new chat",
        "create contact", "add", "add contact", "save", "cancel", "done", "ok", "allow", "next",
        "first name", "last name", "name", "phone", "mobile", "home", "work", "email", "select a photo",
        "add a caption", "type a message", "message", "chat", "chats", "calls", "updates", "communities",
        "contacts", "keypad", "hd", "crop", "edit", "caption", "video call", "voice call", "audio call",
        "call", "video", "start", "while using the app", "only this time", "close",
        "start video call", "start voice call", "voice message", "voice note", "record", "pause",
        "resume", "stop", "delete", "discard", "clear", "clear search field", "sim 1", "sim 2",
        "favourites", "favorites", "dial", "speaker", "mute", "no results", "no contacts",
    )

    private val phoneRegex = Regex("""(\+?\d[\d\s\-]{6,14}\d)""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val urlRegex = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    private val longDigitsRegex = Regex("""\d{5,}""")

    fun scrub(
        goalIntent: String,
        localTarget: String?,
        appPackage: String,
        stepHint: String,
        rawNodes: List<RawUiNode>,
    ): Pair<ScrubbedPayload, PrivacyAuditSnapshot> {
        var droppedNonInteractive = 0
        var droppedContacts = 0
        var droppedNumbers = 0
        var droppedTyped = 0
        var droppedLabels = 0

        val scrubbedNodes = mutableListOf<ScrubbedUiNode>()
        val summaryItems = mutableListOf("Task: ${goalIntent.replace('_', ' ')}")

        for (node in rawNodes) {
            if (node.isPassword) {
                droppedTyped++
                continue
            }

            val interactive = node.isClickable || node.isEditable || node.isScrollable || node.isCheckable
            if (!interactive) {
                if (node.text.isNotBlank() || node.contentDescription.isNotBlank()) {
                    droppedNonInteractive++
                    if (phoneRegex.containsMatchIn(node.text)) droppedNumbers++
                }
                continue
            }

            val shortId = node.resourceId.substringAfterLast('/').ifBlank {
                node.className.substringAfterLast('.').lowercase()
            }

            val isContactRowId = shortId.contains("row") ||
                shortId.contains("conversation") ||
                shortId.contains("contact_list_item") ||
                shortId.contains("contact_selector") ||
                shortId.contains("contact_photo") ||
                (shortId.contains("contact") &&
                    !shortId.contains("create") &&
                    !shortId.contains("add") &&
                    !shortId.contains("menu_") &&
                    !shortId.contains("search") &&
                    !shortId.contains("tab") &&
                    !shortId.contains("info") &&
                    !shortId.contains("edit") &&
                    !shortId.contains("delete") &&
                    !shortId.contains("call"))

            val role = when {
                node.isEditable -> "input"
                isContactRowId -> "row"
                node.isScrollable && !node.isClickable -> "scroll"
                else -> "button"
            }

            if (node.isEditable) {
                val isEmpty = node.text.isBlank() || node.isShowingHintText
                if (!isEmpty) droppedTyped++
                val safeInputLabel = allowlistLabel(node.hintText)
                    ?: allowlistLabel(node.contentDescription)
                    ?: allowlistLabel(if (node.isShowingHintText) node.text else "")
                    ?: if (shortId.contains("name")) "Name"
                    else if (shortId.contains("phone") || shortId.contains("number")) "Phone"
                    else if (shortId.contains("search")) "Search"
                    else if (shortId.contains("entry") || shortId.contains("message")) "Message"
                    else "[INPUT_FIELD]"

                scrubbedNodes.add(
                    ScrubbedUiNode(
                        i = node.index,
                        id = shortId,
                        role = "input",
                        label = safeInputLabel,
                        isEmpty = isEmpty,
                    )
                )
                continue
            }

            val combined = "${node.text} ${node.contentDescription} ${node.hintText} ${node.descendantLabel}".trim()
            val hasSensitivePii = phoneRegex.containsMatchIn(combined) ||
                emailRegex.containsMatchIn(combined) ||
                urlRegex.containsMatchIn(combined) ||
                longDigitsRegex.containsMatchIn(combined)
            if (hasSensitivePii) {
                droppedNumbers++
            }

            if (goalIntent == "save_contact" && appPackage.contains("contacts") && !node.isEditable) {
                val cLower = combined.lowercase()
                if (cLower == "phone" || cLower == "mobile" || cLower.contains("फ़ोन")) {
                    scrubbedNodes.add(
                        ScrubbedUiNode(
                            i = node.index,
                            id = shortId,
                            role = "input",
                            label = "Phone",
                            isEmpty = true,
                        )
                    )
                    continue
                }
            }

            val isPhotoGridItem = (appPackage.contains("providers.media") ||
                appPackage.contains("gallery3d") ||
                appPackage.contains("apps.photos") ||
                shortId.contains("thumb") ||
                shortId.contains("photo") ||
                shortId.contains("image") ||
                node.contentDescription.contains("photo taken", ignoreCase = true)) &&
                node.bounds.size == 4 &&
                (node.bounds[2] - node.bounds[0]) > 120 &&
                (node.bounds[3] - node.bounds[1]) > 120

            val finalLabel = when {
                TargetMatcher.matches(combined, localTarget) -> {
                    "[TARGET_MATCH]"
                }
                role == "row" && combined.isNotBlank() -> {
                    droppedContacts++
                    "[OTHER_CONTACT]"
                }
                isPhotoGridItem -> {
                    "[PHOTO_ITEM]"
                }
                hasSensitivePii -> {
                    droppedLabels++
                    "[TEXT_REDACTED]"
                }
                else -> {
                    val allowed = allowlistLabel(node.contentDescription)
                        ?: allowlistLabel(node.text)
                        ?: allowlistLabel(node.descendantLabel)
                    if (allowed != null) {
                        if (summaryItems.size < 6) summaryItems.add("Button: \"$allowed\"")
                        allowed
                    } else {
                        if (combined.isNotBlank()) droppedLabels++
                        "[TEXT_REDACTED]"
                    }
                }
            }

            scrubbedNodes.add(
                ScrubbedUiNode(
                    i = node.index,
                    id = shortId,
                    role = role,
                    label = finalLabel,
                )
            )
        }

        val payload = ScrubbedPayload(
            goal_intent = goalIntent,
            target_token = if (localTarget.isNullOrBlank()) null else "[TARGET_MATCH]",
            app = appPackage,
            step_hint = stepHint,
            nodes = scrubbedNodes.take(35),
        )

        val previewJson = buildString {
            append("{\"goal_intent\":\"${payload.goal_intent}\",\"app\":\"${payload.app}\",\"nodes\":[")
            payload.nodes.take(6).forEachIndexed { idx, n ->
                if (idx > 0) append(",")
                append("{\"i\":${n.i},\"id\":\"${n.id}\",\"role\":\"${n.role}\",\"label\":\"${n.label}\"}")
            }
            if (payload.nodes.size > 6) append(",...")
            append("]}")
        }

        val audit = PrivacyAuditSnapshot(
            isIllustrative = false,
            appPackage = appPackage,
            sentSummaryItems = summaryItems,
            sentJsonPreview = previewJson,
            droppedNonInteractiveTexts = droppedNonInteractive,
            droppedContactNames = droppedContacts,
            droppedPhoneNumbers = droppedNumbers,
            droppedTypedFields = droppedTyped,
            droppedRedactedLabels = droppedLabels,
        )
        return payload to audit
    }

    private fun allowlistLabel(raw: String): String? {
        val cleaned = raw.trim().replace("…", "").replace("...", "")
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase()
        return safeUiVocabulary.firstOrNull { vocab ->
            lower == vocab || (vocab.length >= 4 && lower.startsWith(vocab))
        }?.replaceFirstChar { it.uppercase() }
    }
}

