package com.betamode.app

import com.betamode.app.privacy.RawUiNode
import com.betamode.app.safety.GeneralHelperAuditStore
import com.betamode.app.safety.GeneralHelperSafetyLayer
import com.betamode.app.safety.ScreenBlockReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneralHelperSafetyLayerTest {

    private fun n(
        index: Int,
        pkg: String = "com.example.app",
        cls: String = "android.widget.Button",
        id: String = "",
        text: String = "",
        desc: String = "",
        hint: String = "",
        clickable: Boolean = true,
        editable: Boolean = false,
        checkable: Boolean = false,
        password: Boolean = false,
        longClickable: Boolean = false,
        descendantLabel: String = "",
        bounds: List<Int> = listOf(0, 100, 500, 220),
    ) = RawUiNode(
        index = index,
        className = cls,
        resourceId = if (id.isNotBlank()) "$pkg:id/$id" else "",
        text = text,
        contentDescription = desc,
        hintText = hint,
        isClickable = clickable,
        isEditable = editable,
        isScrollable = false,
        isPassword = password,
        bounds = bounds,
        isCheckable = checkable,
        descendantLabel = descendantLabel,
        isLongClickable = longClickable,
    )

    @Test
    fun refusesBankingUpiSmsAndPasswordManagerApps() {
        val blocked = listOf(
            "com.phonepe.app",
            "net.one97.paytm",
            "com.google.android.apps.nbu.paisa.user",
            "in.org.npci.upiapp",
            "com.sbi.lotusintouch",
            "com.samsung.android.messaging",
            "com.google.android.apps.messaging",
            "com.samsung.android.samsungpass",
            "com.x8bit.bitwarden",
            "com.google.android.apps.authenticator2",
            "com.digilocker.android",
        )
        for (pkg in blocked) {
            val res = GeneralHelperSafetyLayer.buildSafePayload(pkg, listOf(n(0, pkg = pkg, text = "Search")))
            assertTrue("Expected blocked for $pkg", res.isBlocked)
            assertEquals(ScreenBlockReason.SENSITIVE_APP, res.blockedReason)
            assertNull(res.payload)
            assertEquals("", res.exactJsonPayload)
        }
    }

    @Test
    fun refusesPasswordFieldsAndOtpCvvPinPaymentScreensInEnglishAndHindi() {
        val pwdScreen = listOf(
            n(0, text = "Settings"),
            n(1, cls = "android.widget.EditText", editable = true, password = true, hint = "Account"),
        )
        val pwdRes = GeneralHelperSafetyLayer.buildSafePayload("com.example.browser", pwdScreen)
        assertTrue(pwdRes.isBlocked)
        assertEquals(ScreenBlockReason.PASSWORD_FIELD, pwdRes.blockedReason)

        val sensitiveTexts = listOf(
            "Enter OTP sent to your phone",
            "CVV",
            "Enter 4-digit PIN",
            "Card number",
            "Proceed to pay",
            "कृपया ओटीपी दर्ज करें",
            "अपना पिन डालें",
            "सीवीवी",
            "भुगतान करें",
        )
        for (text in sensitiveTexts) {
            val screen = listOf(
                n(0, text = "Back"),
                n(1, text = text, clickable = false),
            )
            val res = GeneralHelperSafetyLayer.buildSafePayload("com.example.shop", screen)
            assertTrue("Expected block for '$text'", res.isBlocked)
            assertEquals(ScreenBlockReason.OTP_CVV_PIN_PAYMENT_SCREEN, res.blockedReason)
            assertEquals("", res.exactJsonPayload)
        }
    }

    @Test
    fun neverOffersBannedControlsInEnglishOrHindi() {
        val bannedNodes = listOf(
            n(0, text = "Pay"),
            n(1, text = "Buy"),
            n(2, text = "Order"),
            n(3, text = "Delete"),
            n(4, text = "Uninstall"),
            n(5, text = "Install"),
            n(6, text = "Allow"),
            n(7, text = "Grant"),
            n(8, text = "Send money"),
            n(9, text = "भुगतान"),
            n(10, text = "खरीदें"),
            n(11, text = "ऑर्डर"),
            n(12, text = "डिलीट"),
            n(13, text = "हटाएं"),
            n(14, text = "अनइंस्टॉल"),
            n(15, text = "इंस्टॉल"),
            n(16, text = "अनुमति"),
            n(17, text = "पैसे भेजें"),
            n(18, id = "permission_allow_button", text = "Next"),
            n(19, id = "delete_btn", desc = "Menu"),
            // Safe control that MUST survive
            n(20, text = "Search"),
        )
        val res = GeneralHelperSafetyLayer.buildSafePayload("com.example.app", bannedNodes)
        assertFalse(res.isBlocked)
        assertEquals(1, res.payload!!.controls.size)
        assertEquals("Search", res.payload!!.controls[0].label)
        assertEquals(20, res.droppedBanned)
    }

    @Test
    fun dropsMessagesTypedTextListContentNamesNumbersAndUnknownLabels() {
        val leakyNodes = listOf(
            n(0, cls = "android.widget.EditText", editable = true, text = "Secret message to Rahul"),
            n(1, clickable = false, text = "Your balance is 50000"),
            n(2, text = "Rahul Sharma"),
            n(3, text = "+91 9876543210"),
            n(4, text = "07:30"),
            n(5, text = "user@example.com"),
            n(6, text = "Visit https://evil.example"),
            n(7, descendantLabel = "Dinner at pizza place tomorrow"),
            n(8, text = "Connections"),
            n(9, cls = "android.widget.Switch", checkable = true, text = "Wi-Fi"),
        )
        val res = GeneralHelperSafetyLayer.buildSafePayload("com.android.settings", leakyNodes)
        assertFalse(res.isBlocked)
        val labels = res.payload!!.controls.map { it.label }
        assertEquals(listOf("Connections", "Wi-Fi"), labels)
        assertEquals("switch", res.payload!!.controls[1].role)
        assertFalse(res.exactJsonPayload.contains("Rahul"))
        assertFalse(res.exactJsonPayload.contains("Secret"))
        assertFalse(res.exactJsonPayload.contains("9876543210"))
        assertFalse(res.exactJsonPayload.contains("07:30"))
        assertFalse(res.exactJsonPayload.contains("example.com"))
        assertFalse(res.exactJsonPayload.contains("pizza"))
        assertEquals(1, res.droppedInputs)
        assertEquals(1, res.droppedNonInteractiveOrText)
    }

    @Test
    fun capsAtAtMost30ControlsAndRecordsNotSentInAuditStore() {
        val safeLabels = listOf(
            "Search", "Back", "Close", "Cancel", "Done", "Next", "Previous", "Menu",
            "Settings", "Home", "Share", "Save", "Add", "Create", "Edit", "Refresh",
            "Retry", "Clear", "Reset", "Help", "Info", "About", "Filter", "Sort",
            "Tabs", "History", "Downloads", "Open", "Start", "Stop", "Pause", "Resume",
            "Play", "Mute", "Volume",
        )
        val manyNodes = safeLabels.mapIndexed { idx, label -> n(idx, text = label) }
        val res = GeneralHelperSafetyLayer.buildSafePayload("com.android.settings", manyNodes)
        assertFalse(res.isBlocked)
        assertEquals(30, res.payload!!.controls.size)
        assertEquals(5, res.droppedDuplicatesOrCap)

        // Exact JSON must contain ALL 30 controls with zero truncation
        assertTrue(res.exactJsonPayload.contains(""""n":30"""))
        assertFalse(res.exactJsonPayload.contains("..."))

        GeneralHelperAuditStore.recordPreparedPayload("com.android.settings", res, wasSentToCloud = false)
        val snap = GeneralHelperAuditStore.snapshot.value
        assertFalse(snap.wasSentToCloud)
        assertEquals(res.exactJsonPayload, snap.exactJsonPayload)
        assertEquals(30, snap.controlCount)
    }

    @Test
    fun producesCleanPayloadsForMadeUpSettingsClockAndMapsScreens() {
        val settings = listOf(
            n(0, pkg = "com.android.settings", id = "menu_search", desc = "Search", cls = "android.widget.ImageButton"),
            n(1, pkg = "com.android.settings", descendantLabel = "Connections"),
            n(2, pkg = "com.android.settings", descendantLabel = "Sound"),
            n(3, pkg = "com.android.settings", descendantLabel = "Display"),
            n(4, pkg = "com.android.settings", descendantLabel = "Battery"),
        )
        val sRes = GeneralHelperSafetyLayer.buildSafePayload("com.android.settings", settings)
        assertEquals(listOf("Search", "Connections", "Sound", "Display", "Battery"), sRes.payload!!.controls.map { it.label })

        val clock = listOf(
            n(0, pkg = "com.sec.android.app.clockpackage", id = "tab_alarm", text = "Alarm"),
            n(1, pkg = "com.sec.android.app.clockpackage", id = "tab_world", text = "World clock"),
            n(2, pkg = "com.sec.android.app.clockpackage", id = "tab_stopwatch", text = "Stopwatch"),
            n(3, pkg = "com.sec.android.app.clockpackage", id = "tab_timer", text = "Timer"),
            n(4, pkg = "com.sec.android.app.clockpackage", id = "add_alarm", desc = "Add alarm"),
            n(5, pkg = "com.sec.android.app.clockpackage", text = "06:30"),
        )
        val cRes = GeneralHelperSafetyLayer.buildSafePayload("com.sec.android.app.clockpackage", clock)
        assertEquals(listOf("Alarm", "World clock", "Stopwatch", "Timer", "Add alarm"), cRes.payload!!.controls.map { it.label })

        val maps = listOf(
            n(0, pkg = "com.google.android.apps.maps", id = "tab_explore", text = "Explore"),
            n(1, pkg = "com.google.android.apps.maps", id = "tab_you", text = "You"),
            n(2, pkg = "com.google.android.apps.maps", id = "tab_contribute", text = "Contribute"),
            n(3, pkg = "com.google.android.apps.maps", id = "directions_btn", desc = "Directions"),
            n(4, pkg = "com.google.android.apps.maps", id = "layers_btn", desc = "Layers"),
            n(5, pkg = "com.google.android.apps.maps", text = "Home 221B Baker St"),
        )
        val mRes = GeneralHelperSafetyLayer.buildSafePayload("com.google.android.apps.maps", maps)
        assertEquals(listOf("Explore", "You", "Contribute", "Directions", "Layers"), mRes.payload!!.controls.map { it.label })

        println("SETTINGS_PAYLOAD=${sRes.exactJsonPayload}")
        println("CLOCK_PAYLOAD=${cRes.exactJsonPayload}")
        println("MAPS_PAYLOAD=${mRes.exactJsonPayload}")
    }
}

