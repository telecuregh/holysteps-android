package com.holysteps.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recordings uploaded in the admin console that stand in for one of the app's narrated items (a prayer, a sleep or
 * kids' story, a night prayer, a mental-health session or talk, women's care). The server lists them as content type
 * "voice", each naming the journey it replaces; the player then plays that file instead of Grace's lines. Access
 * stays the original's: a premium item comes without a link for a free account, so it keeps playing as before.
 */
object VoiceReplacements {
    @Volatile private var byJourney: Map<String, String> = emptyMap()
    @Volatile private var loaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Reads the saved list once, then refreshes it from the server in the background. */
    fun ensureLoaded(context: android.content.Context) {
        val app = context.applicationContext
        if (!loaded) {
            loaded = true
            apply(app, ContentLibrary.readCachedIndex(app, "voice"))
        }
        // A child's space fetches nothing (KidsMode).
        if (!KidsMode.active) scope.launch { runCatching { ContentLibrary.catalog(app, "voice") } }
    }

    fun apply(context: android.content.Context, items: List<ContentLibrary.Item>) {
        loaded = true
        byJourney = items.filter { it.type == "voice" && it.replaces.isNotBlank() && it.url.isNotBlank() }
            .associate { item ->
                item.replaces to (ContentLibrary.cachedFile(context, item)?.let { android.net.Uri.fromFile(it).toString() } ?: item.url)
            }
    }

    /** The journey as it should play: the console's recording when one replaces it, otherwise unchanged. */
    fun resolve(journey: SanctuaryJourney): SanctuaryJourney {
        if (journey.recordedUrl != null) return journey
        val url = byJourney[journey.id] ?: return journey
        return journey.copy(recordedUrl = url, recordedTakes = emptyList(), narrator = null)
    }
}
