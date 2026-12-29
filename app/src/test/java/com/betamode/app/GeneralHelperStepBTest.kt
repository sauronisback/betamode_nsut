package com.betamode.app

import com.betamode.app.privacy.RawUiNode
import com.betamode.app.safety.GeneralHelperChoice
import com.betamode.app.safety.GeneralHelperGroqClient
import com.betamode.app.safety.GeneralHelperPayload
import com.betamode.app.safety.GeneralHelperSafetyLayer
import com.betamode.app.safety.GeneralHelperSession
import com.betamode.app.safety.GeneralHelperStopReason
import com.betamode.app.safety.NotSureReason
import com.betamode.app.safety.SafeUiControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeneralHelperStepBTest {

    @Before
    fun resetSession() {
        GeneralHelperSession.stop()
    }

    private fun node(
        index: Int,
        className: String = "android.widget.Button",
        resourceId: String = "",
        text: String = "",
        desc: String = "",
        hint: String = "",
        isShowingHint: Boolean = false,
        isClickable: Boolean = true,
        isEditable: Boolean = false,
        isPassword: Boolean = false,
    ) = RawUiNode(
        index = index,
        className = className,
        resourceId = resourceId,
        text = text,
        contentDescription = desc,
        hintText = hint,
        isShowingHintText = isShowingHint,
        isFocused = false,
        isClickable = isClickable,
        isEditable = isEditable,
        isScrollable = false,
        isPassword = isPassword,
        bounds = listOf(0, 100 * index, 500, 100 * index + 80),
    )

    @Test
    fun scrubGoalAcceptsSafeGoalsAndRejectsNamesNumbersEmailsBanned() {
        assertEquals("alarm lagana hai", GeneralHelperSafetyLayer.scrubGoal("alarm lagana hai"))
        assertEquals("stopwatch chalao", GeneralHelperSafetyLayer.scrubGoal("stopwatch chalao"))
        assertEquals("Wi-Fi ki settings", GeneralHelperSafetyLayer.scrubGoal("Wi-Fi ki settings"))
        assertEquals("Maps mein rasta dikhao", GeneralHelperSafetyLayer.scrubGoal("Maps mein rasta dikhao"))
        assertEquals("अलार्म लगाना है", GeneralHelperSafetyLayer.scrubGoal("अलार्म लगाना है"))

        assertNull(GeneralHelperSafetyLayer.scrubGoal("Rahul ko alarm lagao"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("email user@example.com"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("otp 123456"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("order pizza"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("delete photos"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("9876543210"))
        assertNull(GeneralHelperSafetyLayer.scrubGoal(""))
        assertNull(GeneralHelperSafetyLayer.scrubGoal("   "))
    }

    @Test
    fun isAlarmGeneralHelperRequestOnlyMatchesCleanAlarmPhrases() {
        assertTrue(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("alarm lagana hai"))
        assertTrue(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("अलार्म लगाना है"))
        assertTrue(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("अलार्म लगाओ"))

        assertFalse(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("Rahul ko call lagao"))
        assertFalse(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("alarm call whatsapp"))
        assertFalse(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("alarm photo bhejo"))
        assertFalse(GeneralHelperSafetyLayer.isAlarmGeneralHelperRequest("Maps mein rasta dikhao"))
    }

    @Test
    fun safeSearchBoxEmitsPlaceholderWithNoInnerTextAndDropsNonSearchInput() {
        val nodes = listOf(
            node(
                index = 0,
                className = "android.widget.EditText",
                resourceId = "com.android.settings:id/search_src_text",
                text = "my secret home wifi password123",
                hint = "Search settings",
                isShowingHint = false,
                isEditable = true,
            ),
            node(
                index = 1,
                className = "android.widget.EditText",
                resourceId = "com.example:id/note_body",
                text = "Private message to Rahul",
                hint = "Write a note",
                isShowingHint = false,
                isEditable = true,
            ),
            node(
                index = 2,
                text = "Display",
            ),
        )

        val result = GeneralHelperSafetyLayer.buildSafePayload(
            appPackage = "com.android.settings",
            rawNodes = nodes,
            scrubbedGoal = "Wi-Fi ki settings",
        )

        assertFalse(result.isBlocked)
        val payload = result.payload!!
        assertEquals("Wi-Fi ki settings", payload.goal)
        assertEquals(2, payload.controls.size)
        assertEquals(SafeUiControl(1, "search_box", "SEARCH_BOX"), payload.controls[0])
        assertEquals(SafeUiControl(2, "button", "Display"), payload.controls[1])
        assertEquals(2, result.droppedInputs) // typed search text + non-search EditText

        assertTrue(result.exactJsonPayload.contains("\"goal\":\"Wi-Fi ki settings\""))
        assertTrue(result.exactJsonPayload.contains("\"controls\":["))
        assertTrue(result.exactJsonPayload.contains("SEARCH_BOX"))
        assertFalse(result.exactJsonPayload.contains("secret"))
        assertFalse(result.exactJsonPayload.contains("Private"))
        assertFalse(result.exactJsonPayload.contains("Rahul"))
    }

    @Test
    fun validateChoiceStrictlyEnforcesAllowedSet() {
        val allowed = setOf(1, 2, 30)
        assertEquals(GeneralHelperChoice.Tap(1), GeneralHelperGroqClient.validateChoice("1", allowed))
        assertEquals(GeneralHelperChoice.Tap(30), GeneralHelperGroqClient.validateChoice(" 30 ", allowed))
        assertEquals(GeneralHelperChoice.Scroll, GeneralHelperGroqClient.validateChoice("scroll", allowed))
        assertEquals(GeneralHelperChoice.Back, GeneralHelperGroqClient.validateChoice("BACK", allowed))
        assertEquals(
            GeneralHelperChoice.NotSure(NotSureReason.MODEL_NOT_SURE),
            GeneralHelperGroqClient.validateChoice("NOT_SURE", allowed),
        )

        for (bad in listOf("0", "99", "-1", "TAP 1", "pay", "", "   ", null)) {
            assertEquals(
                "Expected BAD_RESPONSE for '$bad'",
                GeneralHelperChoice.NotSure(NotSureReason.BAD_RESPONSE),
                GeneralHelperGroqClient.validateChoice(bad, allowed),
            )
        }
    }

    @Test
    fun sessionTracksScreenChangesStopsAfterTwoMissesAndAfterEightSteps() {
        val p1 = GeneralHelperPayload("alarm lagana hai", "com.sec.android.app.clockpackage", listOf(SafeUiControl(1, "button", "Add alarm")))
        val p2 = GeneralHelperPayload("alarm lagana hai", "com.sec.android.app.clockpackage", listOf(SafeUiControl(1, "tab", "Stopwatch")))
        val sig1 = GeneralHelperSession.screenSignature(p1)
        val sig2 = GeneralHelperSession.screenSignature(p2)

        GeneralHelperSession.start("alarm lagana hai", p1.app)
        assertNull(GeneralHelperSession.recordGuidedStep(sig1))
        assertEquals(1, GeneralHelperSession.state.value.stepCount)

        // First unchanged screen -> miss #1 (not stopped yet)
        assertNull(GeneralHelperSession.verifyScreenChangedIfAwaiting(sig1))
        assertEquals(1, GeneralHelperSession.state.value.missCount)

        // Changed screen -> miss count resets to 0
        assertNull(GeneralHelperSession.recordGuidedStep(sig1))
        assertNull(GeneralHelperSession.verifyScreenChangedIfAwaiting(sig2))
        assertEquals(0, GeneralHelperSession.state.value.missCount)

        // Two consecutive misses -> stops with MAX_MISSES
        assertNull(GeneralHelperSession.recordGuidedStep(sig2))
        assertNull(GeneralHelperSession.verifyScreenChangedIfAwaiting(sig2))
        assertEquals(1, GeneralHelperSession.state.value.missCount)
        assertNull(GeneralHelperSession.recordGuidedStep(sig2))
        assertEquals(GeneralHelperStopReason.MAX_MISSES, GeneralHelperSession.verifyScreenChangedIfAwaiting(sig2))
        assertFalse(GeneralHelperSession.state.value.isActive)

        // 8-step cap
        GeneralHelperSession.start("stopwatch chalao", p1.app)
        repeat(8) { idx ->
            assertNull("Step ${idx + 1} should succeed", GeneralHelperSession.recordGuidedStep("$sig1-$idx"))
            assertNull(GeneralHelperSession.verifyScreenChangedIfAwaiting("$sig2-$idx"))
        }
        assertEquals(GeneralHelperStopReason.MAX_STEPS, GeneralHelperSession.recordGuidedStep("overflow"))
        assertFalse(GeneralHelperSession.state.value.isActive)
    }

    @Test
    fun mapNotSureReasonCoversAllCases() {
        assertEquals(GeneralHelperStopReason.TIMEOUT, GeneralHelperSession.mapNotSureReason(NotSureReason.TIMEOUT))
        assertEquals(GeneralHelperStopReason.RATE_LIMIT, GeneralHelperSession.mapNotSureReason(NotSureReason.RATE_LIMIT))
        assertEquals(GeneralHelperStopReason.OFFLINE, GeneralHelperSession.mapNotSureReason(NotSureReason.OFFLINE))
        assertEquals(GeneralHelperStopReason.BAD_RESPONSE, GeneralHelperSession.mapNotSureReason(NotSureReason.BAD_RESPONSE))
        assertEquals(GeneralHelperStopReason.BAD_RESPONSE, GeneralHelperSession.mapNotSureReason(NotSureReason.NO_API_KEY))
        assertEquals(GeneralHelperStopReason.MODEL_NOT_SURE, GeneralHelperSession.mapNotSureReason(NotSureReason.MODEL_NOT_SURE))
    }

    @Test
    fun unsafeSearchFieldWithPasswordOrOtpIsDroppedNotEmittedAsSearchBox() {
        val nodes = listOf(
            node(
                index = 0,
                className = "android.widget.EditText",
                resourceId = "com.example:id/search_otp",
                hint = "Search OTP",
                isEditable = true,
            ),
        )
        val result = GeneralHelperSafetyLayer.buildSafePayload("com.example.app", nodes, "alarm lagana hai")
        assertTrue(result.isBlocked)
        assertNotNull(result.blockedReason)
    }
}

