package com.betamode.app

import com.betamode.app.ai.LocalQueryParser
import com.betamode.app.guide.YouTubeBhajanGuide
import com.betamode.app.privacy.RawUiNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeBhajanGuideTest {

    private fun ytNode(
        index: Int,
        id: String = "",
        text: String = "",
        desc: String = "",
        clickable: Boolean = true,
        descendantLabel: String = "",
        bounds: List<Int> = listOf(0, 400, 1080, 900),
    ) = RawUiNode(
        index = index,
        className = "android.view.ViewGroup",
        resourceId = if (id.isNotBlank()) "com.google.android.youtube:id/$id" else "",
        text = text,
        contentDescription = desc,
        isClickable = clickable,
        isEditable = false,
        isScrollable = false,
        isPassword = false,
        bounds = bounds,
        descendantLabel = descendantLabel,
    )

    @Test
    fun parsesClearBhajanAndDevotionalRequestsOnly() {
        val q1 = LocalQueryParser.parse("YouTube par bhajan chalao")
        assertTrue(q1.isSupported)
        assertEquals("youtube_bhajan", q1.goalIntent)
        assertEquals("com.google.android.youtube", q1.targetAppPackage)
        assertEquals("bhajan", q1.localTargetName)

        val q2 = LocalQueryParser.parse("YouTube pe Hanuman Chalisa lagao")
        assertTrue(q2.isSupported)
        assertEquals("youtube_bhajan", q2.goalIntent)
        assertEquals("Hanuman Chalisa", q2.localTargetName)

        val q3 = LocalQueryParser.parse("भजन चलाओ")
        assertTrue(q3.isSupported)
        assertEquals("youtube_bhajan", q3.goalIntent)
        assertEquals("भजन", q3.localTargetName)

        val q4 = LocalQueryParser.parse("यूट्यूब पर कृष्ण भजन दिखाओ")
        assertTrue(q4.isSupported)
        assertEquals("youtube_bhajan", q4.goalIntent)
        assertEquals("कृष्ण भजन", q4.localTargetName)

        // Generic / non-bhajan YouTube requests must stay unsupported
        assertFalse(LocalQueryParser.parse("YouTube par video chalao").isSupported)
        assertFalse(LocalQueryParser.parse("YouTube pe message bhejo").isSupported)
        assertNull(YouTubeBhajanGuide.parseQuery("Rahul ko photo bhejna hai"))
        assertNull(YouTubeBhajanGuide.parseQuery("Papa ko WhatsApp call lagao"))
    }

    @Test
    fun skipsSponsoredAndShortsAndPicksFirstNormalBhajanVideo() {
        val nodes = listOf(
            ytNode(1, id = "search_edit_text", text = "bhajan", bounds = listOf(120, 80, 900, 170)),
            // Sponsored ad card at y=220..760
            ytNode(2, id = "ad_badge", text = "Sponsored", clickable = false, bounds = listOf(24, 240, 220, 290)),
            ytNode(3, id = "ad_card", desc = "Shop now bhajan speakers 5:00", bounds = listOf(0, 220, 1080, 760)),
            // Shorts shelf at y=780..1200
            ytNode(4, id = "reel_shelf_title", text = "Shorts", clickable = false, bounds = listOf(24, 790, 240, 840)),
            ytNode(5, id = "shorts_card", desc = "Krishna short #Shorts 0:45", bounds = listOf(0, 850, 1080, 1190)),
            // Normal bhajan video at y=1220..1860 (title contains "Radha" — must NOT falsely trigger "ad"!)
            ytNode(6, id = "video_card", desc = "Radha Krishna Bhajan - 12:34 - 2M views", bounds = listOf(0, 1220, 1080, 1860)),
        )
        val d = YouTubeBhajanGuide.decide(nodes)
        assertEquals(6, d.target_index)
        assertEquals("tap", d.action)
        assertEquals("youtube_pick_video", d.instruction_key)
    }

    @Test
    fun doesNotGuessWhenOnlyAdsOrShortsOrAmbiguousCardsVisible() {
        val onlyAdsAndShorts = listOf(
            ytNode(1, id = "search_edit_text", text = "bhajan", bounds = listOf(120, 80, 900, 170)),
            ytNode(2, id = "ad_badge", text = "Sponsored", clickable = false, bounds = listOf(24, 240, 220, 290)),
            ytNode(3, id = "ad_card", desc = "Install App 10:00", bounds = listOf(0, 220, 1080, 760)),
            ytNode(4, id = "shorts_shelf", text = "Shorts", bounds = listOf(0, 800, 1080, 1300)),
            ytNode(5, id = "unknown_card", desc = "Something", bounds = listOf(0, 1340, 1080, 1700)),
        )
        val d = YouTubeBhajanGuide.decide(onlyAdsAndShorts)
        assertEquals(-1, d.target_index)
        assertEquals("ask_user_choose", d.action)
        assertEquals("youtube_choose_video", d.instruction_key)
    }

    @Test
    fun handlesOfflineSkipAdPlayerDoneAndSplashLoading() {
        val offlineNodes = listOf(
            ytNode(1, text = "You're offline. Check your connection.", clickable = false, bounds = listOf(100, 900, 980, 1000)),
            ytNode(2, text = "Retry", bounds = listOf(400, 1080, 680, 1180)),
        )
        assertEquals("youtube_offline", YouTubeBhajanGuide.decide(offlineNodes).action)

        val skipAdNodes = listOf(
            ytNode(1, id = "skip_ad_button", desc = "Skip ad", bounds = listOf(780, 480, 1040, 580)),
        )
        val skip = YouTubeBhajanGuide.decide(skipAdNodes)
        assertEquals(1, skip.target_index)
        assertEquals("youtube_skip_ad", skip.instruction_key)

        val playerNodes = listOf(
            ytNode(1, id = "player_control_play_pause_replay_button", desc = "Pause video", bounds = listOf(450, 300, 630, 480)),
            ytNode(2, id = "minimize", desc = "Minimize", bounds = listOf(20, 80, 120, 180)),
        )
        assertTrue(YouTubeBhajanGuide.decide(playerNodes).done)

        val splash = listOf(ytNode(0, clickable = false, bounds = listOf(0, 0, 1080, 2340)))
        assertEquals("wait_transition", YouTubeBhajanGuide.decide(splash).action)
    }

    @Test
    fun realPhonePreRollAdWaitsAndWatchPlayerWithNoAdCompletesAndBottomShortsTabIgnored() {
        // Real RZCY51KX1TM pre-roll ad panel (includes `results` container underneath ad!)
        val realPreRollAd = listOf(
            ytNode(12, id = "watch_player", desc = "Video player", clickable = false, bounds = listOf(0, 80, 1080, 1695)),
            ytNode(43, id = "ad_progress_text", text = "Sponsored", desc = "Sponsored My Ad Centre", bounds = listOf(24, 1594, 207, 1680)),
            ytNode(50, id = "player_learn_more_button", text = "Visit advertiser", bounds = listOf(819, 85, 1075, 200)),
            ytNode(83, id = "results", clickable = false, bounds = listOf(0, 1973, 1080, 2304)),
            ytNode(93, desc = "Install", bounds = listOf(550, 2117, 1042, 2213)),
        )
        assertEquals("wait_transition", YouTubeBhajanGuide.decide(realPreRollAd).action)

        // Once pre-roll ad clears inside watch_player -> done quietly
        val realPlayingVideo = listOf(
            ytNode(12, id = "watch_player", desc = "Video player", clickable = false, bounds = listOf(0, 80, 1080, 700)),
            ytNode(14, id = "player_view", clickable = false, bounds = listOf(0, 80, 1080, 700)),
            ytNode(18, id = "player_overlays", clickable = true, bounds = listOf(0, 80, 1080, 700)),
            ytNode(83, id = "results", clickable = false, bounds = listOf(0, 700, 1080, 2304)),
        )
        assertTrue(YouTubeBhajanGuide.decide(realPlayingVideo).done)

        // Bottom pivot_bar "Shorts" tab (y=2189..2304) must NOT block normal video ending at y=2189
        val searchWithBottomShorts = listOf(
            ytNode(20, id = "search_query", text = "bhajan", bounds = listOf(0, 99, 778, 195)),
            ytNode(60, desc = "Kishori Bhajan - 14 minutes, 40 seconds - 9.2 lakh views - 4 weeks ago - play video", bounds = listOf(0, 1890, 1080, 2189)),
            ytNode(70, desc = "Shorts", bounds = listOf(270, 2189, 540, 2304)),
        )
        val picked = YouTubeBhajanGuide.decide(searchWithBottomShorts)
        assertEquals(60, picked.target_index)
        assertEquals("youtube_pick_video", picked.instruction_key)
    }
}

