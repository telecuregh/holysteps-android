package com.holysteps.app.localonly

import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.UsageEvents
import com.holysteps.app.data.net.Net
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * v2 usage counts (analytics-events.md). The validator below is a line-for-line copy of the rules in the server's
 * metricsCore.ts cleanBatch / cleanV2, so a batch the phone builds is checked the way the server checks it. (The same
 * batches are also written to USAGE_VECTORS_OUT, when set, so the real server code can check them: see the report.)
 */
class UsageEventsTest {
    private val serverFeatures = ("home faith_tab fitness_tab wellness_tab profile settings search plans backup privacy trust how kids web_limits " +
        "bible listen journal prayer_list fasting devotion verses verse_memory reading_plan prayer_guide comfort declare quiz " +
        "chat duels church prayerwall readtogether familyrelay garden spirit tradition sermon stories studies " +
        "bible_walk bible_map ancient journeys audio_sanctuary music hymns faith_family report " +
        "walks fitness pedometer wearables leagues habitcircles prayer_walk safety form_coach workouts programs treadmill challenges " +
        "freedom mind mindlib sleep light cycle cyclecircles skin men wtools bp headache helper family " +
        "teen reminders rewards community groups live widgets explain").split(" ")

    // ── a copy of the server's v2 validation (metricsCore.ts) ──
    private val evRe = Regex("^([a-z]{2,10})\\.([a-z][a-z0-9_]{0,31})$")
    private val hrRe = Regex("^([a-z][a-z0-9_]{0,31})\\.(\\d{2})$")
    private val segValues = mapOf(
        "pid" to listOf("none", "faith", "fitness", "cycle", "wellness", "complete", "family", "church", "other"),
        "mode" to listOf("faith", "wellness"), "lang" to listOf("en", "es", "other"), "age" to listOf("d0", "d1_7", "d8_30", "d31p"))
    private val counters = FeatureUse.ALLOWED

    /** null = the server refuses the whole batch (400). Otherwise the number of ev entries it would store. */
    private fun serverAccepts(b: JSONObject): Int? {
        val fields = listOf("day", "app", "ver", "os", "cc", "plan", "counts"); val optional = listOf("seg", "ev", "hr", "crash")
        val keys = b.keys().asSequence().toList()
        if (!fields.all { it in keys } || !keys.all { it in fields || it in optional }) return null
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(b.getString("day"))) return null
        if (b.getString("app") != "android") return null
        if (!Regex("^\\d{1,3}\\.\\d{1,3}(\\.\\d{1,4})?$").matches(b.getString("ver"))) return null
        val os = b.getString("os"); if (!Regex("^\\d{1,2}$").matches(os) || os.toInt() !in 8..17) return null
        if (!Regex("^[A-Z]{2}$").matches(b.getString("cc"))) return null
        if (b.getString("plan") !in listOf("free", "paid")) return null
        val v2 = optional.any { b.has(it) }
        val counts = b.getJSONObject("counts")
        if (counts.length() == 0 && !v2) return null
        for (k in counts.keys()) {
            val v = counts.get(k); if (v !is Int || v < 0 || v > 999) return null
            if (!Regex("^[a-z0-9_]{1,40}$").matches(k)) return null
            if (k in FeatureUse.AREA_FLAGS && v > 1) return null
        }
        var stored = 0
        b.optJSONObject("seg")?.let { s -> for (k in s.keys()) { if (segValues[k]?.contains(s.getString(k)) != true) return null } }
        if (b.has("seg") && b.optJSONObject("seg") == null) return null
        b.optJSONObject("ev")?.let { e ->
            if (e.length() > 300) return null
            for (k in e.keys()) {
                val m = evRe.matchEntire(k) ?: return null
                val v = e.get(k); if (v !is Int || v < 0 || v > 999) return null
                val kind = m.groupValues[1]; val id = m.groupValues[2]
                val ok = when (kind) {
                    "fail" -> id in "relay rooms ai web_plan sub content config push launch integrity other".split(" ")
                    "step" -> id in "first_open notice_ok first_feature three_features first_backup first_reminder first_plans_view first_checkout first_paid linked_phone".split(" ")
                    "ckplan", "buyplan" -> id in "faith fitness cycle wellness complete family church other".split(" ")
                    "open", "use", "first", "lock", "plans", "checkout", "buy", "err", "slow" -> id in serverFeatures
                    else -> false
                }
                if (!ok || v == 0) continue
                if (id in UsageEvents.HEALTH && kind == "use") continue
                stored++
            }
        }
        b.optJSONObject("hr")?.let { h ->
            if (h.length() > 300) return null
            for (k in h.keys()) {
                val m = hrRe.matchEntire(k) ?: return null
                val v = h.get(k); if (m.groupValues[2].toInt() > 23 || v !is Int || v < 0 || v > 999) return null
                // the server drops (never refuses) wellness ids here; the phone must not send them at all
                assertFalse("no hour for a wellness area: $k", m.groupValues[1] in UsageEvents.HEALTH)
            }
        }
        if (b.has("crash") && b.get("crash") != 0 && b.get("crash") != 1) return null
        return stored
    }

    private fun sampleStored(): Map<String, Int> = mapOf(
        "e:open.bible" to 4, "e:use.bible" to 1, "e:lock.chat" to 2, "e:plans.chat" to 1, "e:first.quiz" to 1, "e:step.first_feature" to 1,
        "e:open.cycle" to 7, "e:use.cycle" to 3, "e:checkout.chat" to 1, "e:ckplan.faith" to 1, "e:buy.chat" to 1, "e:buyplan.faith" to 1,
        "e:err.bible" to 1, "e:slow.listen" to 2, "e:fail.relay" to 1, "e:fail.metrics" to 4, "e:open.made_up" to 3, "e:zzz.bible" to 1,
        "e:open.sleep" to 12, "e:lock.bp" to 1,
        "h:app.07" to 1, "h:app.21" to 2, "h:bible.07" to 3, "h:cycle.08" to 2, "h:bible.99" to 1, "h:nonsense.07" to 1, "x:crash" to 1,
    )

    @Test fun featureListsAreTheServers() {
        assertEquals(serverFeatures, UsageEvents.FEATURES)
        assertEquals(setOf("freedom", "mind", "mindlib", "sleep", "light", "cycle", "cyclecircles", "skin", "men", "wtools", "bp", "headache", "helper", "family", "wellness_tab"), UsageEvents.HEALTH)
        assertTrue(UsageEvents.HEALTH.all { it in UsageEvents.FEATURE_SET })
    }

    @Test fun v2BatchPassesTheServerValidatorAndKeepsOnlyKnownNames() {
        val seg = UsageEvents.Seg("none", "faith", "en", "d8_30")
        val b = FeatureUse.batch("2026-12-16", "1.5.0", "15", "US", false, mapOf("app_opened" to 3, "bible_read" to 1), sampleStored(), seg)
        assertNotNull("the server must accept it", serverAccepts(b))
        val ev = b.getJSONObject("ev"); val hr = b.getJSONObject("hr")
        // unknown kinds, ids and the metrics route itself never leave the phone; wellness: open is 0/1, no use, no hours
        for (bad in listOf("open.made_up", "zzz.bible", "fail.metrics", "use.cycle")) assertFalse(bad, ev.has(bad))
        assertEquals(1, ev.getInt("open.cycle")); assertEquals(1, ev.getInt("open.sleep")); assertEquals(1, ev.getInt("first.quiz")); assertEquals(1, ev.getInt("step.first_feature"))
        assertEquals(4, ev.getInt("open.bible")); assertEquals(1, ev.getInt("lock.bp"))
        assertTrue(hr.has("app.07") && hr.has("bible.07")); for (bad in listOf("cycle.08", "bible.99", "nonsense.07")) assertFalse(bad, hr.has(bad))
        assertEquals(1, b.getInt("crash"))
        assertEquals(setOf("pid", "mode", "lang", "age"), b.getJSONObject("seg").keys().asSequence().toSet())
        assertEquals(b.getJSONObject("seg").getString("age"), "d8_30")
        // a v1-compatible batch (no v2 at all) is unchanged
        val v1 = FeatureUse.batch("2026-12-16", "1.5.0", "15", "US", true, mapOf("app_opened" to 1))
        assertEquals(setOf("day", "app", "ver", "os", "cc", "plan", "counts"), v1.keys().asSequence().toSet())
        assertNotNull(serverAccepts(v1))
        File(System.getenv("USAGE_VECTORS_OUT") ?: return).writeText(JSONArray().put(b).put(v1).toString())
    }

    @Test fun eventsOnlyBatchAndCapsAndBadValues() {
        val only = FeatureUse.batch("2026-12-16", "1.5.0", "15", "US", false, emptyMap(), mapOf("e:open.bible" to 2), UsageEvents.Seg("other", "wellness", "es", "d0"))
        assertEquals(0, only.getJSONObject("counts").length()); assertNotNull(serverAccepts(only))
        val big = (0 until 400).associate { "e:open.bible" to 5000 } + mapOf("e:use.bible" to 100000)
        val b = FeatureUse.batch("2026-12-16", "1.5.0", "15", "US", false, mapOf("app_opened" to 1), big, null)
        assertEquals(999, b.getJSONObject("ev").getInt("open.bible")); assertNotNull(serverAccepts(b))
        val many = (0 until 40).associate { "h:app.${"%02d".format(it % 24)}" to 1 } // duplicate keys collapse; never over the cap
        assertTrue(UsageEvents.addV2(JSONObject(), many, null).optJSONObject("hr")!!.length() <= 24)
    }

    @Test fun routeMapping() {
        val m = mapOf("bible_reader" to "bible", "bible/jn" to "bible", "bible_studies" to "studies", "bible_sermons" to "sermon", "sermon_notes" to "sermon",
            "devotional" to "devotion", "journeys" to "journeys", "season/3" to "journeys", "verses" to "verse_memory", "prayer_list" to "prayer_list",
            "pray_about/12" to "prayer_list", "prayer_garden" to "garden", "prayer_walk" to "prayer_walk", "testimony_wall" to "prayerwall", "duels" to "duels",
            "duel_challenge?code=ab" to "duels", "music_hymns" to "hymns", "music" to "music", "sanctuary/abc" to "audio_sanctuary", "true_stories" to "stories",
            "walk" to "fitness_tab", "walk_session" to "walks", "mindful_walk" to "walks", "walk_live?go=1" to "walks", "walk_safety" to "safety", "safety" to "safety",
            "programs" to "programs", "program/5" to "programs", "treadmill" to "treadmill", "challenges" to "challenges", "leagues" to "leagues", "form_coach" to "form_coach",
            "community" to "community", "circles" to "groups", "church/9" to "church", "family_relay" to "familyrelay", "habit_circles" to "habitcircles",
            "reading_together/1" to "readtogether", "faith_family" to "faith_family", "chat" to "chat", "home" to "home", "faith" to "faith_tab",
            "cycle" to "cycle", "cycle_log" to "cycle", "her_cycle" to "cycle", "cycle_circles" to "cyclecircles", "baby" to "family", "np_sessions" to "family",
            "new_parents" to "family", "preg_tools" to "family", "freedom_urge" to "freedom", "sleep" to "sleep", "mood" to "mind", "mind/hub" to "mind", "headaches" to "headache",
            "blood_pressure" to "bp", "skin_journal" to "skin", "men_mood" to "men", "mens_health" to "men", "trends" to "wellness_tab", "vitality" to "wellness_tab",
            "settings" to "settings", "profile" to "profile", "pricing" to "plans", "rewards" to "rewards", "my_reminders" to "reminders", "live_room?ct=1" to "live",
            "backup" to "backup", "search" to "search", "trust" to "trust", "how_it_works" to "how", "local_privacy" to "privacy", "journal" to "journal", "health_connect" to "wearables")
        for ((r, f) in m) assertEquals(r, f, UsageEvents.featureForRoute(r))
        for (kids in listOf("kids", "kids_mode/abc", "kids_anything")) assertNull(kids, UsageEvents.featureForRoute(kids))
        assertNull(UsageEvents.featureForRoute("onboarding")); assertNull(UsageEvents.featureForRoute(null)); assertNull(UsageEvents.featureForRoute(""))
        // every id a route maps to is on the server's list
        for (f in m.values) assertTrue(f, f in UsageEvents.FEATURE_SET)
    }

    @Test fun planGroupsSegmentsAndAge() {
        for ((p, g) in mapOf("plan_faith" to "faith", "plan_fitness" to "fitness", "plan_cycle" to "cycle", "plan_wellness" to "wellness", "plan_complete" to "complete",
            "faith_year" to "faith", "complete_month" to "complete", "couple_year" to "family", "family_6" to "family", "church50" to "church", "church_year" to "church", "streak_shield_5" to "other", "" to "other"))
            assertEquals(p, g, UsageEvents.planGroupOf(p))
        assertEquals("none", UsageEvents.pidOf(emptySet())); assertEquals("faith", UsageEvents.pidOf(setOf("faith")))
        assertEquals("complete", UsageEvents.pidOf(setOf("faith", "fitness", "cycle", "wellness"))); assertEquals("other", UsageEvents.pidOf(setOf("faith", "cycle")))
        assertEquals(listOf("en", "es", "other"), listOf("en", "es-419", "de").map { UsageEvents.langOf(it) })
        for ((d, a) in mapOf("2026-12-01" to "d0", "2026-12-02" to "d1_7", "2026-12-08" to "d1_7", "2026-12-09" to "d8_30", "2026-12-31" to "d8_30", "2027-01-01" to "d31p"))
            assertEquals(d, a, UsageEvents.ageBucket(d, "2026-12-01"))
    }

    @Test fun failedRequestRoutes() {
        val b = "https://holysteps.org/holysteps/api/"
        for ((u, r) in mapOf("v2/relay/open" to "relay", "v2/rooms/x" to "rooms", "ai/chat" to "ai", "v2/sub/check" to "sub", "v2/config" to "config", "v2/integrity/android" to "integrity",
            "v2/content/key" to "content", "sermons/list" to "content", "v2/web/launch" to "launch", "v2/web/push/x" to "push", "v2/web/plans" to "web_plan", "whatever" to "other"))
            assertEquals(u, r, UsageEvents.routeOf(b + u))
        assertNull(UsageEvents.routeOf(b + "metrics/daily")); assertNull(UsageEvents.routeOf(b + "v2/la/events")); assertNull(UsageEvents.routeOf("https://holysteps.org/other"))
        for (id in listOf("relay", "rooms", "ai", "sub", "config", "integrity", "content", "launch", "push", "web_plan", "other")) assertTrue(UsageEvents.allowedEvent("fail", id))
    }

    @Test fun statusTableKeepsTheDayUnlessAcceptedOrRefusedForGood() {
        assertTrue(UsageEvents.verdict(204, "") is UsageEvents.Verdict.Delete)
        assertTrue(UsageEvents.verdict(400, """{"code":"bad_request"}""") is UsageEvents.Verdict.Delete)
        for (code in listOf(429, 500, 502, 503, 404, 401)) assertTrue("$code", UsageEvents.verdict(code, "") is UsageEvents.Verdict.Keep)
        assertTrue(UsageEvents.verdict(403, """{"code":"integrity_required"}""") is UsageEvents.Verdict.KeepStop)
        assertTrue(UsageEvents.verdict(403, """{"code":"update_required"}""") is UsageEvents.Verdict.KeepStop)
        assertTrue(UsageEvents.verdict(403, "not json") is UsageEvents.Verdict.Keep)
        val p = UsageEvents.verdict(403, """{"code":"pow_required","bits":17,"slot":123}""") as UsageEvents.Verdict.Pow
        assertEquals(17, p.bits); assertEquals(123L, p.slot)
    }

    @Test fun deliverSendsThePassOrAStampAndFollowsTheTable() {
        // with a pass: X-HS-Integrity only, one try
        var seen = listOf<Map<String, String>>()
        var v = UsageEvents.deliver("PASS") { h -> seen = seen + listOf(h); Net.Response(204, "") }
        assertTrue(v is UsageEvents.Verdict.Delete); assertEquals(listOf(mapOf("X-HS-Integrity" to "PASS")), seen)
        // 403 integrity_required with a pass: keep, no retry
        seen = emptyList()
        v = UsageEvents.deliver("PASS") { h -> seen = seen + listOf(h); Net.Response(403, """{"code":"integrity_required"}""") }
        assertTrue(v is UsageEvents.Verdict.KeepStop); assertEquals(1, seen.size)
        // no pass: a stamp that the server's rule accepts; pow_required twice then a third answer is kept
        seen = emptyList()
        v = UsageEvents.deliver(null) { h -> seen = seen + listOf(h); Net.Response(403, """{"code":"pow_required","bits":18,"slot":${UsageEvents.slotNow()}}""") }
        assertTrue(v is UsageEvents.Verdict.Keep); assertEquals(3, seen.size)
        assertTrue(seen.all { it.keys == setOf("X-HS-Pow") })
        val (slot, salt) = seen[1]["X-HS-Pow"]!!.split(".")
        assertTrue(Regex("^[A-Za-z0-9_-]{8,32}$").matches(salt)); assertTrue(UsageEvents.leadingZeroBits(UsageEvents.stampHash("metrics", slot.toLong(), salt)) >= 18)
        val first = seen[0]["X-HS-Pow"]!!.split("."); assertTrue(UsageEvents.leadingZeroBits(UsageEvents.stampHash("metrics", first[0].toLong(), first[1])) >= 16)
        // no pass, server accepts the first stamp
        assertTrue(UsageEvents.deliver(null) { Net.Response(204, "") } is UsageEvents.Verdict.Delete)
        // network error: null (the day is kept)
        assertNull(UsageEvents.deliver(null) { throw java.io.IOException("offline") })
        assertNull(UsageEvents.deliver("PASS") { throw java.io.IOException("offline") })
        // the headers pass the Net guard
        for (h in listOf("X-HS-Pow", "X-HS-Integrity")) assertTrue(h in Net.ALLOWED_HEADERS)
        Net.Guard.check(Net.Request("https://holysteps.org/holysteps/api/metrics/daily", "{}", mapOf("Content-Type" to "application/json", "X-HS-Pow" to "1.abcdefgh")))
    }

    @Test fun powStampMatchesTheServerRule() {
        // vector made with the server's own stampHash (pow.ts): sha256("hs-pow-v1|metrics|7|abc12345")
        val h = UsageEvents.stampHash("metrics", 7, "abc12345").joinToString("") { "%02x".format(it) }
        assertEquals(64, h.length)
        val s = UsageEvents.solveStamp("metrics", 12, 42, "Zq0Xw9aB1c")
        assertTrue(s.startsWith("42.Zq0Xw9aB1c"))
        assertTrue(UsageEvents.leadingZeroBits(UsageEvents.stampHash("metrics", 42, s.substringAfter('.'))) >= 12)
        File(System.getenv("USAGE_POW_OUT") ?: return).writeText(JSONObject().put("hash", h).put("stamp", UsageEvents.solveStamp("metrics", 16, UsageEvents.slotNow(), UsageEvents.randomPrefix())).toString())
    }

    @Test fun neverFreeTextOrIdsAndTeenKidsGuardsRemain() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val fu = File(main, "kotlin/com/holysteps/app/data/FeatureUse.kt").readText()
        val ue = File(main, "kotlin/com/holysteps/app/data/UsageEvents.kt").readText()
        assertTrue(fu.contains("private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen"))
        assertTrue(fu.contains("private fun allowedCtx(): Context? { val c = app ?: return null; return if (quiet || !isOn(c)) null else c }"))
        for (src in listOf(fu, ue)) for (bad in listOf("Authorization", "UUID", "installId", "ANDROID_ID", "trial", "hotline", "988", "getStackTrace", ".stackTrace", "e.message", "t.message")) assertFalse(bad, src.contains(bad, ignoreCase = true))
        // nothing is stored in a wellness area beyond a flag, and no event kind takes anything but a fixed id
        assertTrue(UsageEvents.isFlag("open", "cycle")); assertFalse(UsageEvents.allowedEvent("use", "cycle")); assertTrue(UsageEvents.allowedEvent("lock", "cycle"))
        assertFalse(UsageEvents.allowedEvent("open", "kids_anything")); assertFalse(UsageEvents.allowedEvent("open", "journal entry 5"))
        // the crash marker writes no stack and no message; "problem" details stay local
        assertTrue(fu.contains("o.put(\"x:crash\", 1)"))
    }
}
