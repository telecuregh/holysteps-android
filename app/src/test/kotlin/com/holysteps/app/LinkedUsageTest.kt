package com.holysteps.app

import com.holysteps.app.data.LinkedRules
import com.holysteps.app.data.net.Net
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Mirrors test/webappLinked.test.ts: closed rules, wellness areas never named, no free text or numbers, the gates, the verdicts. */
class LinkedUsageTest {
    private val secrets = listOf("Wisdom for my family", "Kofi", "Grateful for a quiet morning", "ama@example.com", "Accra")
    private val now = 1_800_000_000_000L
    private fun ev(n: String, p: Map<String, String> = emptyMap(), t: Long = now - 1000) = LinkedRules.Event(n, t, p)

    /** The guard the owner asked for: every string is a slug or a bucket, the time is the only number, the body has only the five fields. */
    private fun assertClean(b: JSONObject) {
        val json = b.toString()
        for (s in secrets) assertFalse("leaked $s", json.contains(s))
        assertEquals(setOf("app", "events", "id", "seg", "ver"), b.keys().asSequence().toSet())
        assertTrue(LinkedRules.ID_RE.matches(b.getString("id")))
        assertEquals(setOf("plan", "lang", "age", "tenure"), b.getJSONObject("seg").keys().asSequence().toSet())
        val evs = b.getJSONArray("events")
        for (i in 0 until evs.length()) {
            val e = evs.getJSONObject(i)
            assertTrue(e.keys().asSequence().all { it in setOf("n", "t", "p") })
            assertTrue(LinkedRules.knownEvent(e.getString("n")))
            e.optJSONObject("p")?.let { p ->
                assertTrue(p.length() <= 4)
                for (k in p.keys()) { val v = p.get(k); assertTrue("$k is a string", v is String); assertTrue("$k=$v", Regex("^[a-z][a-z0-9_]*$").matches(v as String) && !Regex("\\d{2}").containsMatchIn(v)) }
            }
        }
        assertFalse("the phone's own guard accepts it", Net.Guard.hasForbidden(json))
    }

    @Test fun idIs32LowercaseHexFromSixteenBytes() {
        val id = LinkedRules.newId(ByteArray(16) { (it * 17).toByte() })
        assertTrue(LinkedRules.ID_RE.matches(id)); assertEquals(32, id.length)
        assertEquals("00112233445566778899aabbccddeeff", LinkedRules.newId(ByteArray(16) { (it * 17).toByte() }))
        assertThrows(IllegalArgumentException::class.java) { LinkedRules.newId(ByteArray(8)) }
    }

    @Test fun supportIdReadsInGroupsOfFour() {
        assertEquals("0011 2233 4455 6677 8899 aabb ccdd eeff", LinkedRules.supportId("00112233445566778899aabbccddeeff"))
        assertNull(LinkedRules.supportId("device-1234")); assertNull(LinkedRules.supportId(null))
    }

    @Test fun slugsHaveNoNumbersOrText() {
        assertTrue(LinkedRules.isSlug("bible")); assertTrue(LinkedRules.isSlug("save_failed")); assertTrue(LinkedRules.isSlug("tab2"))
        for (bad in listOf("120", "bp_120", "Grateful for a quiet morning", "ama@example.com", "", "a".repeat(41), "Bible", "day_14")) assertFalse(bad, LinkedRules.isSlug(bad))
    }

    @Test fun propertiesBreakingTheRulesAreDroppedNeverSent() {
        val e = LinkedRules.sanitize("journal_opened", now, mapOf("s" to "journal", "feature" to secrets[2], "d" to "12", "note" to "spotting", "code" to "120"))!!
        assertEquals(mapOf("s" to "journal"), e.p)
        assertEquals("short", LinkedRules.sanitize("screen", now, mapOf("d" to "short"))!!.p["d"])
        assertNull(LinkedRules.sanitize("not_an_event", now)); assertNull(LinkedRules.sanitize("Screen", now))
        assertEquals(4, LinkedRules.sanitize("screen", now, mapOf("s" to "a", "from" to "b", "feature" to "c", "code" to "d", "src" to "e"))!!.p.size)
    }

    @Test fun healthAreasAreNeverNamed() {
        for (s in listOf("cycle", "bp", "bp_cuff", "men_mood", "freedom", "baby", "family_baby", "profile_wellness", "wearables", "mindlib_item", "fitness_energy", "temperature", "sleep_stories", "blood_pressure")) assertEquals(s, "health_area", LinkedRules.coarsen(s))
        for (s in listOf("bible", "walk", "treadmill", "plans", "journal", "today")) assertEquals(s, LinkedRules.coarsen(s))
        assertEquals("health_area_opened", LinkedRules.sanitize("cycle_opened", now)!!.n)
        assertEquals("health_area_opened", LinkedRules.sanitize("wellness_opened", now)!!.n)
        assertEquals("health_area", LinkedRules.sanitize("paywall_hit", now, mapOf("feature" to "cyclecircles"))!!.p["feature"])
        assertEquals("health_area", LinkedRules.sanitize("upgrade", now, mapOf("plan" to "cycle"))!!.p["plan"])
        assertEquals("faith", LinkedRules.sanitize("upgrade", now, mapOf("plan" to "faith"))!!.p["plan"])
    }

    @Test fun theAppsOwnHealthRoutesAreNeverNamedOnScreens() {
        for (r in listOf("cycle", "cycle_log", "blood_pressure", "bp_cuff", "headaches", "calm_check", "food_water", "mind_tracks", "baby", "np_nights", "freedom_plans", "temperature", "body", "health_helper", "teen_cycle"))
            assertEquals(r, "health_area", com.holysteps.app.data.LinkedUsage.screenSlug(r))
        for (r in listOf("bible", "walk", "treadmill", "plans", "profile", "home")) assertEquals(r, com.holysteps.app.data.LinkedUsage.screenSlug(r))
    }

    @Test fun routesBecomeSlugsWithoutArguments() {
        assertEquals("bible", LinkedRules.slugForRoute("bible"))
        assertEquals("kids_mode", LinkedRules.slugForRoute("kids_mode/{id}"))
        assertEquals("walk", LinkedRules.slugForRoute("walk?from=home"))
        assertEquals("legal", LinkedRules.slugForRoute("legal/privacy"))
        assertNull(LinkedRules.slugForRoute("room12")); assertNull(LinkedRules.slugForRoute(null)); assertNull(LinkedRules.slugForRoute(""))
    }

    @Test fun payloadHoldsNoFreeTextOrNumbersWhateverIsAttached() {
        val events = listOf(
            ev("screen", mapOf("s" to "today")), ev("screen", mapOf("s" to "journal", "from" to "today", "d" to "short")),
            ev("journal_opened", mapOf("s" to "journal", "feature" to secrets[2])), ev("screen", mapOf("s" to "bp", "code" to "120")),
            ev("cycle_opened", mapOf("s" to "cycle", "feature" to "day_14", "note" to "spotting")), ev("error_shown", mapOf("code" to "save_failed", "s" to "journal")),
            ev("upgrade", mapOf("plan" to "faith", "src" to "plans")), ev("paywall_viewed", mapOf("s" to "plans", "feature" to secrets[3])))
        val b = LinkedRules.payload("0123456789abcdef0123456789abcdef", "1.4.412", "free", "en", "week1", events, now)
        assertEquals(8, b.getJSONArray("events").length()); assertClean(b)
        assertEquals("android", b.getString("app")); assertEquals("adult", b.getJSONObject("seg").getString("age"))
        val json = b.toString()
        for (w in listOf("\"cycle\"", "\"bp\"", "\"cycle_opened\"")) assertFalse(w, json.contains(w))
        assertTrue(json.contains("health_area_opened")); assertTrue(json.contains("health_area"))
    }

    @Test fun oldAndFutureEventsAreLeftOut() {
        val b = LinkedRules.payload("0123456789abcdef0123456789abcdef", "1.4.412", "free", "en", "day0",
            listOf(ev("bible_read", t = now - 8 * 86_400_000L), ev("bible_read", t = now + 3_600_000L), ev("bible_read", t = now - 60_000L)), now)
        assertEquals(1, b.getJSONArray("events").length())
    }

    @Test fun batchesAreAtMost200() {
        val b = LinkedRules.payload("0123456789abcdef0123456789abcdef", "1.4.412", "free", "en", "day0", (1..300).map { ev("bible_read", t = now - it) }, now)
        assertEquals(200, b.getJSONArray("events").length())
    }

    @Test fun onlyAnAdultWithCountsOnNoticedAndOkEverSends() {
        fun a(server: Boolean = true, adult: Boolean = true, kids: Boolean = false, counts: Boolean = true, noticed: Boolean = true, off: Boolean = false, ok: Boolean = true) =
            LinkedRules.allowed(server, adult, kids, counts, noticed, off, ok)
        assertTrue(a())
        assertFalse(a(server = false)); assertFalse(a(adult = false)); assertFalse(a(kids = true)); assertFalse(a(counts = false)); assertFalse(a(noticed = false)); assertFalse(a(off = true)); assertFalse(a(ok = false))
        // the notice: only while the server is on, for an adult with counts on, once, never after No thanks
        fun d(server: Boolean = true, adult: Boolean = true, kids: Boolean = false, counts: Boolean = true, noticed: Boolean = true, off: Boolean = false, ok: Boolean = false) =
            LinkedRules.noticeDue(server, adult, kids, counts, noticed, off, ok)
        assertTrue(d())
        assertFalse(d(server = false)); assertFalse(d(adult = false)); assertFalse(d(kids = true)); assertFalse(d(counts = false)); assertFalse(d(noticed = false)); assertFalse(d(off = true)); assertFalse(d(ok = true))
    }

    @Test fun serverAnswersAndConfig() {
        assertEquals(LinkedRules.Verdict.DROP_SENT, LinkedRules.verdict(204)); assertEquals(LinkedRules.Verdict.DROP_SENT, LinkedRules.verdict(400))
        assertEquals(LinkedRules.Verdict.DROP_OFF, LinkedRules.verdict(404)); assertEquals(LinkedRules.Verdict.DROP_WAIT, LinkedRules.verdict(429))
        assertEquals(LinkedRules.Verdict.KEEP, LinkedRules.verdict(500)); assertEquals(LinkedRules.Verdict.KEEP, LinkedRules.verdict(503))
        assertTrue(LinkedRules.serverOn(JSONObject("""{"linked_analytics":true,"linked_analytics_days":60}""")))
        assertEquals(60, LinkedRules.keepDays(JSONObject("""{"linked_analytics":true,"linked_analytics_days":60}""")))
        assertEquals(90, LinkedRules.keepDays(JSONObject("""{"linked_analytics":true,"linked_analytics_days":400}""")))
        for (c in listOf(null, JSONObject("{}"), JSONObject("""{"linked_analytics":"yes"}"""), JSONObject("""{"linked_analytics":false}"""))) assertFalse("$c", LinkedRules.serverOn(c))
    }

    @Test fun tenureAndDurationBuckets() {
        assertEquals(listOf("day0", "week1", "month1", "month3", "older"), listOf(0.5, 3.0, 20.0, 60.0, 200.0).map { LinkedRules.tenure(it) })
        assertEquals(listOf("instant", "short", "medium", "long", "very_long"), listOf(1_000L, 20_000L, 60_000L, 300_000L, 900_000L).map { LinkedRules.durationBucket(it) })
    }

    @Test fun theGuardCatchesALeak() {   // the guard itself works
        val good = JSONObject("""{"id":"0123456789abcdef0123456789abcdef","app":"android","ver":"1.4.412","seg":{"plan":"free","lang":"en","age":"adult","tenure":"week1"},"events":[{"n":"bible_read","t":1}]}""")
        assertClean(good)
        val leak = JSONObject(good.toString()).also { it.getJSONArray("events").put(JSONObject("""{"n":"journal_opened","t":1,"p":{"s":"Grateful for a quiet morning"}}""")) }
        assertThrows(AssertionError::class.java) { assertClean(leak) }
    }

    // ── The optional name for support ──

    private fun ok(raw: String) = (LinkedRules.checkName(raw) as? LinkedRules.NameCheck.Ok)?.name
    private fun bad(raw: String) = LinkedRules.checkName(raw) == LinkedRules.NameCheck.Invalid

    @Test fun nameAcceptsPlainNamesInAnyLanguage() {
        assertEquals("Kofi", ok("  Kofi "))
        assertEquals("Ana Maria", ok("Ana    Maria"))
        assertEquals("Zoë", ok("Zoe\u0308"))          // NFC
        assertEquals("José", ok("Jose\u0301"))
        assertEquals("Mary-Ann O'Neil", ok("Mary-Ann O'Neil"))
        assertEquals("Åsa_2", ok("Åsa_2"))
        assertEquals("李明", ok("李明"))
        assertEquals("J.R. 5", ok("J.R. 5"))
    }

    @Test fun nameEmptyClearsAndShortOrLongIsInvalid() {
        assertEquals(LinkedRules.NameCheck.Empty, LinkedRules.checkName("   "))
        assertEquals(LinkedRules.NameCheck.Empty, LinkedRules.checkName(null))
        assertTrue(bad("A"))
        assertNull(ok("x".repeat(25))); assertTrue(bad("x".repeat(25)))
        assertEquals("x".repeat(24), ok("x".repeat(24)))
        assertEquals("ab", ok("ab"))
    }

    @Test fun nameRejectsContactsLinksAndNumbers() {
        for (s in listOf("kofi@mail", "http://x.co", "see www.x", "WWW.site", "Kofi 123456", "12345678", "1234 5678", "Kofi!", "Kofi#1", "a/b", "<b>hi</b>", "Kofi\ud83d\ude00"))
            assertTrue("should reject $s", bad(s))
        assertEquals("Kofi 12345", ok("Kofi 12345"))
    }

    @Test fun nameBodyHasOnlyIdAppName() {
        val b = LinkedRules.namePayload("a".repeat(32), "Kofi")
        assertEquals(setOf("id", "app", "name"), b.keys().asSequence().toSet())
        assertEquals("android", b.getString("app"))
        assertEquals("", LinkedRules.namePayload("a".repeat(32), "").getString("name"))
        assertFalse(Net.Guard.hasForbidden(b.toString()))
    }

    @Test fun nameIsNeverSentInTeenOrKidsOrBeforeOk() {
        // the same gate as the events: no send unless allowed
        assertFalse(LinkedRules.allowed(true, adult = false, kids = false, countsOn = true, countsNoticeSeen = true, linkedOff = false, okGiven = true))
        assertFalse(LinkedRules.allowed(true, adult = true, kids = true, countsOn = true, countsNoticeSeen = true, linkedOff = false, okGiven = true))
        assertFalse(LinkedRules.allowed(true, adult = true, kids = false, countsOn = true, countsNoticeSeen = true, linkedOff = false, okGiven = false))
        assertFalse(LinkedRules.allowed(true, adult = true, kids = false, countsOn = true, countsNoticeSeen = true, linkedOff = true, okGiven = true))
        assertFalse(LinkedRules.allowed(false, adult = true, kids = false, countsOn = true, countsNoticeSeen = true, linkedOff = false, okGiven = true))
        assertTrue(LinkedRules.allowed(true, adult = true, kids = false, countsOn = true, countsNoticeSeen = true, linkedOff = false, okGiven = true))
    }
}
