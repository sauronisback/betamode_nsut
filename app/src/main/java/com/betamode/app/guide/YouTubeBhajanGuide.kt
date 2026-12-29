package com.betamode.app.guide

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.betamode.app.ai.GuideDecision
import com.betamode.app.ai.LocalQueryParser
import com.betamode.app.privacy.RawUiNode

/**
 * Self-contained local workflow for YouTube bhajan playback (Task 1).
 * Uses zero AI/network calls for UI decisions; never modifies or touches the 7 core workflows.
 */
object YouTubeBhajanGuide {
    const val GOAL_INTENT = "youtube_bhajan"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    enum class LaunchOutcome {
        LAUNCHED,
        MISSING_APP,
        OFFLINE,
    }

    private val devotionalKeywords = listOf(
        "bhajan", "aarti", "arti", "kirtan", "chalisa", "mantra", "stotra", "shabad", "gurbani",
        "भजन", "आरती", "कीर्तन", "चालीसा", "मंत्र", "स्तोत्र", "शबद", "गुरबानी",
    )

    private val queryStripWords = setOf(
        "youtube", "yt", "par", "pe", "pr", "mein", "me", "main", "se", "ko", "ka", "ki", "ke",
        "mujhe", "mjhe", "please", "plz", "ek", "koi", "play", "search", "open", "show", "watch",
        "chalao", "chala", "chalana", "chalani", "lagao", "laga", "lagana", "lagani", "sunao", "suno",
        "sunna", "dikhao", "dikha", "kholo", "khol", "karo", "karna", "hai", "hain", "on", "in", "a", "the",
        "यूट्यूब", "पर", "पे", "में", "से", "को", "का", "की", "के", "मुझे", "एक", "कोई",
        "चलाओ", "चला", "चलाना", "चलानी", "लगाओ", "लगा", "लगाना", "लगानी", "सुनाओ", "सुनो",
        "सुनना", "दिखाओ", "दिखा", "खोलो", "खोल", "करो", "करना", "है", "हैं", "प्लीज", "जरा",
    )

    private val adWordRegex = Regex("""\b(ad|ads|sponsored|promoted|advertisement)\b""", RegexOption.IGNORE_CASE)
    private val durationRegex = Regex("""\b\d{1,2}:\d{2}(:\d{2})?\b""")

    private val adPhrases = listOf(
        "sponsored", "advertisement", "promoted", "shop now", "visit site", "visit advertiser",
        "learn more", "install app", "install now", "open app", "buy now", "order now", "download now",
    )

    private val shortsPhrases = listOf(
        "#shorts", "shorts", "play short", "short video", "reel_player", "reel_shelf",
    )

    private val offlinePhrases = listOf(
        "you're offline", "you are offline", "no connection", "no internet",
        "connect to the internet", "check your connection", "not connected", "offline mode",
    )

    private val nonVideoChromeKeywords = listOf(
        "home", "subscriptions", "library", "notifications", "cast", "voice search",
        "search youtube", "search", "filter", "more options", "action menu", "subscribe",
        "share", "save to", "download", "dismiss", "close", "not interested", "back",
        "navigate up", "buy", "pay", "install", "allow", "chip", "tab", "settings",
        "menu", "account", "sign in", "create",
    )

    private val playerControlPhrases = listOf(
        "pause video", "play video", "minimize", "enter fullscreen", "exit fullscreen",
        "watch_while_time_bar", "player_control_play_pause_replay_button", "player_overlay_play_button",
    )

    /**
     * Parses clear YouTube/bhajan requests only.
     * Called only after all 7 core workflows and payment practice did NOT match,
     * so it can never hijack any existing workflow phrase.
     */
    fun parseQuery(rawQuery: String): LocalQueryParser.ParsedQuery? {
        val text = rawQuery.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()

        val hasDevotional = devotionalKeywords.any { lower.contains(it) }
        if (!hasDevotional) return null

        val cleanedTokens = text
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { token ->
                val tokLower = token.lowercase()
                tokLower.length >= 2 && tokLower !in queryStripWords
            }

        val searchQuery = cleanedTokens.joinToString(" ").trim().ifBlank { "bhajan" }
        return LocalQueryParser.ParsedQuery(
            goalIntent = GOAL_INTENT,
            targetAppPackage = YOUTUBE_PACKAGE,
            localTargetName = searchQuery,
            localContactNumber = null,
            isSupported = true,
        )
    }

    fun isYouTubeInstalled(context: Context): Boolean {
        val pm = context.packageManager
        if (pm.getLaunchIntentForPackage(YOUTUBE_PACKAGE) != null) return true
        val viewIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=bhajan"),
        ).setPackage(YOUTUBE_PACKAGE)
        return viewIntent.resolveActivity(pm) != null
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun launchSearch(context: Context, searchQuery: String): LaunchOutcome {
        if (!isYouTubeInstalled(context)) return LaunchOutcome.MISSING_APP
        if (!isOnline(context)) return LaunchOutcome.OFFLINE

        val query = searchQuery.trim().ifBlank { "bhajan" }
        val viewIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}"),
        ).apply {
            setPackage(YOUTUBE_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        try {
            context.startActivity(viewIntent)
            return LaunchOutcome.LAUNCHED
        } catch (_: Exception) {
            // Fall through to ACTION_SEARCH fallback
        }

        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(YOUTUBE_PACKAGE)
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return try {
            context.startActivity(searchIntent)
            LaunchOutcome.LAUNCHED
        } catch (_: Exception) {
            LaunchOutcome.MISSING_APP
        }
    }

    /**
     * Local-only UI matcher for YouTube search results & player screens.
     * Never guesses if unsure: returns `ask_user_choose` when no unambiguous normal video exists.
     */
    fun decide(
        nodes: List<RawUiNode>,
        screenWidth: Int = 1080,
        screenHeight: Int = 2340,
    ): GuideDecision {
        if (nodes.none { it.isClickable || it.isEditable || it.isLongClickable }) {
            return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
        }

        // 1. Offline screen inside YouTube
        val showsOffline = nodes.any { n ->
            val meta = "${n.text} ${n.contentDescription} ${n.descendantLabel}".lowercase()
            offlinePhrases.any { meta.contains(it) }
        }
        if (showsOffline) {
            return GuideDecision(target_index = -1, action = "youtube_offline", instruction_key = "youtube_offline_msg")
        }

        // 2. Pre-roll ad / video player detection (MUST run before search-results matching)
        val hasWatchPlayer = nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val desc = n.contentDescription.trim().lowercase()
            rid == "watch_player" || rid == "player_view" || rid == "player_overlays" || desc == "video player"
        }
        val inShortsPlayer = nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("reel_player") || rid.contains("shorts_player")
        }

        // 2a. Pre-roll ad "Skip ad" button inside video player
        val skipAdBtn = nodes.firstOrNull { n ->
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            n.isClickable && (
                txt == "skip ad" ||
                    txt == "skip ads" ||
                    txt == "skip" ||
                    desc == "skip ad" ||
                    desc == "skip ads" ||
                    desc.startsWith("skip ad") ||
                    rid.contains("skip_ad_button")
                )
        }
        if (skipAdBtn != null) {
            return GuideDecision(target_index = skipAdBtn.index, action = "tap", instruction_key = "youtube_skip_ad")
        }

        // 2b. Unskippable / early pre-roll ad playing inside watch_player (never spotlight Install / Visit advertiser!)
        val playingPreRollAd = hasWatchPlayer && nodes.any { n ->
            val rid = n.resourceId.substringAfterLast('/').lowercase()
            val txt = n.text.trim().lowercase()
            val desc = n.contentDescription.trim().lowercase()
            rid.contains("ad_progress_text") ||
                rid.contains("ad_disclosure") ||
                rid.contains("player_learn_more_button") ||
                desc.contains("close ad panel") ||
                txt == "visit advertiser" ||
                (rid.contains("ad_details") && n.bounds.getOrNull(1)?.let { it < 1800 } == true)
        }
        if (playingPreRollAd) {
            return GuideDecision(target_index = -1, action = "wait_transition", instruction_key = "wait_transition")
        }

        // 3. Normal video player already open (exclude Shorts reel player & search screen)
        val inSearchResults = !hasWatchPlayer && nodes.any { n ->
            val rid = n.resourceId.lowercase()
            rid.contains("search_edit_text") || rid.contains("search_query") ||
                rid.contains("search_results") || rid.endsWith(":id/results")
        }
        val inVideoPlayer = !inShortsPlayer && !inSearchResults && (
            hasWatchPlayer || nodes.any { n ->
                val rid = n.resourceId.substringAfterLast('/').lowercase()
                val desc = n.contentDescription.trim().lowercase()
                val txt = n.text.trim().lowercase()
                playerControlPhrases.any { p -> rid.contains(p) || desc == p || desc.startsWith("$p,") || txt == p }
            }
            )
        if (inVideoPlayer) {
            return GuideDecision(target_index = -1, action = "done", instruction_key = "done", done = true)
        }

        // 4. Identify vertical bands belonging to Sponsored/Ad cards or Shorts shelves so we never pick them
        // Ignore the bottom navigation pivot_bar ("Home | Shorts | Create | You") so it never blocks the last video card
        val excludedBands = mutableListOf<IntRange>()
        for (n in nodes) {
            if (n.bounds.size != 4) continue
            val isBottomNavTab = n.bounds[1] >= screenHeight - 200
            if (isBottomNavTab) continue
            val meta = "${n.text} ${n.contentDescription} ${n.descendantLabel} ${n.resourceId}".lowercase()
            val isAd = adPhrases.any { meta.contains(it) } ||
                adWordRegex.containsMatchIn("${n.text} ${n.contentDescription} ${n.descendantLabel}")
            val isShorts = shortsPhrases.any { meta.contains(it) }
            if (isAd || isShorts) {
                val padTop = (n.bounds[1] - 40).coerceAtLeast(0)
                val padBottom = n.bounds[3] + 40
                excludedBands.add(padTop..padBottom)
            }
        }

        // Collect all visible non-clickable + clickable text in each horizontal slice to detect video metadata
        fun verticalTextFor(top: Int, bottom: Int): String {
            return nodes
                .filter { other ->
                    other.bounds.size == 4 &&
                        other.bounds[1] >= top - 20 &&
                        other.bounds[3] <= bottom + 20
                }
                .joinToString(" ") { "${it.text} ${it.contentDescription} ${it.descendantLabel}" }
                .lowercase()
        }

        fun overlapsExcludedBand(top: Int, bottom: Int): Boolean {
            return excludedBands.any { band ->
                val overlap = minOf(bottom, band.last) - maxOf(top, band.first)
                overlap > 20
            }
        }

        val minWidth = (screenWidth * 0.55).toInt()
        val videoCandidates = nodes.filter { n ->
            if (!n.isClickable || n.isEditable || n.bounds.size != 4) return@filter false
            val left = n.bounds[0]
            val top = n.bounds[1]
            val right = n.bounds[2]
            val bottom = n.bounds[3]
            val width = right - left
            val height = bottom - top

            if (width < minWidth || height < 140 || top < 180 || bottom > screenHeight - 140) {
                return@filter false
            }
            if (overlapsExcludedBand(top, bottom)) return@filter false

            val ownMeta = "${n.text} ${n.contentDescription} ${n.descendantLabel}".trim().lowercase()
            val shortId = n.resourceId.substringAfterLast('/').lowercase()
            if (adPhrases.any { ownMeta.contains(it) } || adWordRegex.containsMatchIn(ownMeta)) {
                return@filter false
            }
            if (shortsPhrases.any { ownMeta.contains(it) || shortId.contains(it) }) {
                return@filter false
            }
            if (nonVideoChromeKeywords.any { kw ->
                    ownMeta == kw || shortId.contains("menu") || shortId.contains("chip") ||
                        shortId.contains("tab") || shortId.contains("bottom_bar") || shortId.contains("pivot")
                }
            ) {
                return@filter false
            }

            // Require clear normal-video signals (duration, views, ago, or "go to channel")
            val rowText = "$ownMeta ${verticalTextFor(top, bottom)}"
            if (adPhrases.any { rowText.contains(it) } || adWordRegex.containsMatchIn(rowText) || shortsPhrases.any { rowText.contains(it) }) {
                return@filter false
            }
            val looksLikeVideo = durationRegex.containsMatchIn(rowText) ||
                rowText.contains("views") ||
                rowText.contains("minute") ||
                rowText.contains("second") ||
                rowText.contains(" ago") ||
                rowText.contains("go to channel")
            looksLikeVideo
        }

        val best = videoCandidates.minByOrNull { it.bounds[1] }
        return if (best != null) {
            GuideDecision(target_index = best.index, action = "tap", instruction_key = "youtube_pick_video")
        } else {
            // Unsure which item is a normal video -> do NOT guess; ask her to choose
            GuideDecision(target_index = -1, action = "ask_user_choose", instruction_key = "youtube_choose_video")
        }
    }
}

