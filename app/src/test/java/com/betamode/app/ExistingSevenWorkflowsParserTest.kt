package com.betamode.app

import com.betamode.app.ai.LocalQueryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Snapshot of how sample phrases for the 7 existing offline workflows (plus payment practice
 * and unsupported exclusions) match today at tag `stable-7`.
 * Must stay passing unchanged after every task.
 */
class ExistingSevenWorkflowsParserTest {

    @Test
    fun allSevenWorkflowsAndPaymentAndUnsupportedMatchBaseline() {
        val cases = listOf(
            // 1. send_photo
            Triple("Rahul ko photo bhejna hai", "send_photo", "com.whatsapp") to "Rahul",
            Triple("राहुल को फोटो भेजनी है", "send_photo", "com.whatsapp") to "राहुल",
            Triple("Papa ko WhatsApp par photo bhejo", "send_photo", "com.whatsapp") to "Papa",
            Triple("फोटो भेजना है", "send_photo", "com.whatsapp") to null,

            // 2. whatsapp_message
            Triple("Rahul ko message bhejna hai", "whatsapp_message", "com.whatsapp") to "Rahul",
            Triple("मम्मी को मैसेज भेजना है", "whatsapp_message", "com.whatsapp") to "मम्मी",
            Triple("Tannu ko likhkar bhejo", "whatsapp_message", "com.whatsapp") to "Tannu",
            Triple("WhatsApp message bhejna hai", "whatsapp_message", "com.whatsapp") to null,

            // 3. whatsapp_voice_msg
            Triple("Rahul ko voice message bhejo", "whatsapp_voice_msg", "com.whatsapp") to "Rahul",
            Triple("मम्मी को आवाज़ रिकॉर्ड करके भेजो", "whatsapp_voice_msg", "com.whatsapp") to "मम्मी",
            Triple("बोलकर मैसेज भेजो", "whatsapp_voice_msg", "com.whatsapp") to null,
            Triple("WhatsApp voice message bhejna hai", "whatsapp_voice_msg", "com.whatsapp") to null,

            // 4. whatsapp_video_call
            Triple("Rahul ko video call karo", "whatsapp_video_call", "com.whatsapp") to "Rahul",
            Triple("पापा को वीडियो कॉल लगाना है", "whatsapp_video_call", "com.whatsapp") to "पापा",
            Triple("WhatsApp video call karna hai", "whatsapp_video_call", "com.whatsapp") to null,

            // 5. whatsapp_voice_call (only when WhatsApp is mentioned)
            Triple("Papa ko WhatsApp call lagao", "whatsapp_voice_call", "com.whatsapp") to "Papa",
            Triple("mujhe whatsapp pr call milani hai", "whatsapp_voice_call", "com.whatsapp") to null,
            Triple("WhatsApp par Papa ko normal call karo", "whatsapp_voice_call", "com.whatsapp") to "Papa",

            // 6. save_contact
            Triple("Naya phone number save karo", "save_contact", "CONTACTS") to null,
            Triple("Papa ka naya contact save karo", "save_contact", "CONTACTS") to "Papa",
            Triple("नंबर सेव करना है", "save_contact", "CONTACTS") to null,

            // 7. call_contact (default for calls without WhatsApp/video)
            Triple("mujhe call milani hai", "call_contact", "CONTACTS") to null,
            Triple("माँ को फ़ोन लगाना है", "call_contact", "CONTACTS") to "माँ",
            Triple("Contacts se Papa ko call karo", "call_contact", "CONTACTS") to "Papa",
            Triple("संपर्क से पापा को फोन लगाओ", "call_contact", "CONTACTS") to "पापा",
            Triple("SIM se Rahul ko call karo", "call_contact", "CONTACTS") to "Rahul",
            Triple("पापा को आवाज़ कॉल लगाओ", "call_contact", "CONTACTS") to "पापा",

            // Practice payment hub
            Triple("Paytm se paise bhej", "practice_payment", "PRACTICE") to null,
        )

        for ((inputAndExpected, expectedTarget) in cases) {
            val (phrase, expectedIntent, expectedPkg) = inputAndExpected
            val parsed = LocalQueryParser.parse(phrase)
            assertTrue("Expected supported for '$phrase'", parsed.isSupported)
            assertEquals("Intent mismatch for '$phrase'", expectedIntent, parsed.goalIntent)
            assertEquals("Package mismatch for '$phrase'", expectedPkg, parsed.targetAppPackage)
            if (expectedTarget == null) {
                assertNull("Expected null target for '$phrase'", parsed.localTargetName)
            } else {
                assertEquals("Target mismatch for '$phrase'", expectedTarget, parsed.localTargetName)
            }
        }

        // Phrases that must remain unsupported (not captured by 7 workflows)
        val unsupported = listOf(
            "YouTube par video chalao",
            "YouTube pe message bhejo",
        )
        for (phrase in unsupported) {
            val parsed = LocalQueryParser.parse(phrase)
            assertFalse("Expected unsupported for '$phrase'", parsed.isSupported)
            assertEquals("unsupported", parsed.goalIntent)
        }
    }
}

