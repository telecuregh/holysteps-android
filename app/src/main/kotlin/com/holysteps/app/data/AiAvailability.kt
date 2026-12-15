package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Whether AI chat may run on this phone now (privacy review, Dec 15). Pure, so it is tested (AiPrivacyFixesTest).
 * Chat is off:
 *  - in Teen Mode (no AI for anyone under 18);
 *  - when the store country (or, without one, the SIM's country) is in the EEA, the UK or Switzerland, where only a
 *    paid AI service may be used and HolySteps doesn't offer AI yet (the server refuses these too);
 *  - while HolySteps' server doesn't confirm that its AI runs only on a paid provider that may not train on what is
 *    sent (AI is paused until then). Unknown (offline, an older server) counts as paused.
 * When chat is off nothing is sent, and the daily notes, coach notes and walk check are written on the phone anyway.
 */
object AiAvailability {
    enum class Block { TEEN, REGION, PAUSED }

    /** EU member states, the rest of the EEA (Iceland, Liechtenstein, Norway), the UK and Switzerland (ISO 3166). */
    val EEA_UK_CH: Set<String> = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE", "IT", "LV", "LT", "LU", "MT",
        "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE", "IS", "LI", "NO", "GB", "UK", "CH",
        // Outermost regions and territories that Play may report with their own codes.
        "GF", "GP", "MQ", "RE", "YT", "MF", "AX", "GI",
    )

    /** No region gate anywhere (owner decision 8, Dec 15): AI is for paid adults in every country. Kept for callers. */
    @Suppress("UNUSED_PARAMETER")
    fun regionBlocked(country: String?): Boolean = false

    /** Why chat can't run, or null when it can. [providerOk] is the server's answer (null: not known). */
    fun block(teen: Boolean, country: String?, providerOk: Boolean?): Block? = when {
        teen || KidsMode.active -> Block.TEEN
        providerOk != true -> Block.PAUSED
        else -> null
    }

    const val PAUSED_TITLE = "Chat is paused"
    const val PAUSED_BODY = "HolySteps has paused AI chat until it runs on a paid AI service that isn't allowed to train on what you send. Nothing you write is sent meanwhile."
    const val REGION_TITLE = "Chat isn't available here yet"
    const val REGION_BODY = "AI chat isn't offered in your country yet. Nothing you write is sent, and everything else in HolySteps works the same."
    const val TEEN_TITLE = "No chat in Teen Mode"
    const val TEEN_BODY = "Teen Mode has no AI chat. Nothing you write is sent."

    fun title(b: Block): String = when (b) { Block.TEEN -> TEEN_TITLE; Block.REGION -> REGION_TITLE; Block.PAUSED -> PAUSED_TITLE }
    fun message(b: Block): String = when (b) { Block.TEEN -> TEEN_BODY; Block.REGION -> REGION_BODY; Block.PAUSED -> PAUSED_BODY }
}

/** The in-app AI disclosure (Profile and the Privacy summary): accurate to what this version does. */
object AiDisclosure {
    const val SENDS = "AI chat sends only what you type, through HolySteps' server, to one of our AI providers (OpenAI, Google (Gemini), xAI (Grok), and Groq). No name, profile, steps or health information goes with it."
    /** For the Privacy summary: true whether chat is paused or running. */
    const val LEGAL_PAID = "AI chat runs only when the provider is a paid service under an agreement that it may not use your words to train its models. Until then, chat is paused."
    const val PAUSED = "Chat is paused until that provider is a paid service under an agreement that it may not use your words to train its models."
    const val PAID = "The provider works under a paid agreement: it may not use your words to train its models."
    const val ON_PHONE = "Daily notes, coach notes, journal reflections and the walk check are written on your phone and are never sent."

    /** The disclosure for now: [paused] while the server hasn't confirmed a paid, no-training provider. */
    fun lines(paused: Boolean): List<String> = listOf(SENDS, if (paused) PAUSED else PAID, ON_PHONE, TRAINING)
    /** Connecticut (CTDPA) and similar laws: whether personal data trains large language models. */
    const val TRAINING = "HolySteps doesn't use your personal data to train AI or large language models, and doesn't let an AI provider do so."
}

/**
 * Asks HolySteps' server whether its AI runs only on paid providers (GET /holysteps/api/ai/health: configured,
 * paidOnly, and no free fallback). In memory only, for 10 minutes; null when it can't tell.
 */
object AiStatus {
    private const val URL_HEALTH = "https://holysteps.org/holysteps/api/ai/health"
    private const val TTL_MS = 10 * 60_000L
    @Volatile private var cached: Pair<Boolean, Long>? = null

    /** Pure: the server's answer read as "paid, no-training providers only". */
    fun paidOnly(json: String?): Boolean? = runCatching {
        val j = JSONObject(json ?: return null)
        j.optBoolean("configured", false) && j.optBoolean("paidOnly", false) && !j.optBoolean("freeFallback", true)
    }.getOrNull()

    fun paidNoTraining(now: Long = System.currentTimeMillis()): Boolean? {
        cached?.let { (ok, at) -> if (now - at < TTL_MS) return ok }
        val text = runCatching {
            val c = URL(URL_HEALTH).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "GET"; c.instanceFollowRedirects = false; c.connectTimeout = 8_000; c.readTimeout = 8_000
                if (c.responseCode != 200) null else c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(8 * 1024) }
            } finally { c.disconnect() }
        }.getOrNull()
        val ok = paidOnly(text) ?: return null
        cached = ok to now
        return ok
    }
}

/**
 * The person's store country, for where AI is offered: Google Play's own billing country when this phone has Play
 * (saved when the store connects), otherwise the SIM's or network's country. Kept on the phone only.
 */
object StoreRegion {
    private const val PREFS = "store_region"

    fun save(ctx: Context, country: String?) {
        val c = country?.trim()?.uppercase()?.takeIf { it.length in 2..3 } ?: return
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("play", c).apply()
    }

    /** Pure: the first known of the store, SIM and network countries. */
    fun pick(store: String?, sim: String?, network: String?): String? =
        listOf(store, sim, network).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase()

    fun country(ctx: Context): String? {
        val app = ctx.applicationContext
        val store = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("play", null)
        val tm = runCatching { app.getSystemService(android.telephony.TelephonyManager::class.java) }.getOrNull()
        return pick(store, runCatching { tm?.simCountryIso }.getOrNull(), runCatching { tm?.networkCountryIso }.getOrNull())
    }
}
