package com.betamode.app

import com.betamode.app.ai.GuideDecision
import com.betamode.app.ai.LocalQueryParser
import com.betamode.app.ai.OfflineFallbackEngine
import com.betamode.app.privacy.RawUiNode
import com.betamode.app.privacy.RemoteAccessGuard
import com.betamode.app.privacy.StrictAllowlistRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppCallAndNavigationTest {

    private fun node(
        index: Int,
        id: String = "",
        text: String = "",
        desc: String = "",
        hint: String = "",
        clickable: Boolean = true,
        editable: Boolean = false,
        showingHint: Boolean = false,
        bounds: List<Int> = listOf(0, 100, 1000, 220),
    ) = RawUiNode(
        index = index,
        className = if (editable) "android.widget.EditText" else "android.view.ViewGroup",
        resourceId = if (id.isNotBlank()) "com.whatsapp:id/$id" else "",
        text = text,
        contentDescription = desc,
        hintText = hint,
        isShowingHintText = showingHint,
        isFocused = false,
        isClickable = clickable,
        isEditable = editable,
        isScrollable = false,
        isPassword = false,
        bounds = bounds,
    )

    // --- 1. LocalQueryParser: Hindi / Hinglish / English Call & Disambiguation Tests ---

    @Test
    fun parseVideoCallHinglishAndDevanagariWithTargetName() {
        val q1 = LocalQueryParser.parse("Rahul ko video call karo")
        assertTrue(q1.isSupported)
        assertEquals("whatsapp_video_call", q1.goalIntent)
        assertEquals("Rahul", q1.localTargetName)

        val q2 = LocalQueryParser.parse("पापा को वीडियो कॉल लगाना है")
        assertTrue(q2.isSupported)
        assertEquals("whatsapp_video_call", q2.goalIntent)
        assertEquals("पापा", q2.localTargetName)

        val q3 = LocalQueryParser.parse("WhatsApp video call karna hai")
        assertTrue(q3.isSupported)
        assertEquals("whatsapp_video_call", q3.goalIntent)
        assertNull(q3.localTargetName)
    }

    @Test
    fun parseVoiceCallHinglishAndDevanagari() {
        val q1 = LocalQueryParser.parse("Papa ko WhatsApp call lagao")
        assertTrue(q1.isSupported)
        assertEquals("whatsapp_voice_call", q1.goalIntent)
        assertEquals("Papa", q1.localTargetName)

        val q1b = LocalQueryParser.parse("mujhe whatsapp pr call milani hai")
        assertTrue(q1b.isSupported)
        assertEquals("whatsapp_voice_call", q1b.goalIntent)
        assertNull(q1b.localTargetName)

        // Default call without "whatsapp" routes to Contacts normal call
        val qDefault = LocalQueryParser.parse("mujhe call milani hai")
        assertTrue(qDefault.isSupported)
        assertEquals("call_contact", qDefault.goalIntent)
        assertEquals("CONTACTS", qDefault.targetAppPackage)
        assertNull(qDefault.localTargetName)

        val q2 = LocalQueryParser.parse("माँ को फ़ोन लगाना है")
        assertTrue(q2.isSupported)
        assertEquals("call_contact", q2.goalIntent)
        assertEquals("माँ", q2.localTargetName)

        val q3 = LocalQueryParser.parse("Tannu se audio baat karni hai")
        assertTrue(q3.isSupported)
        assertEquals("call_contact", q3.goalIntent)
        assertEquals("Tannu", q3.localTargetName)
    }

    @Test
    fun parseDisambiguatesSaveContactPhotoAndNonCallMedia() {
        val savePhone = LocalQueryParser.parse("Naya phone number save karo")
        assertEquals("save_contact", savePhone.goalIntent)

        val sendPhoto = LocalQueryParser.parse("Papa ko WhatsApp par photo bhejo")
        assertEquals("send_photo", sendPhoto.goalIntent)
        assertEquals("Papa", sendPhoto.localTargetName)

        val sendPhotoHindi = LocalQueryParser.parse("राहुल को फोटो भेजनी है")
        assertEquals("send_photo", sendPhotoHindi.goalIntent)
        assertEquals("राहुल", sendPhotoHindi.localTargetName)

        val honorificCall = LocalQueryParser.parse("पापा जी को वीडियो कॉल लगाओ")
        assertEquals("whatsapp_video_call", honorificCall.goalIntent)
        assertEquals("पापा", honorificCall.localTargetName)

        val youtubeVideo = LocalQueryParser.parse("YouTube par video chalao")
        assertFalse(youtubeVideo.isSupported)
        assertEquals("unsupported", youtubeVideo.goalIntent)

        val paySafe = LocalQueryParser.parse("Paytm se paise bhej")
        assertTrue(paySafe.isSupported)
        assertEquals("practice_payment", paySafe.goalIntent)
    }

    @Test
    fun parseNewFocusedWorkflowsAndAvoidCollisions() {
        val msgHinglish = LocalQueryParser.parse("Rahul ko message bhejna hai")
        assertTrue(msgHinglish.isSupported)
        assertEquals("whatsapp_message", msgHinglish.goalIntent)
        assertEquals("Rahul", msgHinglish.localTargetName)

        val msgHindi = LocalQueryParser.parse("मम्मी को मैसेज भेजना है")
        assertTrue(msgHindi.isSupported)
        assertEquals("whatsapp_message", msgHindi.goalIntent)
        assertEquals("मम्मी", msgHindi.localTargetName)

        val msgWrite = LocalQueryParser.parse("Tannu ko likhkar bhejo")
        assertTrue(msgWrite.isSupported)
        assertEquals("whatsapp_message", msgWrite.goalIntent)
        assertEquals("Tannu", msgWrite.localTargetName)

        val voiceHinglish = LocalQueryParser.parse("Rahul ko voice message bhejo")
        assertTrue(voiceHinglish.isSupported)
        assertEquals("whatsapp_voice_msg", voiceHinglish.goalIntent)
        assertEquals("Rahul", voiceHinglish.localTargetName)

        val voiceHindi = LocalQueryParser.parse("मम्मी को आवाज़ रिकॉर्ड करके भेजो")
        assertTrue(voiceHindi.isSupported)
        assertEquals("whatsapp_voice_msg", voiceHindi.goalIntent)
        assertEquals("मम्मी", voiceHindi.localTargetName)

        val voiceSpeak = LocalQueryParser.parse("बोलकर मैसेज भेजो")
        assertTrue(voiceSpeak.isSupported)
        assertEquals("whatsapp_voice_msg", voiceSpeak.goalIntent)
        assertNull(voiceSpeak.localTargetName)

        val contactsCallEn = LocalQueryParser.parse("Contacts se Papa ko call karo")
        assertTrue(contactsCallEn.isSupported)
        assertEquals("call_contact", contactsCallEn.goalIntent)
        assertEquals("Papa", contactsCallEn.localTargetName)

        val contactsCallHi = LocalQueryParser.parse("संपर्क से पापा को फोन लगाओ")
        assertTrue(contactsCallHi.isSupported)
        assertEquals("call_contact", contactsCallHi.goalIntent)
        assertEquals("पापा", contactsCallHi.localTargetName)

        val simCall = LocalQueryParser.parse("SIM se Rahul ko call karo")
        assertTrue(simCall.isSupported)
        assertEquals("call_contact", simCall.goalIntent)
        assertEquals("Rahul", simCall.localTargetName)

        // Ensure calls without "whatsapp" route to Contacts, while explicit WhatsApp calls stay in WhatsApp
        val normalVoiceCall = LocalQueryParser.parse("पापा को आवाज़ कॉल लगाओ")
        assertEquals("call_contact", normalVoiceCall.goalIntent)
        val waExplicitCall = LocalQueryParser.parse("WhatsApp par Papa ko normal call karo")
        assertEquals("whatsapp_voice_call", waExplicitCall.goalIntent)
        val saveContact = LocalQueryParser.parse("Papa ka naya contact save karo")
        assertEquals("save_contact", saveContact.goalIntent)
        val ytMsg = LocalQueryParser.parse("YouTube pe message bhejo")
        assertFalse(ytMsg.isSupported)
    }

    // --- 2. WhatsApp Chats Home: Search Bar First & Toggle to Chat Rows ---

    private fun whatsappHomeNodes() = listOf(
        node(18, id = "search_bar_inner_layout", desc = "Ask Meta AI or Search", bounds = listOf(29, 224, 1051, 339)),
        node(22, id = "contact_row_container", bounds = listOf(0, 358, 1080, 459)),
        node(25, id = "contact_photo", desc = "Hackfest", bounds = listOf(24, 358, 148, 429)),
        node(77, id = "contact_row_container", bounds = listOf(0, 1006, 1080, 1189)),
        node(80, id = "contact_photo", desc = "Papa picture", bounds = listOf(24, 1035, 148, 1159)),
    )

    @Test
    fun callWithoutTargetHighlightsSearchBarFirstThenCyclesChatsOnNext() {
        val first = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = whatsappHomeNodes(),
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(18, first.target_index)
        assertEquals("tap_search", first.instruction_key)

        // User taps "अगला?" to suppress Search bar [18] -> highlights top chat [22]
        val second = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = whatsappHomeNodes(),
            localTargetName = null,
            suppressedIndices = setOf(18),
            photoWasPicked = false,
        )
        assertEquals(22, second.target_index)
        assertEquals("pick_contact_or_search", second.instruction_key)
    }

    @Test
    fun callMatchesDevanagariSpokenNameAndWidensToRow() {
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_call",
            appPackage = "com.whatsapp",
            rawNodes = whatsappHomeNodes(),
            localTargetName = "पापा",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(77, d.target_index)
        assertEquals("tap_name", d.instruction_key)
    }

    @Test
    fun searchScreenEmptyInputGuidesTypingEvenWithoutTargetName() {
        val nodes = listOf(
            node(15, id = "wds_toolbar_nav_button", desc = "Back", bounds = listOf(29, 80, 144, 195)),
            node(20, id = "search_input", hint = "Ask Meta AI or Search", editable = true, showingHint = true, bounds = listOf(144, 99, 1051, 176)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = nodes,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(20, d.target_index)
        assertEquals("type_search", d.instruction_key)
    }

    @Test
    fun whatsappOpenedOnUpdatesOrCallsTabGuidesToChatsTab() {
        val updatesTabNodes = listOf(
            node(5, id = "tab_chats", text = "Chats", desc = "Chats", bounds = listOf(0, 2150, 270, 2290)),
            node(6, id = "tab_updates", text = "Updates", desc = "Updates", bounds = listOf(270, 2150, 540, 2290)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = updatesTabNodes,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(5, d.target_index)
        assertEquals("tap_chats_tab", d.instruction_key)
    }

    // --- 3. Inside Real Samsung WhatsApp Chat Toolbar Tests ---

    private fun whatsappChatNodes() = listOf(
        node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
        node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
        node(19, id = "", desc = "Video call", bounds = listOf(752, 89, 868, 204)),
        node(20, id = "", desc = "Voice call", bounds = listOf(868, 89, 984, 204)),
        node(80, id = "video_play", desc = "Play video", bounds = listOf(450, 900, 560, 1010)),
        node(150, id = "input_attach_button", desc = "Attach", bounds = listOf(577, 2178, 693, 2293)),
        node(155, id = "voice_note_btn", desc = "Voice message", bounds = listOf(940, 2178, 1060, 2293)),
    )

    @Test
    fun insideChatPicksExactVideoCallButtonNotVideoMessage() {
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = whatsappChatNodes(),
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(19, d.target_index)
        assertEquals("tap_video_call", d.instruction_key)
    }

    @Test
    fun insideChatPicksVoiceCallButtonNeverMicVoiceMessage() {
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_call",
            appPackage = "com.whatsapp",
            rawNodes = whatsappChatNodes(),
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(20, d.target_index)
        assertEquals("tap_voice_call", d.instruction_key)
    }

    @Test
    fun groupChatWithoutCallIconGuidesBack() {
        val groupNodes = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(150, id = "input_attach_button", desc = "Attach", bounds = listOf(577, 2178, 693, 2293)),
            node(155, id = "voice_note_btn", desc = "Voice message", bounds = listOf(940, 2178, 1060, 2293)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = groupNodes,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(11, d.target_index)
        assertEquals("call_unavailable_back", d.instruction_key)
    }

    @Test
    fun midSlideToolbarTransitionWaitsInsteadOfFlashingCallUnavailable() {
        val slidingNodes = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(731, 89, 846, 204)),
            node(15, id = "conversation_contact", bounds = listOf(961, 80, 1483, 214)),
            node(95, id = "input_attach_button", desc = "Attach", bounds = listOf(577, 2178, 693, 2293)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = slidingNodes,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals("wait_transition", d.action)
    }

    // --- 4. Dialogs, Permission Popups, Accidental Gallery & Active VoIP Call ---

    @Test
    fun callConfirmationDialogPrioritizesCallOverCancelAndToolbar() {
        val dialogPlusChat = whatsappChatNodes() + listOf(
            node(201, id = "button2", text = "Cancel", bounds = listOf(200, 1200, 480, 1320)),
            node(202, id = "button1", text = "Call", bounds = listOf(520, 1200, 820, 1320)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = dialogPlusChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(202, d.target_index)
        assertEquals("confirm_call", d.instruction_key)
    }

    @Test
    fun permissionControllerDialogSelectsWhileUsingTheApp() {
        val permNodes = listOf(
            RawUiNode(0, "android.widget.Button", "com.android.permissioncontroller:id/permission_allow_foreground_only_button", "While using the app", "", "", false, false, true, false, false, false, listOf(80, 1400, 1000, 1540)),
            RawUiNode(1, "android.widget.Button", "com.android.permissioncontroller:id/permission_deny_button", "Don't allow", "", "", false, false, true, false, false, false, listOf(80, 1600, 1000, 1740)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.google.android.permissioncontroller",
            rawNodes = permNodes,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(0, d.target_index)
        assertEquals("allow_permission", d.instruction_key)
    }

    @Test
    fun accidentalAttachSheetDuringCallFlowGuidesBack() {
        val sheetOpenNodes = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(113, id = "pickfiletype_gallery_holder", desc = "Gallery", bounds = listOf(0, 1596, 270, 1729)),
        )
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_call",
            appPackage = "com.whatsapp",
            rawNodes = sheetOpenNodes,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(11, d.target_index)
        assertEquals("tap_back", d.instruction_key)
    }

    @Test
    fun activeVoipCallScreenEndsGuideSilentlyInsteadOfPickingEndCall() {
        val voipNodes = listOf(
            node(1, id = "call_status", text = "Ringing…", clickable = false, bounds = listOf(300, 220, 780, 300)),
            node(2, id = "mute_btn", desc = "Mute", bounds = listOf(200, 1950, 340, 2090)),
            node(3, id = "end_call_btn", desc = "End call", bounds = listOf(470, 1950, 610, 2090)),
        )
        assertTrue(OfflineFallbackEngine.isWhatsAppInCallScreen(voipNodes))
        assertFalse(OfflineFallbackEngine.isWhatsAppInCallScreen(whatsappChatNodes()))

        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_video_call",
            appPackage = "com.whatsapp",
            rawNodes = voipNodes,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertTrue(d.done)
        assertEquals(-1, d.target_index)
    }

    // --- 5. Privacy Scrubbing & AnyDesk Shield Guard ---

    @Test
    fun redactorPreservesCallButtonsWhileDroppingChatMessages() {
        val nodes = listOf(
            node(0, id = "", desc = "Video call", bounds = listOf(752, 89, 868, 204)),
            node(1, id = "", desc = "Voice call", bounds = listOf(868, 89, 984, 204)),
            node(2, id = "msg", text = "OTP is 482910", clickable = false, bounds = listOf(200, 600, 800, 700)),
        )
        val (payload, audit) = StrictAllowlistRedactor.scrub(
            goalIntent = "whatsapp_video_call",
            localTarget = "Papa",
            appPackage = "com.whatsapp",
            stepHint = "active",
            rawNodes = nodes,
        )
        assertEquals(2, payload.nodes.size)
        assertEquals("Video call", payload.nodes[0].label)
        assertEquals("Voice call", payload.nodes[1].label)
        assertEquals(1, audit.droppedNonInteractiveTexts)
    }

    @Test
    fun remoteAccessGuardDetectsScreenShareAppsAndIgnoresNormalApps() {
        assertEquals("AnyDesk", RemoteAccessGuard.identifyApp("com.anydesk.anydeskandroid"))
        assertEquals("TeamViewer QuickSupport", RemoteAccessGuard.identifyApp("com.teamviewer.quicksupport.market"))
        assertNull(RemoteAccessGuard.identifyApp("com.whatsapp"))
        assertNull(RemoteAccessGuard.identifyApp("com.betamode.app"))
    }

    // --- 6. WhatsApp Normal Message Workflow Edge Cases ---

    @Test
    fun whatsappMessageEmptyComposerPromptsTypeThenTypedShowsChatSendAboveKeyboard() {
        val emptyChat = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(140, id = "entry", text = "Message", hint = "Message", editable = true, showingHint = true, bounds = listOf(120, 2178, 700, 2290)),
            node(150, id = "input_attach_button", desc = "Attach", bounds = listOf(710, 2178, 820, 2290)),
            node(155, id = "voice_note_btn", desc = "Voice message", bounds = listOf(940, 2178, 1060, 2293)),
        )
        val step1 = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_message",
            appPackage = "com.whatsapp",
            rawNodes = emptyChat,
            localTargetName = "Rahul",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(140, step1.target_index)
        assertEquals("type_message", step1.instruction_key)

        val typedChatAboveKeyboard = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(140, id = "entry", text = "Namaste beta", hint = "Message", editable = true, showingHint = false, bounds = listOf(120, 1290, 780, 1405)),
            node(155, id = "send", desc = "Send", bounds = listOf(930, 1290, 1055, 1415)),
        )
        val step2 = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_message",
            appPackage = "com.whatsapp",
            rawNodes = typedChatAboveKeyboard,
            localTargetName = "Rahul",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(155, step2.target_index)
        assertEquals("send_message", step2.instruction_key)

        // Ensure typed message text is NEVER sent in StrictAllowlistRedactor
        val (payload, audit) = StrictAllowlistRedactor.scrub(
            goalIntent = "whatsapp_message",
            localTarget = "Rahul",
            appPackage = "com.whatsapp",
            stepHint = "active",
            rawNodes = typedChatAboveKeyboard,
        )
        val scrubbedEntry = payload.nodes.first { it.i == 140 }
        assertEquals("Message", scrubbedEntry.label)
        assertEquals(false, scrubbedEntry.isEmpty)
        assertTrue(audit.droppedTypedFields >= 1)
    }

    @Test
    fun whatsappMessageNeverPicksMetaAiSendAndHandlesReadOnlyAttachAndSlide() {
        // Real Samsung WhatsApp Search screen with top toolbar `search_meta_ai_input_send_button` & `id=send` at y=90..185
        val searchScreen = listOf(
            node(15, id = "wds_toolbar_nav_button", desc = "Back", bounds = listOf(29, 80, 144, 195)),
            node(20, id = "search_input", text = "Rahul", hint = "Ask Meta AI or Search", editable = true, showingHint = false, bounds = listOf(144, 99, 830, 176)),
            node(21, id = "search_meta_ai_input_send_button", bounds = listOf(830, 90, 1041, 185)),
            node(22, id = "send", text = "Ask", bounds = listOf(830, 90, 1041, 185)),
            node(28, id = "contact_row_container", bounds = listOf(0, 305, 1080, 487)),
            node(30, id = "contact_photo", desc = "Rahul picture", bounds = listOf(24, 333, 148, 457)),
        )
        val fromSearch = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_message",
            appPackage = "com.whatsapp",
            rawNodes = searchScreen,
            localTargetName = "Rahul",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(28, fromSearch.target_index)
        assertEquals("tap_name", fromSearch.instruction_key)

        // Read-only group (no composer `entry`) -> Back
        val readOnlyGroup = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(40, id = "read_only_notice", text = "Only admins can send messages", clickable = false, bounds = listOf(80, 2180, 1000, 2260)),
        )
        val ro = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_message",
            appPackage = "com.whatsapp",
            rawNodes = readOnlyGroup,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(11, ro.target_index)
        assertEquals("message_unavailable_back", ro.instruction_key)

        // Accidental attach sheet -> Back
        val sheetNodes = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(113, id = "pickfiletype_gallery_holder", desc = "Gallery", bounds = listOf(0, 1596, 270, 1729)),
        )
        val sheet = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_message",
            appPackage = "com.whatsapp",
            rawNodes = sheetNodes,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(11, sheet.target_index)
        assertEquals("tap_back", sheet.instruction_key)

        // Mid-slide toolbar -> wait_transition
        val sliding = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(731, 89, 846, 204)),
            node(15, id = "conversation_contact", bounds = listOf(961, 80, 1483, 214)),
            node(140, id = "entry", hint = "Message", editable = true, showingHint = true, bounds = listOf(120, 2178, 700, 2290)),
        )
        assertEquals(
            "wait_transition",
            OfflineFallbackEngine.decide(
                goalIntent = "whatsapp_message",
                appPackage = "com.whatsapp",
                rawNodes = sliding,
                localTargetName = null,
                suppressedIndices = emptySet(),
                photoWasPicked = false,
            ).action,
        )
    }

    // --- 7. WhatsApp Voice Record & Send Workflow Edge Cases ---

    @Test
    fun whatsappVoiceMsgHandlesIdleDraftPauseTrashTypedTextAndPermission() {
        val idleChat = whatsappChatNodes() + listOf(
            node(140, id = "entry", text = "Message", hint = "Message", editable = true, showingHint = true, bounds = listOf(120, 2178, 560, 2290)),
        )
        val idle = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = idleChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(155, idle.target_index)
        assertEquals("record_voice_msg", idle.instruction_key)

        // After cancelling a draft, guide prompts recording again
        val afterCancel = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = idleChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
            voiceDraftCancelled = true,
        )
        assertEquals(155, afterCancel.target_index)
        assertEquals("record_voice_again", afterCancel.instruction_key)

        // Locked recording / draft with Trash + Send -> ALWAYS picks Send, never Trash
        val lockedDraft = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(160, id = "voice_note_trash", desc = "Delete voice message", bounds = listOf(40, 2150, 160, 2270)),
            node(161, id = "voice_note_send", desc = "Send voice message", bounds = listOf(930, 2150, 1050, 2270)),
        )
        val draftSend = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = lockedDraft,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
            voiceRecordingActive = true,
        )
        assertEquals(161, draftSend.target_index)
        assertEquals("send_voice_msg", draftSend.instruction_key)

        // Active recording with only Pause/Stop -> stop_voice_record
        val recordingOnlyPause = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(160, id = "voice_note_trash", desc = "Delete voice message", bounds = listOf(40, 2150, 160, 2270)),
            node(162, id = "voice_note_pause", desc = "Pause recording", bounds = listOf(480, 2150, 600, 2270)),
        )
        val pause = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = recordingOnlyPause,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
            voiceRecordingActive = true,
        )
        assertEquals(162, pause.target_index)
        assertEquals("stop_voice_record", pause.instruction_key)

        // Text typed in composer hides mic button -> clear_text_for_voice
        val typedTextChat = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(140, id = "entry", text = "Hello", hint = "Message", editable = true, showingHint = false, bounds = listOf(120, 1290, 780, 1405)),
            node(155, id = "send", desc = "Send", bounds = listOf(930, 1290, 1055, 1415)),
        )
        val clearText = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = typedTextChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(140, clearText.target_index)
        assertEquals("clear_text_for_voice", clearText.instruction_key)

        // Mic permission dialog -> allow_permission
        val micPerm = listOf(
            RawUiNode(0, "android.widget.Button", "com.android.permissioncontroller:id/permission_allow_foreground_only_button", "While using the app", "", "", false, false, true, false, false, false, listOf(80, 1400, 1000, 1540)),
            RawUiNode(1, "android.widget.Button", "com.android.permissioncontroller:id/permission_deny_button", "Don't allow", "", "", false, false, true, false, false, false, listOf(80, 1600, 1000, 1740)),
        )
        val perm = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.google.android.permissioncontroller",
            rawNodes = micPerm,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(0, perm.target_index)
        assertEquals("allow_permission", perm.instruction_key)
    }

    // --- 8. Contacts Search & Normal Call Workflow Edge Cases ---

    private fun samsungContactsNode(
        index: Int,
        id: String = "",
        text: String = "",
        desc: String = "",
        hint: String = "",
        clickable: Boolean = true,
        editable: Boolean = false,
        showingHint: Boolean = false,
        descendantLabel: String = "",
        bounds: List<Int> = listOf(24, 1258, 1056, 1395),
    ) = RawUiNode(
        index = index,
        className = if (editable) "android.widget.EditText" else "android.view.ViewGroup",
        resourceId = if (id.isNotBlank()) "com.samsung.android.app.contacts:id/$id" else "",
        text = text,
        contentDescription = desc,
        hintText = hint,
        isShowingHintText = showingHint,
        isFocused = false,
        isClickable = clickable,
        isEditable = editable,
        isScrollable = false,
        isPassword = false,
        bounds = bounds,
        descendantLabel = descendantLabel,
    )

    @Test
    fun contactsCallHighlightsSearchFirstCyclesRowMatchesDescendantAndRedactsOthers() {
        val listNodes = listOf(
            samsungContactsNode(36, id = "menu_create_contact", desc = "Create contact", bounds = listOf(763, 604, 859, 758)),
            samsungContactsNode(37, id = "menu_search", desc = "Search", bounds = listOf(859, 604, 955, 758)),
            samsungContactsNode(61, id = "container_contact_list_item_content", descendantLabel = "Papa", bounds = listOf(24, 1258, 1056, 1395)),
            samsungContactsNode(71, id = "container_contact_list_item_content", descendantLabel = "Ramesh Uncle", bounds = listOf(24, 1443, 1056, 1580)),
        )

        // No target spoken -> highlights Search (never Create contact) and cycles to row #1 on Next
        val first = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = listNodes,
            localTargetName = null,
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(37, first.target_index)
        assertEquals("tap_search", first.instruction_key)

        val second = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = listNodes,
            localTargetName = null,
            suppressedIndices = setOf(37),
            photoWasPicked = false,
        )
        assertEquals(61, second.target_index)
        assertEquals("pick_contact_call", second.instruction_key)

        // Spoken target Devanagari "पापा" matches child TextView `descendantLabel = "Papa"`
        val matched = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = listNodes,
            localTargetName = "पापा",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(61, matched.target_index)
        assertEquals("tap_name", matched.instruction_key)

        // Privacy redactor tags Papa as [TARGET_MATCH] and drops Ramesh Uncle as [OTHER_CONTACT]
        val (payload, audit) = StrictAllowlistRedactor.scrub(
            goalIntent = "call_contact",
            localTarget = "पापा",
            appPackage = "com.samsung.android.app.contacts",
            stepHint = "active",
            rawNodes = listNodes,
        )
        assertEquals("button", payload.nodes.first { it.i == 36 }.role)
        assertEquals("Create contact", payload.nodes.first { it.i == 36 }.label)
        assertEquals("[TARGET_MATCH]", payload.nodes.first { it.i == 61 }.label)
        assertEquals("[OTHER_CONTACT]", payload.nodes.first { it.i == 71 }.label)
        assertEquals(1, audit.droppedContactNames)
    }

    @Test
    fun contactsCallHandlesDetailsSimChooserInCallNoNumberNoResultsAndTabSwitch() {
        // Contact details -> picks Call button, never Edit/Delete/Video/WhatsApp
        val details = listOf(
            samsungContactsNode(10, id = "menu_edit", desc = "Edit", bounds = listOf(100, 1900, 260, 2050)),
            samsungContactsNode(11, id = "menu_delete", desc = "Delete", bounds = listOf(300, 1900, 460, 2050)),
            samsungContactsNode(12, id = "wa_call", desc = "WhatsApp voice call", bounds = listOf(200, 1100, 900, 1220)),
            samsungContactsNode(13, id = "video_call_btn", desc = "Video call", bounds = listOf(520, 820, 680, 960)),
            samsungContactsNode(14, id = "detail_call_button", desc = "Call", bounds = listOf(220, 820, 380, 960)),
        )
        val callPick = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = details,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(14, callPick.target_index)
        assertEquals("tap_phone_call", callPick.instruction_key)

        // Dual-SIM dialog -> SIM 1
        val simDialog = listOf(
            samsungContactsNode(1, id = "sim1_row", descendantLabel = "SIM 1", bounds = listOf(120, 1100, 960, 1250)),
            samsungContactsNode(2, id = "sim2_row", descendantLabel = "SIM 2", bounds = listOf(120, 1270, 960, 1420)),
        )
        val simPick = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.android.telecom",
            rawNodes = simDialog,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(1, simPick.target_index)
        assertEquals("select_sim", simPick.instruction_key)

        // Active InCallUI -> quiet done, never End Call
        val inCallNodes = listOf(
            RawUiNode(1, "android.widget.Button", "com.samsung.android.incallui:id/end_call_btn", "", "End call", "", false, false, true, false, false, false, listOf(450, 1900, 630, 2080)),
        )
        assertTrue(OfflineFallbackEngine.isPhoneInCallScreen("com.samsung.android.incallui", inCallNodes))
        val done = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.incallui",
            rawNodes = inCallNodes,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertTrue(done.done)
        assertEquals(-1, done.target_index)

        // Contact details with NO phone number -> contact_no_number_back
        val noNumberDetails = listOf(
            samsungContactsNode(1, id = "home", desc = "Navigate up", bounds = listOf(0, 80, 120, 200)),
            samsungContactsNode(2, id = "detail_edit", desc = "Edit", bounds = listOf(400, 1900, 600, 2040)),
        )
        val noNum = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = noNumberDetails,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(1, noNum.target_index)
        assertEquals("contact_no_number_back", noNum.instruction_key)

        // Empty search "No results" -> no_contact_found
        val emptySearch = listOf(
            samsungContactsNode(5, id = "search_src_text", text = "Zzzzz", editable = true, bounds = listOf(140, 90, 920, 180)),
            samsungContactsNode(9, id = "empty_text", text = "No results", clickable = false, bounds = listOf(200, 600, 880, 700)),
        )
        val noRes = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.app.contacts",
            rawNodes = emptySearch,
            localTargetName = "Zzzzz",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(5, noRes.target_index)
        assertEquals("no_contact_found", noRes.instruction_key)

        // Dialer opened on Recents/Keypad -> switches to Contacts tab
        val dialerTabs = listOf(
            samsungContactsNode(2, id = "tab_recents", text = "Recents", bounds = listOf(360, 2150, 720, 2290)),
            samsungContactsNode(3, id = "tab_contacts", text = "Contacts", bounds = listOf(720, 2150, 1080, 2290)),
        )
        val tabSwitch = OfflineFallbackEngine.decide(
            goalIntent = "call_contact",
            appPackage = "com.samsung.android.dialer",
            rawNodes = dialerTabs,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
        )
        assertEquals(3, tabSwitch.target_index)
        assertEquals("tap_contacts_tab", tabSwitch.instruction_key)
    }

    // --- 9. Groq Response Validation & Offline Fallback Safety Guard ---

    @Test
    fun validateGroqDecisionRejectsUnsafeAndStaleDecisionsAndAcceptsSafeOnes() {
        val mixedChat = whatsappChatNodes() + listOf(
            node(140, id = "entry", text = "Message", hint = "Message", editable = true, showingHint = true, bounds = listOf(120, 2178, 700, 2290)),
            node(160, id = "voice_note_trash", desc = "Delete voice message", bounds = listOf(40, 2150, 160, 2270)),
            node(161, id = "search_meta_ai_input_send_button", bounds = listOf(830, 90, 1041, 185)),
            node(162, id = "send", text = "Ask", bounds = listOf(830, 90, 1041, 185)),
            node(170, id = "end_call_btn", desc = "End call", bounds = listOf(470, 1950, 610, 2090)),
        )

        // Null / wrong_screen / out-of-range / suppressed / premature done
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", null, mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(140, "wrong_screen", "tap_here", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(999, "tap", "tap_here", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(140, "type_hint", "type_message", false), mixedChat, setOf(140), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(-1, "done", "done", true), mixedChat, emptySet(), "com.whatsapp", allowDone = false))

        // Unsafe targets rejected
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(155, "tap", "send_message", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(161, "tap", "send_message", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(162, "tap", "send_message", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_message", GuideDecision(150, "tap", "send_message", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_voice_msg", GuideDecision(160, "tap", "send_voice_msg", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_video_call", GuideDecision(155, "tap", "tap_video_call", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("whatsapp_video_call", GuideDecision(170, "tap", "tap_video_call", false), mixedChat, emptySet(), "com.whatsapp", allowDone = false))

        // Contacts safety guards
        val contactsEdit = listOf(
            samsungContactsNode(36, id = "menu_create_contact", desc = "Create contact"),
            samsungContactsNode(40, id = "menu_edit", desc = "Edit"),
            samsungContactsNode(43, id = "nameEdit", text = "Papa", hint = "Name", editable = true),
            samsungContactsNode(59, id = "phoneEdit", text = "12", hint = "Phone", editable = true),
            samsungContactsNode(90, id = "menu_done", text = "Save"),
        )
        assertNull(OfflineFallbackEngine.validateGroqDecision("call_contact", GuideDecision(36, "tap", "tap_name", false), contactsEdit, emptySet(), "com.samsung.android.app.contacts", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("call_contact", GuideDecision(40, "tap", "tap_phone_call", false), contactsEdit, emptySet(), "com.samsung.android.app.contacts", allowDone = false))
        assertNull(OfflineFallbackEngine.validateGroqDecision("save_contact", GuideDecision(90, "tap", "save_contact", false), contactsEdit, emptySet(), "com.samsung.android.app.contacts", allowDone = false))

        // Contradictory done=true while allowDone=false is rejected so offline fallback takes over
        assertNull(
            OfflineFallbackEngine.validateGroqDecision(
                "whatsapp_message",
                GuideDecision(140, "type_hint", "type_message", true),
                mixedChat,
                emptySet(),
                "com.whatsapp",
                allowDone = false,
            ),
        )

        // Valid safe decision with done=false passes
        val ok = OfflineFallbackEngine.validateGroqDecision(
            "whatsapp_message",
            GuideDecision(140, "type_hint", "type_message", false),
            mixedChat,
            emptySet(),
            "com.whatsapp",
            allowDone = false,
        )
        assertEquals(140, ok?.target_index)
        assertEquals(false, ok?.done)
    }

    // --- 10. Real Samsung SM_E156B Log Regressions (21:13-21:17 Logcat) ---

    @Test
    fun voiceMsgUsesBottomRightMicSlotNeverPlayBubbleAndSupportsLongClickableMic() {
        // Exact 21:16:24 live Samsung WhatsApp chat: input_layout ends at x=923, old bubble has `control_btn` "Play voice message"
        val realSamsungChat = listOf(
            node(11, id = "whatsapp_toolbar_home", desc = "Back", bounds = listOf(0, 89, 115, 204)),
            node(15, id = "conversation_contact", bounds = listOf(230, 80, 752, 214)),
            node(19, id = "", desc = "Video call", bounds = listOf(752, 89, 868, 204)),
            node(20, id = "", desc = "Voice call", bounds = listOf(868, 89, 984, 204)),
            node(118, id = "control_btn", desc = "Play voice message", bounds = listOf(422, 2009, 552, 2139)),
            node(131, id = "input_layout", bounds = listOf(19, 2178, 923, 2294)),
            node(134, id = "entry", text = "Message", editable = true, showingHint = false, bounds = listOf(134, 2196, 577, 2274)),
            node(135, id = "input_attach_button", desc = "Attach", bounds = listOf(577, 2178, 693, 2293)),
            node(138, id = "camera_btn", desc = "Camera", bounds = listOf(808, 2178, 923, 2293)),
        )
        assertFalse(OfflineFallbackEngine.isWhatsAppVoiceRecordingActive(realSamsungChat))
        val d = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = realSamsungChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
            screenWidth = 1080,
        )
        // Must NEVER pick [118] "Play voice message"; uses synthetic corner mic rect (-2)
        assertEquals(-2, d.target_index)
        assertEquals("record_voice_msg", d.instruction_key)
        assertEquals(listOf(937, 2178, 1053, 2294), OfflineFallbackEngine.computeWhatsAppMicFallbackRect(realSamsungChat, 1080))

        // Long-clickable-only explicit mic node in bottom-right corner is picked directly
        val longClickChat = realSamsungChat + RawUiNode(
            index = 139,
            className = "android.widget.ImageButton",
            resourceId = "com.whatsapp:id/voice_note_btn",
            text = "",
            contentDescription = "Voice message",
            hintText = "",
            isShowingHintText = false,
            isFocused = false,
            isClickable = false,
            isEditable = false,
            isScrollable = false,
            isPassword = false,
            bounds = listOf(940, 2178, 1060, 2293),
            isLongClickable = true,
        )
        val d2 = OfflineFallbackEngine.decide(
            goalIntent = "whatsapp_voice_msg",
            appPackage = "com.whatsapp",
            rawNodes = longClickChat,
            localTargetName = "Papa",
            suppressedIndices = emptySet(),
            photoWasPicked = false,
            screenWidth = 1080,
        )
        assertEquals(139, d2.target_index)
        assertEquals("record_voice_msg", d2.instruction_key)
    }

    @Test
    fun accidentalWhatsAppSelectionBarDeleteDialogPhotosFilterAndContactsExpandCall() {
        // 21:16:28 message multi-select mode (`action_mode_close_button`) -> Back
        val selectionMode = listOf(
            node(153, id = "action_mode_close_button", desc = "Back", bounds = listOf(0, 89, 134, 204)),
            node(158, id = "", desc = "Star message", bounds = listOf(520, 89, 636, 204)),
            node(160, id = "", desc = "Delete", bounds = listOf(752, 89, 868, 204)),
        )
        val selExit = OfflineFallbackEngine.decide("whatsapp_voice_msg", "com.whatsapp", selectionMode, null, emptySet(), false)
        assertEquals(153, selExit.target_index)
        assertEquals("tap_back", selExit.instruction_key)

        // 21:14:44 "Delete media?" dialog -> Cancel (`button3`)
        val deleteDialog = listOf(
            node(14, id = "delete_media_checkbox", text = "Also delete media received in this chat from the device gallery", bounds = listOf(143, 1021, 937, 1107)),
            node(17, id = "button1", text = "Delete for everyone", bounds = listOf(551, 1141, 936, 1256)),
            node(19, id = "button3", text = "Cancel", bounds = listOf(744, 1371, 937, 1486)),
        )
        val cancelDelete = OfflineFallbackEngine.decide("send_photo", "com.whatsapp", deleteDialog, null, emptySet(), false)
        assertEquals(19, cancelDelete.target_index)
        assertEquals("tap_back", cancelDelete.instruction_key)

        // 21:14:01 / 21:14:03 accidental Photos filter search -> Clear
        val photosFilter = listOf(
            node(15, id = "wds_toolbar_nav_button", desc = "Back", bounds = listOf(29, 80, 144, 195)),
            node(20, id = "type_token", text = "Photos", bounds = listOf(144, 80, 365, 195)),
            node(21, id = "search_input", text = "Papa", editable = true, bounds = listOf(384, 99, 844, 176)),
            node(22, id = "search_clear_btn", desc = "Clear", bounds = listOf(916, 80, 1032, 195)),
            node(29, id = "search_message_grid_result", bounds = listOf(0, 301, 356, 658)),
        )
        val exitFilter = OfflineFallbackEngine.decide("send_photo", "com.whatsapp", photosFilter, null, emptySet(), false)
        assertEquals(22, exitFilter.target_index)
        assertEquals("tap_back", exitFilter.instruction_key)

        // 21:17:23 Samsung Contacts inline expanded row `expand_item_call` desc='Call, Button'
        val expandedContact = listOf(
            samsungContactsNode(31, id = "container_contact_list_item_content", descendantLabel = "Papa", bounds = listOf(24, 367, 1056, 507)),
            samsungContactsNode(45, id = "expand_item_call", desc = "Call, Button", bounds = listOf(173, 621, 279, 751)),
            samsungContactsNode(47, id = "expand_item_msg", desc = "Message, Button", bounds = listOf(382, 621, 488, 751)),
            samsungContactsNode(49, id = "expand_item_vcall", desc = "Video call, Button", bounds = listOf(592, 621, 698, 751)),
        )
        val expandCall = OfflineFallbackEngine.decide("call_contact", "com.samsung.android.app.contacts", expandedContact, null, emptySet(), false)
        assertEquals(45, expandCall.target_index)
        assertEquals("tap_phone_call", expandCall.instruction_key)

        // 21:15:08 empty splash frame -> wait_transition instead of wrong_screen
        val splashNodes = listOf(
            samsungContactsNode(0, id = "root", clickable = false, bounds = listOf(0, 0, 1080, 2340)),
        )
        assertEquals("wait_transition", OfflineFallbackEngine.decide("save_contact", "com.samsung.android.app.contacts", splashNodes, null, emptySet(), false).action)
    }
}

