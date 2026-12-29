package com.betamode.app.ai

import android.util.Log
import com.betamode.app.BuildConfig
import com.betamode.app.guide.YouTubeBhajanGuide
import com.betamode.app.privacy.RawUiNode
import com.betamode.app.privacy.ScrubbedPayload
import com.betamode.app.privacy.TargetMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

@Serializable
data class GuideDecision(
    val target_index: Int = -1,
    val action: String = "tap", // "tap", "type_hint", "scroll_up", "done", "wrong_screen", "wait_transition"
    val instruction_key: String = "tap_here",
    val done: Boolean = false,
)

@Serializable
private data class GroqMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class GroqResponseFormat(
    val type: String = "json_object",
)

@Serializable
private data class GroqRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Double = 0.0,
    val max_tokens: Int = 260,
    val reasoning_effort: String? = null,
    val response_format: GroqResponseFormat = GroqResponseFormat(),
)

@Serializable
private data class GroqChoice(
    val message: GroqMessage,
)

@Serializable
private data class GroqResponse(
    val choices: List<GroqChoice> = emptyList(),
)

object LocalQueryParser {
    data class ParsedQuery(
        val goalIntent: String,
        val targetAppPackage: String,
        val localTargetName: String?,
        val localContactNumber: String?,
        val isSupported: Boolean,
    )

    private val stopwords = setOf(
        "mujhe", "mjhe", "me", "main", "ko", "ka", "ki", "ke", "pe", "par", "se", "mein",
        "photo", "pic", "picture", "image", "tasveer", "whatsapp", "watsapp", "number", "nambar", "no",
        "phone", "fone", "contact", "contacts", "save", "jodo", "jodna", "karna", "karo", "karni", "karein",
        "bhejna", "bhejni", "bhejo", "send", "hai", "hain", "please", "plz", "naam", "name",
        "bhai", "ji", "mera", "meri", "mere", "naya", "nayi", "naye", "new", "add", "to", "on", "a", "the",
        "bar", "par", "kar", "banao", "banana", "dalo", "dalna", "likho", "rakhna",
        "call", "kal", "koll", "video", "vidio", "vdo", "audio", "voice", "pr", "par",
        "lagao", "lagana", "lagane", "laga", "lagaao", "lagani", "mila", "milao", "milana", "milani", "milane", "baat", "kijiye",
        "message", "msg", "massage", "text", "txt", "sandesh", "likhna", "likhkar", "likh", "type",
        "note", "record", "recording", "karke", "bolkar", "bol", "awaaz", "awaz", "avaj",
        "normal", "sim", "dialer", "keypad", "dial", "search", "khoj", "khojo", "khojkar", "dhundho", "find",
        "wala", "wali", "wale", "sirf", "app", "mein", "karna", "karne", "chahiye",
        // Devanagari fillers & common Hindi ASR variants
        "फ़ोटो", "फोटो", "तस्वीर", "भेजना", "भेजनी", "भेजो", "भेजें", "भेज", "नंबर", "नम्बर", "बर", "पर", "सेव",
        "करो", "करना", "करनी", "करने", "करें", "कीजिए", "है", "हैं", "को", "का", "की", "के", "में", "से", "मुझे",
        "मेरा", "मेरी", "मेरे", "नया", "नई", "नये", "नाम", "जोड़ना", "जोड़ो", "जोड़ें",
        "बनाओ", "बनाना", "डालो", "डालना", "लिखो", "लिखना", "लिखकर", "लिख", "फ़ोन", "फोन", "व्हाट्सएप", "व्हाट्सऐप", "व्हाट्सएप्प", "वॉट्सऐप", "वाट्सऐप",
        "संपर्क", "वीडियो", "विडिओ", "ऑडियो", "आवाज़", "आवाज", "कॉल", "काल", "लगाओ", "लगाना", "लगाने", "लगानी", "लगाएं", "लगाएँ",
        "मिलाओ", "मिलाना", "मिलानी", "मिलाने", "बात", "जी", "प्लीज", "जरा", "अभी",
        "मैसेज", "मेसेज", "संदेश", "टेक्स्ट", "टाइप", "वॉइस", "वॉयस", "वायस", "नोट",
        "रिकॉर्ड", "रिकार्ड", "करके", "बोलकर", "बोल", "वाला", "वाली", "वाले",
        "सामान्य", "नॉर्मल", "सिम", "डायलर", "खोजकर", "खोजो", "खोज", "ढूंढकर", "ढूंढो", "सर्च", "चाहिए",
    )

    private val numberRegex = Regex("""(\+?\d[\d\s\-]{5,14}\d)""")

    fun parse(rawQuery: String): ParsedQuery {
        val text = rawQuery.trim()
        val lower = text.lowercase()

        val hasPhotoSignal = listOf("photo", "pic", "picture", "image", "tasveer", "फोटो", "फ़ोटो", "तस्वीर").any {
            lower.contains(it)
        }
        val hasVideoSignal = listOf("video", "vidio", "vdo", "वीडियो", "विडिओ").any { lower.contains(it) }
        val hasCallAction = listOf(
            "call", "kal", "baat", "lagao", "lagana", "lagane", "lagani", "milao", "milana", "milani", "milane", "dial",
            "कॉल", "काल", "लगाओ", "लगाना", "लगाने", "लगानी", "लगाएं", "लगाएँ", "मिलाओ", "मिलाना", "मिलानी", "मिलाने", "बात",
        ).any { lower.contains(it) }
        val hasSaveSignal = listOf(
            "save", "add", "jodo", "jodna", "naya", "nayi", "naye", "new number", "number save",
            "सेव", "जोड़", "नया नंबर", "नयी नंबर",
        ).any { lower.contains(it) } || (
            listOf("number", "nambar", "नंबर", "नम्बर").any { lower.contains(it) } &&
                !hasCallAction && !listOf("message", "msg", "मैसेज", "मेसेज", "संदेश", "voice", "audio", "वॉइस").any { lower.contains(it) }
            )
        val hasPhoneVoiceSignal = listOf("phone", "fone", "audio", "voice", "फ़ोन", "फोन", "ऑडियो").any {
            lower.contains(it)
        }
        val hasWhatsAppWord = listOf("whatsapp", "watsapp", "व्हाट्सएप", "व्हाट्सऐप", "व्हाट्सएप्प", "वॉट्सऐप", "वाट्सऐप").any {
            lower.contains(it)
        }
        val hasContactsWord = listOf("contacts", "contact", "संपर्क", "कॉन्टैक्ट", "कॉन्टैक्ट्स").any {
            lower.contains(it)
        }
        val hasNormalOrSimOrDialerWord = listOf(
            "normal call", "sim call", "sim se", "dialer", "keypad", "phone app", "search karke",
            "सामान्य कॉल", "नॉर्मल कॉल", "सिम कॉल", "सिम से", "डायलर", "खोजकर", "सर्च करके", "ढूंढकर",
        ).any { lower.contains(it) }
        val hasMessageWord = listOf(
            "message", "msg", "massage", "text", "txt", "sandesh", "मैसेज", "मेसेज", "संदेश", "टेक्स्ट",
        ).any { lower.contains(it) }
        val hasWriteWord = listOf("likhkar", "likh kar", "likhna", "likho", "लिखकर", "लिखना", "लिखो").any {
            lower.contains(it)
        }
        val hasVoiceNoteWord = listOf(
            "voice note", "voice message", "voice msg", "audio message", "audio note",
            "record", "recording", "bolkar", "bol kar", "awaaz", "awaz", "avaj",
            "वॉइस मैसेज", "वॉयस मैसेज", "वायस मैसेज", "वॉइस नोट", "ऑडियो मैसेज",
            "रिकॉर्ड", "रिकार्ड", "बोलकर", "आवाज़", "आवाज",
        ).any { lower.contains(it) }
        val hasSendWord = listOf("bhej", "send", "भेज").any { lower.contains(it) }
        val hasNonCallMediaVerb = listOf("youtube", "gaana", "song", "reel", "bhej", "send", "भेज").any {
            lower.contains(it)
        }
        val hasExcludedExternalApp = listOf("youtube", "camera", "gallery", "gmail", "email", "mail", "facebook", "instagram", "कैमरा", "गैलरी", "जीमेल", "यूट्यूब").any {
            lower.contains(it)
        }

        val isVoiceMsgIntent = !hasPhotoSignal && !hasSaveSignal && !hasVideoSignal && !hasExcludedExternalApp && (
            hasVoiceNoteWord && (!hasCallAction || lower.contains("record") || lower.contains("रिकॉर्ड") || lower.contains("रिकार्ड") || lower.contains("note") || lower.contains("नोट") || hasMessageWord || hasSendWord)
            )
        val isVideoCallIntent = !hasPhotoSignal && !isVoiceMsgIntent && (
            hasVideoSignal && (hasCallAction || (!hasSaveSignal && !hasNonCallMediaVerb))
            )
        val isVoiceCallIntent = !hasPhotoSignal && !isVoiceMsgIntent && !isVideoCallIntent &&
            !hasSaveSignal && !hasMessageWord && !hasExcludedExternalApp && hasWhatsAppWord && (
                hasCallAction || (hasPhoneVoiceSignal && !hasNonCallMediaVerb && !hasWriteWord)
                )
        val isCallContactIntent = !hasPhotoSignal && !isVoiceMsgIntent && !isVideoCallIntent &&
            !isVoiceCallIntent && !hasSaveSignal && !hasWhatsAppWord && !hasMessageWord && !hasExcludedExternalApp && (
                hasCallAction ||
                    (hasContactsWord && (hasPhoneVoiceSignal || !hasSendWord)) ||
                    (hasNormalOrSimOrDialerWord && (hasPhoneVoiceSignal || lower.contains("dialer") || lower.contains("डायलर") || lower.contains("sim"))) ||
                    (hasPhoneVoiceSignal && !hasNonCallMediaVerb && !hasWriteWord)
                )
        val isSaveContactIntent = !isVoiceMsgIntent && !isVideoCallIntent && !isCallContactIntent &&
            !isVoiceCallIntent && hasSaveSignal
        val isPaymentQuery = !hasPhotoSignal && !isVoiceMsgIntent && !isVideoCallIntent &&
            !isCallContactIntent && !isVoiceCallIntent && !isSaveContactIntent && !hasWhatsAppWord && listOf(
                "phonepe", "paytm", "gpay", "google pay", "upi", "payment", "paise bhej", "money transfer",
                "bhim", "पेमेंट", "पैसे भेज", "फोनपे", "पेटीएम", "यूपीआई",
            ).any { lower.contains(it) }
        val isMessageIntent = !hasPhotoSignal && !isVoiceMsgIntent && !isVideoCallIntent &&
            !isCallContactIntent && !isVoiceCallIntent && !isSaveContactIntent && !isPaymentQuery &&
            !hasExcludedExternalApp && (hasMessageWord || hasWriteWord)
        val isPhotoIntent = !isVoiceMsgIntent && !isVideoCallIntent && !isCallContactIntent &&
            !isVoiceCallIntent && !isSaveContactIntent && !isPaymentQuery && !isMessageIntent &&
            !hasExcludedExternalApp && (hasPhotoSignal || hasWhatsAppWord || hasSendWord)

        val extractedPhone = numberRegex.find(text)?.value?.trim()
        val withoutNumbers = numberRegex.replace(lower, " ")
        val nameTokens = withoutNumbers
            .replace(Regex("[^\\p{L}\\p{M}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopwords }

        val targetName = nameTokens.joinToString(" ").trim().takeIf { it.isNotBlank() }
            ?.split(" ")
            ?.joinToString(" ") { word -> word.replaceFirstChar { c -> c.uppercase() } }

        return when {
            isVoiceMsgIntent -> ParsedQuery(
                goalIntent = "whatsapp_voice_msg",
                targetAppPackage = "com.whatsapp",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            isVideoCallIntent -> ParsedQuery(
                goalIntent = "whatsapp_video_call",
                targetAppPackage = "com.whatsapp",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            isCallContactIntent -> ParsedQuery(
                goalIntent = "call_contact",
                targetAppPackage = "CONTACTS",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            isVoiceCallIntent -> ParsedQuery(
                goalIntent = "whatsapp_voice_call",
                targetAppPackage = "com.whatsapp",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            isSaveContactIntent -> ParsedQuery(
                goalIntent = "save_contact",
                targetAppPackage = "CONTACTS",
                localTargetName = targetName,
                localContactNumber = extractedPhone,
                isSupported = true,
            )
            isPaymentQuery -> ParsedQuery(
                goalIntent = "practice_payment",
                targetAppPackage = "PRACTICE",
                localTargetName = null,
                localContactNumber = null,
                isSupported = true,
            )
            isMessageIntent -> ParsedQuery(
                goalIntent = "whatsapp_message",
                targetAppPackage = "com.whatsapp",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            isPhotoIntent -> ParsedQuery(
                goalIntent = "send_photo",
                targetAppPackage = "com.whatsapp",
                localTargetName = targetName,
                localContactNumber = null,
                isSupported = true,
            )
            else -> YouTubeBhajanGuide.parseQuery(text) ?: ParsedQuery(
                goalIntent = "unsupported",
                targetAppPackage = "",
                localTargetName = null,
                localContactNumber = null,
                isSupported = false,
            )
        }
    }
}

class GroqNavigatorClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .callTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    suspend fun decideNextStep(
        payload: ScrubbedPayload,
        suppressedIndices: Set<Int>,
    ): GuideDecision? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) return@withContext null

        val systemPrompt = """
            Android accessibility UI navigator for Indian seniors. Pick ONE best node `i` from `nodes` for `goal_intent`.
            Never choose any index in suppressed_indices. Never return done=true when target_index>=0.
            WhatsApp contact navigation (send_photo, whatsapp_message, whatsapp_voice_msg, whatsapp_video_call, whatsapp_voice_call):
              - If on Updates/Calls/Communities tab, pick Chats ("tap_chats_tab").
              - If [TARGET_MATCH] row visible and not suppressed, pick it ("tap_name").
              - Else if empty Search input visible, pick it ("type_search"); else if Search bar/button visible and not suppressed, pick it ("tap_search"); else pick a chat row ("pick_contact_or_search").
            send_photo: inside chat pick Attach ("tap_attach"); in sheet pick Gallery ("pick_gallery"); in gallery pick [PHOTO_ITEM] ("pick_photo") or Add/Done ("confirm_photo") when step_hint=="photo_picked"; on photo preview pick Send ("send_photo").
            whatsapp_message: inside chat, if Message input isEmpty==true pick it ("type_message"); else pick chat Send button ("send_message"). NEVER pick search_meta_ai_input_send_button, Video call, Voice call, or Voice message!
            whatsapp_voice_msg: if recording/draft Send visible pick it ("send_voice_msg"); if Pause/Stop visible without Send pick it ("stop_voice_record"); else pick Voice message mic button ("record_voice_msg"). NEVER pick Video call, Voice call, or Attach!
            whatsapp_video_call / whatsapp_voice_call: inside chat pick Video call ("tap_video_call") or Voice/Audio call ("tap_voice_call") — NEVER pick Voice message! On call dialog pick Call ("confirm_call").
            save_contact: on list pick Create/Add ("add_contact"); on edit screen if Name isEmpty==true pick Name ("type_name"); else if Phone isEmpty==true pick Phone ("type_number"); else pick Save ("save_contact").
            call_contact: on Contacts list/search NEVER pick Create contact! Pick [TARGET_MATCH] row ("tap_name"), else Search input ("type_search") or Search button ("tap_search"); on Contact details pick Call button ("tap_phone_call") — never Edit/Delete/Video call; on SIM dialog pick SIM 1 ("select_sim").
            Permission dialog: pick "While using the app"/"Allow" ("allow_permission").
            Return ONLY JSON: {"target_index":int,"action":"tap"|"type_hint"|"scroll_up"|"done"|"wrong_screen","instruction_key":string,"done":bool}
        """.trimIndent()

        val userContent = buildString {
            append("suppressed_indices=").append(suppressedIndices.toList()).append("\n")
            append(json.encodeToString(payload))
        }

        val messages = listOf(
            GroqMessage("system", systemPrompt),
            GroqMessage("user", userContent),
        )

        val primaryResult = executeGroqCall(
            model = BuildConfig.GROQ_MODEL,
            messages = messages,
            apiKey = apiKey,
            payload = payload,
            suppressedIndices = suppressedIndices,
            reasoningEffort = null,
        )
        if (primaryResult.decision != null) return@withContext primaryResult.decision

        if (primaryResult.shouldFailover) {
            val fallbackModel = if (BuildConfig.GROQ_MODEL == "openai/gpt-oss-20b") {
                "openai/gpt-oss-120b"
            } else {
                "openai/gpt-oss-20b"
            }
            val backupResult = executeGroqCall(
                model = fallbackModel,
                messages = messages,
                apiKey = apiKey,
                payload = payload,
                suppressedIndices = suppressedIndices,
                reasoningEffort = "low",
            )
            return@withContext backupResult.decision
        }
        return@withContext null
    }

    private data class CallResult(
        val decision: GuideDecision? = null,
        val shouldFailover: Boolean = false,
    )

    private suspend fun executeGroqCall(
        model: String,
        messages: List<GroqMessage>,
        apiKey: String,
        payload: ScrubbedPayload,
        suppressedIndices: Set<Int>,
        reasoningEffort: String?,
    ): CallResult {
        val reqBody = json.encodeToString(
            GroqRequest(
                model = model,
                messages = messages,
                max_tokens = 260,
                reasoning_effort = reasoningEffort,
            )
        ).toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(reqBody)
            .build()

        val startedNs = System.nanoTime()
        Log.d(
            "BetaModeGroq",
            "Request model=$model goal=${payload.goal_intent} app=${payload.app} nodes=${payload.nodes.size}",
        )

        return suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val elapsedMs = (System.nanoTime() - startedNs) / 1_000_000L
                    Log.w("BetaModeGroq", "Request failed ($model) in ${elapsedMs}ms: ${e.message}")
                    if (cont.isActive) cont.resume(CallResult(null, shouldFailover = !call.isCanceled()))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        val elapsedMs = (System.nanoTime() - startedNs) / 1_000_000L
                        val body = response.body?.string()
                        if (!response.isSuccessful) {
                            Log.w("BetaModeGroq", "HTTP ${response.code} ($model) in ${elapsedMs}ms: ${body?.take(220)}")
                            val retryable = response.code == 429 || response.code >= 500
                            if (cont.isActive) cont.resume(CallResult(null, shouldFailover = retryable))
                            return
                        }
                        if (body.isNullOrBlank()) {
                            if (cont.isActive) cont.resume(CallResult(null, shouldFailover = false))
                            return
                        }
                        val result = runCatching {
                            val parsed = json.decodeFromString<GroqResponse>(body)
                            val rawContent = parsed.choices.firstOrNull()?.message?.content ?: return@runCatching null
                            val jsonText = extractJsonObject(rawContent) ?: return@runCatching null
                            val d = json.decodeFromString<GuideDecision>(jsonText)
                            Log.d("BetaModeGroq", "OK ($model) in ${elapsedMs}ms decision=$d")
                            if (d.target_index in suppressedIndices) null else d
                        }.getOrNull()
                        if (cont.isActive) cont.resume(CallResult(result, shouldFailover = false))
                    }
                }
            })
        }
    }

    private fun extractJsonObject(raw: String): String? {
        val noThink = raw.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
        val start = noThink.indexOf('{')
        val end = noThink.lastIndexOf('}')
        return if (start >= 0 && end > start) noThink.substring(start, end + 1) else null
    }
}

object OfflineFallbackEngine {

    fun decide(
        goalIntent: String,
        appPackage: String,
        rawNodes: List<RawUiNode>,
        localTargetName: String?,
        suppressedIndices: Set<Int>,
        photoWasPicked: Boolean,
        voiceRecordingActive: Boolean = false,
        voiceDraftCancelled: Boolean = false,
        screenWidth: Int = 1080,
    ): GuideDecision {
        val candidates = rawNodes.filter { it.index !in suppressedIndices }

        // Splash / mid-load frames (e.g. Contacts launching with 0 interactive nodes) -> wait instead of flashing wrong_screen
        if (candidates.none { it.isClickable || it.isEditable || it.isLongClickable }) {
            return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
        }

        return when (goalIntent) {
            "send_photo" -> decideWhatsAppPhoto(appPackage, candidates, localTargetName, photoWasPicked)
            "whatsapp_message" -> decideWhatsAppMessage(appPackage, candidates, localTargetName)
            "whatsapp_voice_msg" -> decideWhatsAppVoiceMsg(
                appPackage,
                candidates,
                localTargetName,
                voiceRecordingActive,
                voiceDraftCancelled,
                screenWidth,
            )
            "whatsapp_video_call" -> decideWhatsAppCall(appPackage, candidates, localTargetName, isVideo = true)
            "whatsapp_voice_call" -> decideWhatsAppCall(appPackage, candidates, localTargetName, isVideo = false)
            "save_contact" -> decideContactsSave(candidates)
            "call_contact" -> decideContactsCall(appPackage, candidates, localTargetName)
            else -> GuideDecision(target_index = -1, action = "wrong_screen", instruction_key = "tap_here")
        }
    }

    /**
     * Exits accidental WhatsApp overlays caught in live Samsung logs:
     * - Message selection action bar (`action_mode_close_button`: Reply/Star/Delete/Forward)
     * - "Delete media?" dialog (`delete_media_checkbox` -> `button3` Cancel)
     * - Accidental Photos/Media search filter (`type_token` / `search_message_grid_result` -> Clear/Back)
     */
    private fun findWhatsAppSelectionCloseOrOverlayExit(nodes: List<RawUiNode>): GuideDecision? {
        val selectionClose = nodes.firstOrNull { n ->
            n.isClickable && n.resourceId.contains("action_mode_close_button", ignoreCase = true)
        }
        if (selectionClose != null) {
            return GuideDecision(target_index = selectionClose.index, action = "tap", instruction_key = "tap_back")
        }

        val hasDeleteDialog = nodes.any { n ->
            n.resourceId.contains("delete_media_checkbox", ignoreCase = true)
        }
        if (hasDeleteDialog) {
            val cancelBtn = nodes.firstOrNull { n ->
                val shortId = n.resourceId.substringAfterLast('/').lowercase()
                n.isClickable && (
                    n.text.equals("Cancel", ignoreCase = true) ||
                        n.contentDescription.equals("Cancel", ignoreCase = true) ||
                        shortId == "button3"
                    )
            }
            if (cancelBtn != null) {
                return GuideDecision(target_index = cancelBtn.index, action = "tap", instruction_key = "tap_back")
            }
        }

        val inMediaSearchFilter = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("type_token") || rid.contains("search_message_grid_result")
        }
        if (inMediaSearchFilter) {
            val clearOrBack = nodes.firstOrNull { n ->
                n.isClickable && n.resourceId.contains("search_clear_btn", ignoreCase = true)
            } ?: nodes.firstOrNull { n ->
                n.isClickable && (
                    n.resourceId.contains("wds_toolbar_nav_button", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true)
                    )
            }
            if (clearOrBack != null) {
                return GuideDecision(target_index = clearOrBack.index, action = "tap", instruction_key = "tap_back")
            }
        }

        return null
    }

    /**
     * Samsung WhatsApp sometimes does not expose the bottom-right green `voice_note_btn` mic circle
     * as an accessible clickable node even though `input_layout` / `camera_btn` stop at x=923 (leaving
     * a ~130px slot on the right edge of a 1080px screen). Compute the exact mic circle bounds locally.
     */
    fun computeWhatsAppMicFallbackRect(nodes: List<RawUiNode>, screenWidth: Int = 1080): List<Int>? {
        val searchEditVisible = nodes.any { n ->
            n.isEditable && (
                n.resourceId.contains("search", ignoreCase = true) ||
                    n.hintText.contains("search", ignoreCase = true) ||
                    n.hintText.contains("meta ai", ignoreCase = true)
                )
        }
        if (searchEditVisible) return null
        if (isWhatsAppVoiceRecordingActive(nodes)) return null

        val entry = findWhatsAppChatComposer(nodes)
        if (isComposerHasText(entry)) return null

        val anchor = nodes.firstOrNull {
            it.resourceId.substringAfterLast('/').equals("input_layout", ignoreCase = true) && it.bounds.size == 4
        } ?: nodes.firstOrNull {
            it.resourceId.substringAfterLast('/').equals("camera_btn", ignoreCase = true) && it.bounds.size == 4
        } ?: return null

        val top = anchor.bounds[1]
        val right = anchor.bounds[2]
        val bottom = anchor.bounds[3]
        val height = bottom - top
        if (top < 1000 || height !in 60..220 || right < (screenWidth * 0.65).toInt() || right > screenWidth - 85) {
            return null
        }

        val leftMic = right + 14
        val rightMic = (leftMic + height).coerceAtMost(screenWidth - 12)
        return if (rightMic - leftMic >= 60) listOf(leftMic, top, rightMic, bottom) else null
    }

    /**
     * Validates an AI decision from Groq against safety & workflow invariants.
     * Returns a sanitized decision if safe, or null to trigger seamless OfflineFallbackEngine fallback.
     */
    fun validateGroqDecision(
        goalIntent: String,
        decision: GuideDecision?,
        rawNodes: List<RawUiNode>,
        suppressedIndices: Set<Int>,
        appPackage: String,
        allowDone: Boolean,
    ): GuideDecision? {
        decision ?: return null
        if (decision.action == "wrong_screen" || decision.action == "wait_transition") return null
        if (decision.done || decision.action == "done") {
            return if (allowDone && decision.target_index < 0) {
                decision.copy(target_index = -1, action = "done", done = true)
            } else {
                null
            }
        }
        if (decision.action == "scroll_up") {
            return decision.copy(target_index = -1, done = false)
        }
        if (decision.target_index < 0 || decision.target_index in suppressedIndices) return null
        val target = rawNodes.firstOrNull { it.index == decision.target_index } ?: return null

        val rid = target.resourceId.substringAfterLast('/').lowercase()
        val desc = target.contentDescription.trim().lowercase()
        val txt = target.text.trim().lowercase()
        val dLabel = target.descendantLabel.trim().lowercase()
        val meta = "$rid $desc $txt $dLabel"

        // Global safety exclusions
        if (meta.contains("end call") || meta.contains("hang up") || rid.contains("end_call")) return null
        if (rid.contains("meta_ai") && rid.contains("send")) return null
        // Live Samsung WhatsApp Search puts a non-meta_ai `id=send` button in the top toolbar (y=90..185)
        val topY = target.bounds.getOrNull(1) ?: 0
        if ((goalIntent == "whatsapp_message" || goalIntent == "whatsapp_voice_msg" || goalIntent == "send_photo") &&
            topY in 1..650 &&
            (rid == "send" || rid.contains("send_btn") || rid.contains("send_button"))
        ) {
            return null
        }

        val safe = when (goalIntent) {
            "whatsapp_message" -> {
                val composerHasText = isComposerHasText(findWhatsAppChatComposer(rawNodes))
                !desc.contains("voice message") &&
                    !rid.contains("voice_note") &&
                    !rid.contains("ptt") &&
                    !desc.contains("video call") &&
                    !desc.contains("voice call") &&
                    !rid.contains("input_attach") &&
                    !(decision.instruction_key == "send_message" && !composerHasText)
            }
            "whatsapp_voice_msg" -> {
                !desc.contains("video call") &&
                    !desc.contains("voice call") &&
                    !rid.contains("input_attach") &&
                    !isWhatsAppVoiceCancelControl(target)
            }
            "whatsapp_video_call", "whatsapp_voice_call" -> {
                !desc.contains("voice message") &&
                    !rid.contains("voice_note") &&
                    !rid.contains("ptt")
            }
            "call_contact" -> {
                !rid.contains("menu_create_contact") &&
                    !rid.contains("menu_edit") &&
                    !rid.contains("menu_delete") &&
                    !rid.contains("menu_share") &&
                    !desc.contains("create contact") &&
                    !desc.contains("delete") &&
                    !desc.contains("block") &&
                    !desc.contains("edit contact") &&
                    desc != "edit" &&
                    txt != "edit" &&
                    desc != "delete" &&
                    txt != "delete" &&
                    desc != "share" &&
                    txt != "share" &&
                    !(appPackage.contains("incallui") && (desc.contains("end") || txt.contains("end")))
            }
            "save_contact" -> {
                if (decision.instruction_key == "save_contact") {
                    val editables = rawNodes.filter { it.isEditable }
                    val nameInput = editables.firstOrNull {
                        "${it.text} ${it.hintText} ${it.contentDescription} ${it.resourceId}".lowercase().contains("name")
                    } ?: editables.getOrNull(0)
                    val phoneDigits = editables.filter { it.index != nameInput?.index }
                        .maxOfOrNull { it.text.count { c -> c.isDigit() } } ?: 0
                    phoneDigits >= 4
                } else {
                    true
                }
            }
            "send_photo" -> {
                !rid.contains("folder") && desc != "folders" && !meta.contains("meta_ai")
            }
            else -> true
        }
        return if (safe) decision.copy(done = false) else null
    }

    fun isWhatsAppVoiceCancelControl(node: RawUiNode): Boolean {
        val rid = node.resourceId.substringAfterLast('/').lowercase()
        val desc = node.contentDescription.trim().lowercase()
        val txt = node.text.trim().lowercase()
        return rid.contains("cancel") ||
            rid.contains("trash") ||
            rid.contains("discard") ||
            rid.contains("delete") ||
            desc.contains("delete") ||
            desc.contains("discard") ||
            desc == "cancel" ||
            txt == "cancel"
    }

    fun isWhatsAppVoiceRecordingActive(nodes: List<RawUiNode>): Boolean {
        return nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val txt = n.text.trim().lowercase()
            if (rid.contains("control_btn") || desc.contains("play voice") || desc.contains("pause voice")) {
                return@any false
            }
            rid.contains("voice_note_cancel") ||
                rid.contains("voice_note_trash") ||
                rid.contains("voice_note_draft") ||
                rid.contains("voice_note_send") ||
                rid.contains("voice_note_pause") ||
                rid.contains("voice_note_resume") ||
                rid.contains("voice_note_timer") ||
                rid.contains("ptt_timer") ||
                rid.contains("recording_time") ||
                rid.contains("recording_send") ||
                rid.contains("record_lock") ||
                rid.contains("voice_recorder") ||
                rid.contains("waveform") ||
                rid.contains("ptt_draft") ||
                rid.contains("draft_send") ||
                desc.contains("delete voice") ||
                desc.contains("discard recording") ||
                desc.contains("pause recording") ||
                desc.contains("resume recording") ||
                desc.contains("stop recording") ||
                desc.contains("send voice") ||
                txt.contains("slide to cancel")
        }
    }

    fun findWhatsAppChatComposer(nodes: List<RawUiNode>): RawUiNode? {
        return nodes.firstOrNull { n ->
            if (!n.isEditable) return@firstOrNull false
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val hint = n.hintText.lowercase()
            val desc = n.contentDescription.lowercase()
            if (rid.contains("search") || hint.contains("search") || hint.contains("meta ai") || rid.contains("caption") || hint.contains("caption")) {
                return@firstOrNull false
            }
            rid == "entry" ||
                rid.contains("entry") ||
                rid.contains("message") ||
                hint.contains("message") ||
                hint.contains("संदेश") ||
                desc.contains("message")
        }
    }

    fun isComposerHasText(entry: RawUiNode?): Boolean {
        entry ?: return false
        val t = entry.text.trim()
        return !entry.isShowingHintText &&
            t.isNotBlank() &&
            !t.equals("Message", ignoreCase = true) &&
            !t.equals("Type a message", ignoreCase = true) &&
            !t.equals("संदेश", ignoreCase = true)
    }

    fun isPhoneInCallScreen(pkg: String, nodes: List<RawUiNode>): Boolean {
        val p = pkg.lowercase()
        if (p.contains("incallui")) return true

        val hasListChrome = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("menu_create_contact") ||
                rid.contains("search_src_text") ||
                rid.contains("search_input") ||
                desc == "create contact"
        }
        if (hasListChrome) return false

        val hasSimDialog = nodes.any { n ->
            val t = "${n.text} ${n.contentDescription}".lowercase()
            t.contains("sim 1") || t.contains("sim 2") || t.contains("select a sim") || t.contains("choose sim")
        }
        if (hasSimDialog) return false

        return nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            rid.contains("end_call") ||
                rid.contains("incall") ||
                rid.contains("hangup") ||
                desc == "end call" ||
                desc == "hang up" ||
                desc == "disconnect" ||
                txt == "calling…" ||
                txt == "calling..." ||
                txt == "dialing…" ||
                txt == "dialing..." ||
                txt == "ringing…" ||
                txt == "ringing..."
        }
    }

    fun isWhatsAppInCallScreen(nodes: List<RawUiNode>): Boolean {
        val hasChatOrListChrome = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("input_attach") ||
                rid.contains("search_bar") ||
                rid.contains("search_input") ||
                desc == "attach"
        }
        if (hasChatOrListChrome) return false

        val hasConfirmCancel = nodes.any { n ->
            n.text.equals("Cancel", ignoreCase = true) ||
                n.resourceId.substringAfterLast('/').equals("button2", ignoreCase = true)
        }
        if (hasConfirmCancel) return false

        return nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            rid.contains("end_call") ||
                rid.contains("voip") ||
                rid.contains("call_controls") ||
                rid.contains("mute_btn") ||
                rid.contains("audio_route") ||
                desc == "end call" ||
                desc == "leave call" ||
                desc == "hang up" ||
                txt == "calling…" ||
                txt == "calling..." ||
                txt == "ringing…" ||
                txt == "ringing..." ||
                txt == "connecting…" ||
                txt == "connecting..."
        }
    }

    private fun decidePermissionDialog(pkg: String, nodes: List<RawUiNode>): GuideDecision? {
        if (!pkg.contains("permissioncontroller", ignoreCase = true)) return null
        val allowBtn = nodes.firstOrNull { n ->
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            n.isClickable && (
                txt.contains("while using") ||
                    txt == "allow" ||
                    txt.contains("only this time") ||
                    desc.contains("while using") ||
                    desc == "allow" ||
                    rid.contains("permission_allow")
                )
        }
        return allowBtn?.let {
            GuideDecision(target_index = it.index, action = "tap", instruction_key = "allow_permission")
        }
    }

    private fun decideWhatsAppPhoto(
        pkg: String,
        nodes: List<RawUiNode>,
        localTargetName: String?,
        photoWasPicked: Boolean,
    ): GuideDecision {
        decidePermissionDialog(pkg, nodes)?.let { return it }
        findWhatsAppSelectionCloseOrOverlayExit(nodes)?.let { return it }

        // 1. Photo Preview screen (Send FAB in bottom half, no Attach button and no Gallery grid open)
        val hasAttachBtn = nodes.any { n ->
            n.isClickable && (
                n.contentDescription.equals("Attach", ignoreCase = true) ||
                    n.resourceId.contains("input_attach", ignoreCase = true)
                )
        }
        val inWhatsAppGallery = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("media_item_view") ||
                rid.contains("gallery_spinner") ||
                rid.contains("gallery_picker") ||
                rid.contains("media_picker") ||
                desc == "select folder"
        }
        val sendBtn = nodes.lastOrNull { n ->
            val shortId = n.resourceId.substringAfterLast('/').lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val txt = n.text.trim().lowercase()
            val inBottomHalf = n.bounds.size == 4 && n.bounds[1] > 800
            n.isClickable && inBottomHalf && (
                shortId == "send" ||
                    shortId.contains("send_btn") ||
                    shortId.contains("send_button") ||
                    shortId.contains("send_media") ||
                    desc == "send" ||
                    desc.startsWith("send ") ||
                    txt == "send"
                )
        }
        val hasCaptionOrPreviewTools = nodes.any { n ->
            val h = "${n.text} ${n.hintText} ${n.contentDescription} ${n.resourceId}".lowercase()
            h.contains("caption") || h.contains("crop") || h.contains("media_preview") ||
                h.contains("send_media") || h.contains("doodle") || h.contains("sticker_btn")
        }
        if (sendBtn != null && !hasAttachBtn && !inWhatsAppGallery && (photoWasPicked || hasCaptionOrPreviewTools)) {
            return GuideDecision(target_index = sendBtn.index, action = "tap", instruction_key = "send_photo")
        }

        // 2. Attachment Bottom Sheet -> Gallery (check BEFORE gallery grid so background chat text never hijacks it)
        val galleryBtn = nodes.firstOrNull { n ->
            n.isClickable && (
                n.resourceId.contains("pickfiletype_gallery", ignoreCase = true) ||
                    n.resourceId.contains("pick_gallery", ignoreCase = true) ||
                    n.text.equals("Gallery", ignoreCase = true) ||
                    n.contentDescription.equals("Gallery", ignoreCase = true)
                )
        }
        if (galleryBtn != null) {
            return GuideDecision(target_index = galleryBtn.index, action = "tap", instruction_key = "pick_gallery")
        }

        // 3. System Photo Picker / Samsung Gallery / WhatsApp built-in Media Gallery
        val inExternalPicker = pkg.contains("providers.media") || pkg.contains("gallery3d") || pkg.contains("apps.photos")
        if (inExternalPicker || inWhatsAppGallery) {
            val galleryTopY = nodes.firstOrNull {
                it.resourceId.contains("gallery_spinner", true) || it.contentDescription == "Select folder"
            }?.bounds?.getOrNull(3) ?: 320

            // Multi-select "Next" / "Done" / "Add" / "Send" button at bottom of gallery after picking a photo
            // Restrict to bottom bar (y >= 1700) and exclude gallery_folders_fab so Folders icon is never matched
            val confirmBtn = nodes.lastOrNull { n ->
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                val txt = n.text.trim().lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val inBottomBar = n.bounds.size == 4 && n.bounds[1] >= 1700
                n.isClickable && inBottomBar &&
                    !rid.contains("media_item") &&
                    !rid.contains("folder") &&
                    desc != "folders" &&
                    (
                        txt.startsWith("add") ||
                            txt == "done" ||
                            txt == "next" ||
                            txt == "send" ||
                            txt == "ok" ||
                            desc.startsWith("add") ||
                            desc == "done" ||
                            desc == "next" ||
                            desc == "send" ||
                            desc.startsWith("send ") ||
                            rid == "send" ||
                            rid.contains("send_media") ||
                            rid.contains("send_btn") ||
                            rid.contains("send_button") ||
                            rid.contains("done") ||
                            rid.contains("next") ||
                            rid.contains("confirm")
                        )
            }
            val hasExplicitSendMedia = confirmBtn != null && (
                confirmBtn.resourceId.substringAfterLast('/').contains("send_media", true) ||
                    confirmBtn.contentDescription.startsWith("send ", true)
                )
            if ((photoWasPicked || hasExplicitSendMedia) && confirmBtn != null) {
                val isDirectSend = confirmBtn.resourceId.substringAfterLast('/').contains("send", true) ||
                    confirmBtn.contentDescription.startsWith("send", true) ||
                    confirmBtn.text.equals("send", true)
                return GuideDecision(
                    target_index = confirmBtn.index,
                    action = "tap",
                    instruction_key = if (isDirectSend) "send_photo" else "confirm_photo",
                )
            }

            // Prefer actual gallery media items so background chat stickers are never picked
            val photoTile = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.resourceId.contains("media_item_view", ignoreCase = true) ||
                        n.contentDescription.startsWith("Photo,", ignoreCase = true) ||
                        n.contentDescription.startsWith("Photo taken", ignoreCase = true)
                    )
            } ?: nodes.firstOrNull { n ->
                val rid = n.resourceId.lowercase()
                n.isClickable && n.bounds.size == 4 &&
                    (n.bounds[2] - n.bounds[0]) > 120 &&
                    (n.bounds[3] - n.bounds[1]) > 120 &&
                    n.bounds[1] > galleryTopY &&
                    !rid.contains("sticker") &&
                    !rid.contains("action_button") &&
                    !n.text.equals("Photos", ignoreCase = true) &&
                    !n.text.equals("Albums", ignoreCase = true) &&
                    !n.text.equals("Recents", ignoreCase = true) &&
                    !n.contentDescription.contains("Back", ignoreCase = true) &&
                    !n.contentDescription.contains("Close", ignoreCase = true) &&
                    !n.contentDescription.contains("Navigate up", ignoreCase = true)
            }
            if (photoTile != null) {
                return GuideDecision(
                    target_index = photoTile.index,
                    action = "tap",
                    instruction_key = "pick_photo",
                )
            }
            return GuideDecision(target_index = -1, action = "scroll_up", instruction_key = "pick_photo")
        }

        // 4. Inside Chat -> Attach / Paperclip
        val attachBtn = nodes.firstOrNull { n ->
            n.isClickable && (
                n.contentDescription.equals("Attach", ignoreCase = true) ||
                    n.resourceId.contains("input_attach", ignoreCase = true)
                )
        }
        if (attachBtn != null) {
            return GuideDecision(target_index = attachBtn.index, action = "tap", instruction_key = "tap_attach")
        }

        // 5. Shared WhatsApp Chats / Search Screen contact navigation
        return decideWhatsAppContactNavigation(nodes, localTargetName)
    }

    private fun decideWhatsAppMessage(
        pkg: String,
        nodes: List<RawUiNode>,
        localTargetName: String?,
    ): GuideDecision {
        decidePermissionDialog(pkg, nodes)?.let { return it }
        findWhatsAppSelectionCloseOrOverlayExit(nodes)?.let { return it }

        // If Attach sheet or Gallery accidentally opened -> guide Back
        val accidentalSheet = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("pickfiletype_") ||
                rid.contains("media_item_view") ||
                rid.contains("gallery_spinner") ||
                rid.contains("gallery_picker")
        }
        if (accidentalSheet) {
            val closeOrBack = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.contentDescription.equals("Close", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.resourceId.contains("wds_toolbar_nav_button", ignoreCase = true) ||
                        n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
                    )
            }
            if (closeOrBack != null) {
                return GuideDecision(target_index = closeOrBack.index, action = "tap", instruction_key = "tap_back")
            }
        }

        val searchEditVisible = nodes.any { n ->
            n.isEditable && (
                n.resourceId.contains("search", ignoreCase = true) ||
                    n.hintText.contains("search", ignoreCase = true) ||
                    n.hintText.contains("meta ai", ignoreCase = true)
                )
        }
        val inChat = !searchEditVisible && nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("input_attach") ||
                desc == "attach" ||
                rid.contains("conversation_contact") ||
                rid.contains("whatsapp_toolbar_home") ||
                rid == "entry" ||
                rid.endsWith(":id/entry")
        }
        if (inChat) {
            val toolbarHome = nodes.firstOrNull {
                it.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
            }
            if (toolbarHome != null && toolbarHome.bounds.size == 4 && toolbarHome.bounds[0] > 120) {
                return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
            }

            val entry = findWhatsAppChatComposer(nodes)
            val hasText = isComposerHasText(entry)
            if (hasText) {
                val chatSendBtn = nodes.lastOrNull { n ->
                    val shortId = n.resourceId.substringAfterLast('/').lowercase()
                    val desc = n.contentDescription.trim().lowercase()
                    val txt = n.text.trim().lowercase()
                    val topY = n.bounds.getOrNull(1) ?: 0
                    val excluded = shortId.contains("meta_ai") ||
                        shortId.contains("voice_note") ||
                        shortId.contains("ptt") ||
                        shortId.contains("send_media") ||
                        desc.contains("voice message") ||
                        desc.contains("video call") ||
                        desc.contains("voice call")
                    n.isClickable && topY > 650 && !excluded && (
                        shortId == "send" ||
                            shortId.contains("send_btn") ||
                            shortId.contains("send_button") ||
                            desc == "send" ||
                            desc == "send message" ||
                            txt == "send"
                        )
                }
                if (chatSendBtn != null) {
                    return GuideDecision(target_index = chatSendBtn.index, action = "tap", instruction_key = "send_message")
                }
            }
            if (entry != null) {
                return GuideDecision(target_index = entry.index, action = "type_hint", instruction_key = "type_message")
            }

            // Read-only group / announcement channel / contact info screen
            val backBtn = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.contentDescription.equals("Navigate up", ignoreCase = true)
                    )
            }
            if (backBtn != null) {
                return GuideDecision(target_index = backBtn.index, action = "tap", instruction_key = "message_unavailable_back")
            }
            return GuideDecision(target_index = -1, action = "wrong_screen", instruction_key = "tap_here")
        }

        return decideWhatsAppContactNavigation(nodes, localTargetName)
    }

    private fun decideWhatsAppVoiceMsg(
        pkg: String,
        nodes: List<RawUiNode>,
        localTargetName: String?,
        voiceRecordingActive: Boolean,
        voiceDraftCancelled: Boolean,
        screenWidth: Int = 1080,
    ): GuideDecision {
        decidePermissionDialog(pkg, nodes)?.let { return it }
        findWhatsAppSelectionCloseOrOverlayExit(nodes)?.let { return it }

        // If Attach sheet or Gallery accidentally opened -> guide Back
        val accidentalSheet = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("pickfiletype_") ||
                rid.contains("media_item_view") ||
                rid.contains("gallery_spinner") ||
                rid.contains("gallery_picker")
        }
        if (accidentalSheet) {
            val closeOrBack = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.contentDescription.equals("Close", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.resourceId.contains("wds_toolbar_nav_button", ignoreCase = true) ||
                        n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
                    )
            }
            if (closeOrBack != null) {
                return GuideDecision(target_index = closeOrBack.index, action = "tap", instruction_key = "tap_back")
            }
        }

        val recordingNow = isWhatsAppVoiceRecordingActive(nodes)
        if (recordingNow) {
            val draftSendBtn = nodes.lastOrNull { n ->
                val shortId = n.resourceId.substringAfterLast('/').lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val txt = n.text.trim().lowercase()
                val topY = n.bounds.getOrNull(1) ?: 0
                val excluded = isWhatsAppVoiceCancelControl(n) ||
                    shortId.contains("meta_ai") ||
                    shortId.contains("pause") ||
                    shortId.contains("resume") ||
                    shortId.contains("action_button") ||
                    desc.contains("forward")
                n.isClickable && topY > 650 && !excluded && (
                    shortId == "send" ||
                        shortId.contains("voice_note_send") ||
                        shortId.contains("recording_send") ||
                        shortId.contains("draft_send") ||
                        shortId.contains("send_btn") ||
                        desc == "send" ||
                        desc.contains("send voice") ||
                        desc.contains("send audio") ||
                        txt == "send"
                    )
            }
            if (draftSendBtn != null) {
                return GuideDecision(target_index = draftSendBtn.index, action = "tap", instruction_key = "send_voice_msg")
            }
            val stopOrPauseBtn = nodes.firstOrNull { n ->
                val shortId = n.resourceId.substringAfterLast('/').lowercase()
                val desc = n.contentDescription.trim().lowercase()
                n.isClickable && !desc.contains("play voice") && !desc.contains("pause voice") && (
                    shortId.contains("voice_note_pause") ||
                        shortId.contains("pause_recording") ||
                        shortId.contains("stop_recording") ||
                        desc.contains("pause recording") ||
                        desc.contains("stop recording")
                    )
            }
            if (stopOrPauseBtn != null) {
                return GuideDecision(target_index = stopOrPauseBtn.index, action = "tap", instruction_key = "stop_voice_record")
            }
        }

        val searchEditVisible = nodes.any { n ->
            n.isEditable && (
                n.resourceId.contains("search", ignoreCase = true) ||
                    n.hintText.contains("search", ignoreCase = true) ||
                    n.hintText.contains("meta ai", ignoreCase = true)
                )
        }
        val inChat = !searchEditVisible && nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("input_attach") ||
                rid.contains("input_layout") ||
                desc == "attach" ||
                rid.contains("conversation_contact") ||
                rid.contains("whatsapp_toolbar_home") ||
                rid.contains("voice_note")
        }
        if (inChat) {
            val toolbarHome = nodes.firstOrNull {
                it.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
            }
            if (toolbarHome != null && toolbarHome.bounds.size == 4 && toolbarHome.bounds[0] > 120) {
                return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
            }

            val cueKey = if (voiceDraftCancelled) "record_voice_again" else "record_voice_msg"

            // Match explicit mic node (clickable OR long-clickable!) strictly in the bottom-right composer bar
            val micBtn = nodes.lastOrNull { n ->
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val leftX = n.bounds.getOrNull(0) ?: 0
                val topY = n.bounds.getOrNull(1) ?: 0
                val excluded = desc.contains("play") ||
                    desc.contains("pause") ||
                    desc.contains("forward") ||
                    desc.contains("star") ||
                    desc.contains("reply") ||
                    desc.contains("info") ||
                    desc.contains("delete") ||
                    desc.contains("voice call") ||
                    desc.contains("video call") ||
                    rid.contains("control_btn") ||
                    rid.contains("action_button") ||
                    rid.contains("voice_call") ||
                    rid.contains("search_voice") ||
                    rid.contains("trash") ||
                    rid.contains("cancel")
                (n.isClickable || n.isLongClickable) && topY > 1000 && leftX >= (screenWidth * 0.65).toInt() && !excluded && (
                    rid.contains("voice_note_btn") ||
                        rid.contains("ptt_btn") ||
                        rid.contains("ptt") ||
                        desc == "voice message" ||
                        desc == "voice note" ||
                        desc.startsWith("voice message,") ||
                        desc.contains("record voice")
                    )
            }
            if (micBtn != null) {
                return GuideDecision(target_index = micBtn.index, action = "tap", instruction_key = cueKey)
            }

            // Text in composer hides the mic button -> instruct elder to clear typed text so mic reappears
            val entry = findWhatsAppChatComposer(nodes)
            if (isComposerHasText(entry)) {
                return GuideDecision(target_index = entry!!.index, action = "type_hint", instruction_key = "clear_text_for_voice")
            }

            // Samsung WhatsApp fallback: green mic sits right beside input_layout/camera_btn even if not exposed as clickable
            if (computeWhatsAppMicFallbackRect(nodes, screenWidth) != null) {
                return GuideDecision(target_index = -2, action = "tap", instruction_key = cueKey)
            }

            // Only tell the user to go Back if this chat truly shows a read-only banner; otherwise wait for transient composer hide
            val isReadOnly = nodes.any { n ->
                val t = "${n.text} ${n.contentDescription}".lowercase()
                t.contains("only admins") || t.contains("can't send") || t.contains("you blocked")
            }
            if (isReadOnly) {
                val backBtn = nodes.firstOrNull { n ->
                    n.isClickable && (
                        n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true) ||
                            n.contentDescription.equals("Back", ignoreCase = true) ||
                            n.contentDescription.equals("Navigate up", ignoreCase = true)
                        )
                }
                if (backBtn != null) {
                    return GuideDecision(target_index = backBtn.index, action = "tap", instruction_key = "voice_unavailable_back")
                }
            }
            return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
        }

        // If user just finished a recording before UI returned completely
        if (voiceRecordingActive && !voiceDraftCancelled) {
            return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
        }

        return decideWhatsAppContactNavigation(nodes, localTargetName)
    }

    private fun decideContactsCall(
        pkg: String,
        nodes: List<RawUiNode>,
        localTargetName: String?,
    ): GuideDecision {
        decidePermissionDialog(pkg, nodes)?.let { return it }

        if (isPhoneInCallScreen(pkg, nodes)) {
            return GuideDecision(target_index = -1, action = "done", instruction_key = "done", done = true)
        }

        // 1. Dual-SIM chooser dialog ("Select a SIM card" / SIM 1 / SIM 2)
        val sim1Btn = nodes.firstOrNull { n ->
            val meta = "${n.text} ${n.contentDescription} ${n.descendantLabel}".lowercase()
            n.isClickable && (meta.contains("sim 1") || meta.contains("sim1"))
        }
        if (sim1Btn != null) {
            return GuideDecision(target_index = sim1Btn.index, action = "tap", instruction_key = "select_sim")
        }

        // 2. Contact Details OR expanded Samsung Quick-Action row -> Call button (never Video/WhatsApp/Edit/Delete)
        val callBtn = nodes.firstOrNull { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val txt = n.text.trim().lowercase()
            val dLabel = n.descendantLabel.trim().lowercase()
            val combined = "$desc $txt $dLabel"
            val excluded = combined.contains("video") ||
                combined.contains("whatsapp") ||
                combined.contains("message") ||
                combined.contains("sms") ||
                combined.contains("edit") ||
                combined.contains("delete") ||
                combined.contains("create") ||
                combined.contains("share") ||
                combined.contains("block") ||
                combined.contains("spam") ||
                combined.contains("voicemail") ||
                combined.contains("history") ||
                combined.contains("log") ||
                combined.contains("missed") ||
                combined.contains("recent") ||
                combined.contains("save") ||
                combined.contains("add") ||
                combined.contains("record") ||
                rid.contains("tab") ||
                rid.contains("menu_create")
            n.isClickable && !n.isEditable && !excluded && (
                rid.contains("call_button") ||
                    rid.contains("expand_item_call") ||
                    rid.contains("detail_call") ||
                    rid.contains("phone_call") ||
                    rid.contains("action_call") ||
                    rid.contains("quick_action_call") ||
                    rid.contains("primary_call") ||
                    rid.contains("btn_call") ||
                    rid.contains("call_icon") ||
                    rid.contains("one_tap_call") ||
                    txt == "call" ||
                    desc == "call" ||
                    desc.startsWith("call,") ||
                    desc == "voice call" ||
                    desc == "audio call" ||
                    desc.startsWith("call ") ||
                    dLabel == "call"
                )
        }
        if (callBtn != null) {
            return GuideDecision(target_index = callBtn.index, action = "tap", instruction_key = "tap_phone_call")
        }

        // 3. Check if on Contact Details page with phone number row(s) but no standalone Call icon
        val inContactDetails = nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val txt = n.text.trim().lowercase()
            rid.contains("detail_") ||
                rid.contains("communication_card") ||
                desc == "edit" ||
                txt == "edit" ||
                desc == "delete" ||
                desc == "share"
        }
        val searchEdit = nodes.firstOrNull { n ->
            n.isEditable && (
                n.resourceId.contains("search", ignoreCase = true) ||
                    n.hintText.contains("search", ignoreCase = true) ||
                    n.contentDescription.contains("search", ignoreCase = true)
                )
        }
        if (inContactDetails && searchEdit == null) {
            val numberRow = nodes.firstOrNull { n ->
                val meta = "${n.text} ${n.contentDescription} ${n.descendantLabel}".lowercase()
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                val hasDigits = meta.count { it.isDigit() } >= 6
                val excluded = meta.contains("email") || meta.contains("@") || meta.contains("edit") ||
                    meta.contains("whatsapp") || meta.contains("video") || meta.contains("message") ||
                    meta.contains("delete") || meta.contains("share")
                n.isClickable && !excluded && (hasDigits || rid.contains("phone_number") || meta.contains("mobile"))
            }
            if (numberRow != null) {
                return GuideDecision(target_index = numberRow.index, action = "tap", instruction_key = "tap_phone_call")
            }
            val backBtn = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.contentDescription.equals("Navigate up", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.resourceId.contains("home", ignoreCase = true)
                    )
            }
            if (backBtn != null) {
                return GuideDecision(target_index = backBtn.index, action = "tap", instruction_key = "contact_no_number_back")
            }
        }

        // 4. Match target contact row directly (via text, contentDescription, or descendantLabel)
        val searchPlaceholder = searchEdit != null && (
            searchEdit.text.isBlank() ||
                searchEdit.isShowingHintText ||
                searchEdit.text.equals("Search", ignoreCase = true) ||
                searchEdit.text.equals("Search contacts", ignoreCase = true)
            )
        if (!localTargetName.isNullOrBlank()) {
            val matched = nodes.firstOrNull { n ->
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                n.isClickable && !n.isEditable &&
                    !rid.contains("menu_create") &&
                    !rid.contains("search") &&
                    TargetMatcher.matches("${n.text} ${n.contentDescription} ${n.descendantLabel}", localTargetName)
            }
            if (matched != null) {
                val enclosingRow = if (matched.bounds.size == 4) {
                    nodes.firstOrNull { r ->
                        val rId = r.resourceId.lowercase()
                        r.isClickable &&
                            (rId.contains("contact_list_item") || rId.contains("row")) &&
                            r.bounds.size == 4 &&
                            r.bounds[1] <= matched.bounds[1] &&
                            r.bounds[3] >= matched.bounds[3]
                    }
                } else null
                return GuideDecision(
                    target_index = (enclosingRow ?: matched).index,
                    action = "tap",
                    instruction_key = "tap_name",
                )
            }
        }

        // 5. Typed into Search -> pick first matching result row, or guide re-typing on "No results"
        if (searchEdit != null && !searchPlaceholder) {
            val firstResult = nodes.firstOrNull { n ->
                val rid = n.resourceId.lowercase()
                n.isClickable && !n.isEditable &&
                    !rid.contains("menu_create") &&
                    !rid.contains("search_close") &&
                    !rid.contains("clear") &&
                    (rid.contains("contact_list_item") || rid.contains("contact_row") || rid.contains("list_item_content") || rid.contains("row"))
            }
            if (firstResult != null) {
                return GuideDecision(
                    target_index = firstResult.index,
                    action = "tap",
                    instruction_key = if (!localTargetName.isNullOrBlank()) "tap_name" else "pick_contact_call",
                )
            }
            val noResults = nodes.any { n ->
                val t = "${n.text} ${n.contentDescription}".lowercase()
                t.contains("no results") || t.contains("no contacts") || t.contains("not found")
            }
            if (noResults) {
                return GuideDecision(target_index = searchEdit.index, action = "type_hint", instruction_key = "no_contact_found")
            }
            return GuideDecision(target_index = searchEdit.index, action = "type_hint", instruction_key = "type_search")
        }

        // 6. Empty Search input visible -> type contact name
        if (searchPlaceholder) {
            return GuideDecision(target_index = searchEdit!!.index, action = "type_hint", instruction_key = "type_search")
        }

        // 7. On Dialer Keypad/Recents tab -> switch to Contacts tab first
        val hasContactRows = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("contact_list_item") || rid.contains("menu_create_contact")
        }
        val contactsTab = nodes.firstOrNull { n ->
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            n.isClickable && (txt == "contacts" || desc == "contacts" || desc.startsWith("contacts,"))
        }
        if (!hasContactRows && contactsTab != null) {
            return GuideDecision(target_index = contactsTab.index, action = "tap", instruction_key = "tap_contacts_tab")
        }

        // 8. Contacts List -> highlight Search button first (`अगला?` cycles Search -> Contact Row #1 -> #2 -> Search)
        val searchBtn = nodes.firstOrNull { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            n.isClickable && !n.isEditable && (
                rid.contains("menu_search") ||
                    rid.contains("search_bar") ||
                    rid.contains("search_button") ||
                    n.contentDescription.equals("Search", ignoreCase = true) ||
                    n.contentDescription.contains("Search contacts", ignoreCase = true) ||
                    n.text.equals("Search", ignoreCase = true)
                )
        }
        if (searchBtn != null) {
            return GuideDecision(target_index = searchBtn.index, action = "tap", instruction_key = "tap_search")
        }

        val firstContactRow = nodes.firstOrNull { n ->
            val rid = n.resourceId.lowercase()
            n.isClickable && !n.isEditable &&
                !rid.contains("menu_create") &&
                (rid.contains("container_contact_list_item_content") || rid.contains("contact_list_item"))
        }
        return if (firstContactRow != null) {
            GuideDecision(target_index = firstContactRow.index, action = "tap", instruction_key = "pick_contact_call")
        } else {
            GuideDecision(target_index = -1, action = "scroll_up", instruction_key = "scroll_up")
        }
    }

    private fun decideWhatsAppCall(
        pkg: String,
        nodes: List<RawUiNode>,
        localTargetName: String?,
        isVideo: Boolean,
    ): GuideDecision {
        decidePermissionDialog(pkg, nodes)?.let { return it }
        findWhatsAppSelectionCloseOrOverlayExit(nodes)?.let { return it }

        if (isWhatsAppInCallScreen(nodes)) {
            return GuideDecision(target_index = -1, action = "done", instruction_key = "done", done = true)
        }

        // 1. Call confirmation dialog ("Start video call?" / "Call Papa? [Cancel] [Call]")
        val hasCancelBtn = nodes.any { n ->
            n.isClickable && (
                n.text.equals("Cancel", ignoreCase = true) ||
                    n.contentDescription.equals("Cancel", ignoreCase = true) ||
                    n.resourceId.substringAfterLast('/').equals("button2", ignoreCase = true)
                )
        }
        if (hasCancelBtn) {
            val confirmCallBtn = nodes.firstOrNull { n ->
                val txt = n.text.trim().lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                n.isClickable && (
                    txt == "call" ||
                        txt == "video call" ||
                        txt == "voice call" ||
                        txt == "audio call" ||
                        txt == "start" ||
                        desc == "call" ||
                        rid == "button1"
                    )
            }
            if (confirmCallBtn != null) {
                return GuideDecision(target_index = confirmCallBtn.index, action = "tap", instruction_key = "confirm_call")
            }
        }

        // 2. If Attach sheet or Gallery accidentally opened during call goal -> guide Back/Close
        val accidentalSheetOrGallery = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("pickfiletype_") ||
                rid.contains("media_item_view") ||
                rid.contains("gallery_spinner") ||
                rid.contains("gallery_picker")
        }
        if (accidentalSheetOrGallery) {
            val closeOrBack = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.contentDescription.equals("Close", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.resourceId.contains("wds_toolbar_nav_button", ignoreCase = true) ||
                        n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
                    )
            }
            if (closeOrBack != null) {
                return GuideDecision(target_index = closeOrBack.index, action = "tap", instruction_key = "tap_back")
            }
        }

        // 3. Inside Chat OR Contact Info screen -> highlight Video Call or Voice Call button
        val inChatOrContactInfo = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("input_attach") ||
                desc == "attach" ||
                rid.contains("conversation_contact") ||
                rid.contains("whatsapp_toolbar_home") ||
                rid.contains("contact_info")
        }
        if (inChatOrContactInfo) {
            val callBtn = if (isVideo) {
                nodes.firstOrNull { n ->
                    val rid = n.resourceId.substringAfterLast('/').lowercase()
                    val desc = n.contentDescription.trim().lowercase()
                    val txt = n.text.trim().lowercase()
                    val topY = n.bounds.getOrNull(1) ?: 0
                    val excluded = rid.contains("attach") || rid.contains("camera") || rid.contains("pickfiletype") ||
                        desc.contains("attach") || desc.contains("video message") || desc.contains("play") ||
                        desc.contains("download") || desc.contains("forward") || txt.contains(":")
                    n.isClickable && !excluded && (
                        desc == "video call" ||
                            desc.startsWith("video call") ||
                            desc.contains("video call") ||
                            rid.contains("video_call") ||
                            (txt == "video" && topY < 1400)
                        )
                }
            } else {
                nodes.firstOrNull { n ->
                    val rid = n.resourceId.substringAfterLast('/').lowercase()
                    val desc = n.contentDescription.trim().lowercase()
                    val txt = n.text.trim().lowercase()
                    val topY = n.bounds.getOrNull(1) ?: 0
                    val excluded = desc.contains("voice message") || desc.contains("voice note") ||
                        desc.contains("mic") || desc.contains("record") || rid.contains("ptt") ||
                        rid.contains("attach") || rid.contains("payment") || desc.contains("video") ||
                        desc.contains("play") || desc.contains("download") || desc.contains("forward")
                    n.isClickable && !excluded && (
                        desc == "voice call" ||
                            desc == "audio call" ||
                            desc.startsWith("voice call") ||
                            desc.startsWith("audio call") ||
                            desc.contains("voice call") ||
                            desc.contains("audio call") ||
                            rid.contains("voice_call") ||
                            rid.contains("audio_call") ||
                            (txt == "audio" && topY < 1400) ||
                            (desc == "call" && topY < 350)
                        )
                }
            }

            if (callBtn != null) {
                return GuideDecision(
                    target_index = callBtn.index,
                    action = "tap",
                    instruction_key = if (isVideo) "tap_video_call" else "tap_voice_call",
                )
            }

            // If chat toolbar is still mid-slide horizontally (bounds[0] > 120), wait briefly instead of flashing "unavailable"
            val toolbarHome = nodes.firstOrNull {
                it.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true)
            }
            if (toolbarHome != null && toolbarHome.bounds.size == 4 && toolbarHome.bounds[0] > 120) {
                return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
            }

            // Inside a group/broadcast chat with no call icon -> guide elder back to Chats list
            val backBtn = nodes.firstOrNull { n ->
                n.isClickable && (
                    n.resourceId.contains("whatsapp_toolbar_home", ignoreCase = true) ||
                        n.contentDescription.equals("Back", ignoreCase = true) ||
                        n.contentDescription.equals("Navigate up", ignoreCase = true)
                    )
            }
            if (backBtn != null) {
                return GuideDecision(target_index = backBtn.index, action = "tap", instruction_key = "call_unavailable_back")
            }
            return GuideDecision(target_index = -1, action = "wrong_screen", instruction_key = "tap_here")
        }

        // 4. WhatsApp Chats / Search / Tab Navigation
        return decideWhatsAppContactNavigation(nodes, localTargetName)
    }

    private fun decideWhatsAppContactNavigation(
        nodes: List<RawUiNode>,
        localTargetName: String?,
    ): GuideDecision {
        // 5. WhatsApp Chats / Search Screen -> Matched contact row or Search bar
        val searchEdit = nodes.firstOrNull { n ->
            n.isEditable && (
                n.resourceId.contains("search", ignoreCase = true) ||
                    n.hintText.contains("search", ignoreCase = true) ||
                    n.hintText.contains("meta ai", ignoreCase = true) ||
                    n.text.contains("search", ignoreCase = true) ||
                    n.text.contains("meta ai", ignoreCase = true)
                )
        }
        val searchPlaceholder = searchEdit != null && (
            searchEdit.text.isBlank() ||
                searchEdit.isShowingHintText ||
                searchEdit.text.contains("ask meta ai", ignoreCase = true) ||
                searchEdit.text.equals("search", ignoreCase = true) ||
                searchEdit.text.equals("search...", ignoreCase = true)
            )

        // If WhatsApp opened on Updates/Communities/Calls tab instead of Chats, guide to Chats tab
        val hasChatsIndicators = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            val desc = n.contentDescription.lowercase()
            rid.contains("contact_row") || rid.contains("conversations_") || desc == "new chat"
        }
        val chatsTab = nodes.firstOrNull { n ->
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            n.isClickable && (txt == "chats" || desc == "chats" || desc.startsWith("chats,"))
        }
        if (!hasChatsIndicators && searchEdit == null && chatsTab != null) {
            return GuideDecision(target_index = chatsTab.index, action = "tap", instruction_key = "tap_chats_tab")
        }

        if (!localTargetName.isNullOrBlank()) {
            val matchedNode = nodes.firstOrNull { n ->
                n.isClickable && !n.isEditable && TargetMatcher.matches(
                    "${n.text} ${n.contentDescription} ${n.descendantLabel}",
                    localTargetName,
                )
            }
            if (matchedNode != null) {
                // Widen contact_photo / child match to full enclosing contact_row_container when available
                val enclosingRow = if (matchedNode.bounds.size == 4) {
                    nodes.firstOrNull { r ->
                        r.isClickable &&
                            r.resourceId.contains("contact_row_container", ignoreCase = true) &&
                            r.bounds.size == 4 &&
                            r.bounds[1] <= matchedNode.bounds[1] &&
                            r.bounds[3] >= matchedNode.bounds[3]
                    }
                } else null
                return GuideDecision(
                    target_index = (enclosingRow ?: matchedNode).index,
                    action = "tap",
                    instruction_key = "tap_name",
                )
            }
        }

        // If user already typed into Search and contact results are shown below, pick the first result row!
        if (searchEdit != null && !searchPlaceholder) {
            val firstSearchResult = nodes.firstOrNull { n ->
                n.isClickable && !n.isEditable && (
                    n.resourceId.contains("contact_row_container", ignoreCase = true) ||
                        n.resourceId.contains("row_container", ignoreCase = true)
                    )
            }
            if (firstSearchResult != null) {
                return GuideDecision(
                    target_index = firstSearchResult.index,
                    action = "tap",
                    instruction_key = if (!localTargetName.isNullOrBlank()) "tap_name" else "pick_contact_or_search",
                )
            }
        }

        // Search input visible & empty -> tell user to type name
        if (searchPlaceholder) {
            return GuideDecision(target_index = searchEdit!!.index, action = "type_hint", instruction_key = "type_search")
        }

        // Highlight Search bar first on WhatsApp Chats home; tapping "अगला?" suppresses Search bar and cycles chats
        val searchBtn = nodes.firstOrNull { n ->
            n.isClickable && !n.isEditable && (
                n.contentDescription.contains("Search", ignoreCase = true) ||
                    n.text.contains("Search", ignoreCase = true) ||
                    n.resourceId.contains("search_bar", ignoreCase = true) ||
                    n.resourceId.contains("menuitem_search", ignoreCase = true)
                )
        }
        if (searchBtn != null) {
            return GuideDecision(target_index = searchBtn.index, action = "tap", instruction_key = "tap_search")
        }

        val firstChat = nodes.firstOrNull { n ->
            n.isClickable && !n.isEditable && (
                n.resourceId.contains("contact_row", ignoreCase = true) ||
                    n.resourceId.contains("row_container", ignoreCase = true)
                )
        }
        return if (firstChat != null) {
            GuideDecision(target_index = firstChat.index, action = "tap", instruction_key = "pick_contact_or_search")
        } else {
            GuideDecision(target_index = -1, action = "scroll_up", instruction_key = "scroll_up")
        }
    }

    private fun decideContactsSave(nodes: List<RawUiNode>): GuideDecision {
        val editables = nodes.filter { it.isEditable }

        val nameInput = editables.firstOrNull { n ->
            val meta = "${n.text} ${n.hintText} ${n.contentDescription} ${n.resourceId}".lowercase()
            meta.contains("name") || meta.contains("नाम")
        } ?: editables.getOrNull(0)

        val nameTopY = nameInput?.bounds?.getOrNull(1) ?: 0
        val nameBottomY = nameInput?.bounds?.getOrNull(3) ?: 0

        // Match expanded Phone EditText (must be distinct from Name and either have phone metadata or be below Name)
        val phoneInput = editables.firstOrNull { n ->
            if (n.index == nameInput?.index) return@firstOrNull false
            val meta = "${n.text} ${n.hintText} ${n.contentDescription} ${n.resourceId}".lowercase()
            meta.contains("phone") || meta.contains("number") || meta.contains("mobile") ||
                meta.contains("फ़ोन") || meta.contains("नंबर")
        }

        // Samsung One UI Contacts shows "Phone" as a collapsed non-editable row (or non-clickable TextView inside clickable row) BELOW Name!
        val phoneRowNode = nodes.firstOrNull { n ->
            if (n.isEditable) return@firstOrNull false
            val topY = n.bounds.getOrNull(1) ?: 0
            val belowName = nameInput == null || topY >= (nameBottomY - 10)
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val rid = n.resourceId.lowercase()
            belowName && (
                txt == "phone" ||
                    txt == "फ़ोन" ||
                    txt == "mobile" ||
                    desc == "phone" ||
                    (n.isClickable && (txt.contains("phone") || rid.contains("phone")))
                )
        }

        val saveBtn = nodes.firstOrNull { n ->
            n.isClickable && (
                n.text.equals("Save", ignoreCase = true) ||
                    n.contentDescription.equals("Save", ignoreCase = true) ||
                    n.resourceId.contains("save", ignoreCase = true) ||
                    n.resourceId.contains("menu_done", ignoreCase = true)
                )
        }

        if (nameInput != null || phoneInput != null || phoneRowNode != null) {
            val nameEmpty = nameInput != null && (
                nameInput.isShowingHintText ||
                    nameInput.text.isBlank() ||
                    nameInput.text.equals("Name", ignoreCase = true) ||
                    nameInput.text.equals("First name", ignoreCase = true) ||
                    nameInput.text.equals("नाम", ignoreCase = true)
                )

            // Look for ANY editable (other than Name) that actually has >= 4 phone digits entered
            val anyPhoneDigits = editables
                .filter { it.index != nameInput?.index }
                .maxOfOrNull { it.text.count { c -> c.isDigit() } } ?: 0

            val phoneMissingOrEmpty = anyPhoneDigits < 4

            return when {
                nameEmpty -> GuideDecision(nameInput!!.index, "type_hint", "type_name")
                phoneMissingOrEmpty -> {
                    val target = phoneInput ?: phoneRowNode
                    if (target != null) {
                        GuideDecision(target.index, "type_hint", "type_number")
                    } else {
                        // Phone field scrolled off-screen below keyboard — ask to scroll instead of jumping to Save!
                        GuideDecision(-1, "scroll_up", "type_number")
                    }
                }
                saveBtn != null -> GuideDecision(saveBtn.index, "tap", "save_contact")
                else -> GuideDecision(-1, "wrong_screen", "tap_here")
            }
        }

        // Samsung Contacts / Google Contacts list -> Add button
        val addBtn = nodes.firstOrNull { n ->
            n.isClickable && (
                n.contentDescription.contains("Create", ignoreCase = true) ||
                    n.contentDescription.contains("Add", ignoreCase = true) ||
                    n.resourceId.contains("floating_action_button", ignoreCase = true) ||
                    n.resourceId.contains("fab", ignoreCase = true) ||
                    n.resourceId.contains("add", ignoreCase = true)
                )
        }
        if (addBtn != null) {
            return GuideDecision(addBtn.index, "tap", "add_contact")
        }

        return GuideDecision(-1, "wrong_screen", "tap_here")
    }
}
