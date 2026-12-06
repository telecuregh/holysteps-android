package com.holysteps.app.blocker

// ═══════════════════════════════════════════════════════════════════════════════
// What the site filter blocks, as pure functions of a name and the person's settings.
//
// A name is blocked if it, or any parent of it, is on a list (blocking example.com blocks every subdomain of it),
// or if it matches a conservative keyword rule. The keyword rules look at whole hyphen-separated words, or at long
// unmistakable strings, never at short fragments ("essex", "analytics" and "alphabet" are all fine). Anything the
// lists miss is still caught by the filtering resolver (see ResolverChoice), and the person can add their own
// names, or allow one that was blocked by mistake.
// ═══════════════════════════════════════════════════════════════════════════════

enum class BlockReason { CUSTOM, ADULT, GAMBLING, LOOPHOLE }

sealed interface Decision {
    data object Allow : Decision
    data class Block(val reason: BlockReason) : Decision
    /** Answer with the addresses of [target] instead (the search engine's own safe-search host). */
    data class Rewrite(val target: String) : Decision
}

enum class ResolverChoice(val label: String, val detail: String, val servers: List<String>) {
    FAMILY(
        "Cloudflare Families", "Blocks adult content and malware at the resolver too, so it catches sites our own list doesn't.",
        listOf("1.1.1.3", "1.0.0.3", "2606:4700:4700::1113", "2606:4700:4700::1003")
    ),
    CLOUDFLARE(
        "Cloudflare", "A fast, neutral resolver. Only our own lists and your custom names block anything.",
        listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")
    ),
    NETWORK(
        "My network's own", "Keeps work or school names working. Only our own lists and your custom names block anything.",
        emptyList()
    )
}

// ── Lists ────────────────────────────────────────────────────────────────────

/** Names that must always work: HolySteps itself, its backend and the phone's own services. */
internal val ALWAYS_ALLOWED: Set<String> = setOf(
    "holysteps.org", "getonthejob.com", "googleapis.com", "gstatic.com", "firebaseio.com", "firebaseapp.com", "firebase.com", "crashlytics.com",
    "android.com", "play.google.com", "gvt1.com", "gvt2.com", "cloudflare.com"
)

internal val ADULT_TLDS = setOf("xxx", "porn", "adult", "sex")

/** Large, well-known adult sites. The filtering resolver covers far more; this is the backstop. */
internal val ADULT_DOMAINS: Set<String> = setOf(
    "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com", "youporn.com", "spankbang.com", "eporner.com",
    "tube8.com", "chaturbate.com", "stripchat.com", "onlyfans.com", "fansly.com", "livejasmin.com", "bongacams.com", "cam4.com",
    "brazzers.com", "naughtyamerica.com", "realitykings.com", "motherless.com", "thumbzilla.com", "literotica.com", "fapello.com",
    "erome.com", "nhentai.net", "e-hentai.org", "hentaihaven.xxx", "rule34.xxx", "gelbooru.com", "xtube.com", "tnaflix.com",
    "porntrex.com", "beeg.com", "pornone.com", "drtuber.com", "txxx.com", "hqporner.com", "yespornplease.com", "camsoda.com",
    "myfreecams.com", "manyvids.com", "clips4sale.com", "adultfriendfinder.com", "ashleymadison.com", "pornpics.com", "sunporno.com"
)

internal val GAMBLING_DOMAINS: Set<String> = setOf(
    "draftkings.com", "fanduel.com", "betmgm.com", "sportsbook.caesars.com", "caesarscasino.com", "espnbet.com", "pointsbet.com",
    "betrivers.com", "hardrock.bet", "bet365.com", "williamhill.com", "unibet.com", "bovada.lv", "betonline.ag", "mybookie.ag",
    "sportsbetting.ag", "betus.com.pa", "888casino.com", "888poker.com", "partypoker.com", "pokerstars.com", "ggpoker.com", "stake.com",
    "roobet.com", "bc.game", "rollbit.com", "duelbits.com", "wynnbet.com", "barstoolsportsbook.com", "sportsbook.fanatics.com",
    "betway.com", "paddypower.com", "ladbrokes.com", "skybet.com", "betfair.com", "bwin.com", "1xbet.com", "22bet.com", "betano.com",
    "betfred.com", "tipico.com", "bodog.com", "everygame.eu", "slotomania.com", "chumbacasino.com", "luckylandslots.com", "pulsz.com",
    "wowvegas.com", "fortunecoins.com", "underdogfantasy.com", "prizepicks.com", "ignitioncasino.eu", "cafecasino.lv", "slots.lv",
    "wildcasino.ag", "americascardroom.eu", "clubwpt.com", "pokerbros.net"
)

/** Hostnames of DNS-over-HTTPS and DNS-over-TLS services: blocked so a browser can't quietly skip the filter. */
internal val DOH_HOSTS: Set<String> = setOf(
    "dns.google", "dns64.dns.google", "cloudflare-dns.com", "mozilla.cloudflare-dns.com", "chrome.cloudflare-dns.com",
    "one.one.one.one", "1dot1dot1dot1.cloudflare-dns.com", "dns.quad9.net", "dns9.quad9.net", "doh.opendns.com", "dns.adguard.com",
    "dns.adguard-dns.com", "dns.nextdns.io", "doh.cleanbrowsing.org", "dns.sb", "doh.dns.sb", "doh.li", "dns.alidns.com",
    "doh.pub", "dns.twnic.tw", "doh.mullvad.net", "dns.mullvad.net", "doh.libredns.gr", "dnsforge.de", "dns.digitale-gesellschaft.ch",
    "use-application-dns.net"
)

private val ADULT_WORDS = setOf(
    "porn", "porno", "pornos", "pornstar", "pornstars", "xxx", "hentai", "nsfw", "camgirl", "camgirls", "sexcam", "sexcams",
    "livesex", "freeporn", "nudes", "xvideo", "xvideos"
)
/** Strings long and distinctive enough to match anywhere inside a name. */
private val ADULT_FRAGMENTS = listOf("porn", "xvideos", "xhamster", "hentai", "onlyfans", "chaturbate", "stripchat", "bongacams")

private val GAMBLING_WORDS = setOf("bet", "bets", "betting", "poker", "slots", "wager", "wagering", "gambling", "gamble", "sportsbook", "casino", "casinos")
private val GAMBLING_FRAGMENTS = listOf("casino", "sportsbook", "betting", "gambling", "jackpot", "roulette", "blackjack")

// ── Matching ─────────────────────────────────────────────────────────────────

/** The name and each parent of it that still has a dot: "a.b.example.com" → itself, "b.example.com", "example.com". */
internal fun suffixes(name: String): Sequence<String> = sequence {
    var n = name
    while (true) {
        yield(n)
        val dot = n.indexOf('.')
        if (dot < 0) break
        n = n.substring(dot + 1)
        if (!n.contains('.')) break
    }
}

internal fun listed(set: Set<String>, name: String): Boolean = suffixes(name).any { it in set }

private fun labelHasWord(name: String, words: Set<String>, fragments: List<String>): Boolean {
    // Everything left of the public suffix is fair game; "porn" in the TLD is handled by ADULT_TLDS.
    for (label in name.split('.')) {
        if (label.isEmpty()) continue
        if (fragments.any { it in label }) return true
        val tokens = label.split('-')
        // A lone "bet" is as likely to be a brand as a bookmaker; "bet-on-…" and the like are still caught.
        if (tokens.any { it in words && !(tokens.size == 1 && it == "bet") }) return true
    }
    return false
}

fun looksAdult(name: String): Boolean = name.substringAfterLast('.') in ADULT_TLDS || labelHasWord(name, ADULT_WORDS, ADULT_FRAGMENTS)
fun looksLikeGambling(name: String): Boolean = labelHasWord(name, GAMBLING_WORDS, GAMBLING_FRAGMENTS)

// ── Safe search ──────────────────────────────────────────────────────────────

private val GOOGLE_SEARCH = Regex("""^(www\.)?google\.(com|co\.[a-z]{2}|com\.[a-z]{2}|[a-z]{2})$""")

/** The host whose addresses stand in for [name], so the search engine only returns filtered results. */
fun safeSearchTarget(name: String, youtubeRestricted: Boolean): String? = when {
    GOOGLE_SEARCH.matches(name) -> "forcesafesearch.google.com"
    name == "www.bing.com" || name == "bing.com" -> "strict.bing.com"
    name == "duckduckgo.com" || name == "www.duckduckgo.com" -> "safe.duckduckgo.com"
    youtubeRestricted && name in YOUTUBE_HOSTS -> "restrictmoderate.youtube.com"
    else -> null
}

private val YOUTUBE_HOSTS = setOf("www.youtube.com", "m.youtube.com", "youtubei.googleapis.com", "youtube.googleapis.com", "www.youtube-nocookie.com")

// ── The decision ─────────────────────────────────────────────────────────────

fun decide(rawName: String, s: BlockSettings): Decision {
    val name = rawName.trim().trimEnd('.').lowercase()
    if (name.isEmpty()) return Decision.Allow
    if (listed(s.allowed, name)) return Decision.Allow
    if (listed(s.custom, name)) return Decision.Block(BlockReason.CUSTOM)
    if (s.safeSearch || s.youtubeRestricted) {
        val target = safeSearchTarget(name, s.youtubeRestricted)
        if (target != null && (s.safeSearch || target.startsWith("restrict"))) return Decision.Rewrite(target)
    }
    if (listed(ALWAYS_ALLOWED, name)) return Decision.Allow
    if (s.closeLoopholes && listed(DOH_HOSTS, name)) return Decision.Block(BlockReason.LOOPHOLE)
    if (s.adult && (listed(ADULT_DOMAINS, name) || looksAdult(name))) return Decision.Block(BlockReason.ADULT)
    if (s.gambling && (listed(GAMBLING_DOMAINS, name) || looksLikeGambling(name))) return Decision.Block(BlockReason.GAMBLING)
    return Decision.Allow
}
