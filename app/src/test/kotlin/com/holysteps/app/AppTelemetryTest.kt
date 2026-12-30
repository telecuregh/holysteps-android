package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** App monitoring's rules (data/TelemetryRules.kt): screen keys and health masking, batching, hello timing, the phone. */
class AppTelemetryTest {

    // ── Screens: health is never sent by name ──

    /** Every health-revealing route in the app, by the contract's list (Cycle, pregnancy, postpartum, baby, menopause,
     *  mental health hubs and their audio, Freedom, health readings, medicines, mood, Whole You / About you). */
    private val healthRoutes = listOf(
        "cycle", "cycle_log", "cycle_headaches", "cycle_circles", "symptom_severity", "skin_journal", "her_cycle", "partner_coaching",
        "women_care", "preg_tools", "new_parents", "np_helpers", "np_nights", "np_sessions", "np_session/{id}", "np_safety", "baby",
        "vitality", "mind/{hub}", "mind_talks/{hub}", "mind_tracks", "mind_track/{id}", "men_mood", "men_care",
        "freedom", "freedom_urge", "freedom_setup", "freedom_slip", "freedom_settings", "freedom_plan", "freedom_insights",
        "freedom_partner", "freedom_block", "blood_pressure", "numbers", "temperature", "headaches", "body", "trends",
        "health_connect", "calm_check?tag={tag}&session={session}", "food_water", "weekly_report", "health_helper", "about_you", "daily_truth",
    )

    @Test fun everyHealthRouteIsSentAsHealth() {
        healthRoutes.forEach { r ->
            assertEquals(r, "health", ScreenKeys.keyFor(r, faith = true))
            assertEquals(r, "health", ScreenKeys.keyFor(r, faith = false))
        }
        // New routes in these areas are caught by their names too.
        listOf("cycle_new_thing", "freedom_journal", "pregnancy_week", "postpartum_mood", "menopause_tips", "medications", "doctor_summary",
            "whole_you", "check_in", "mood_log", "heart_rate", "glucose", "weight_log", "migraine_diary", "period_calendar")
            .forEach { assertEquals(it, "health", ScreenKeys.keyFor(it)) }
        // Sessions: mental health audio, Freedom, new parents' sessions, cycle and menopause sessions.
        val mind = MindLibrary.ALL.first().journey.id
        listOf(mind, FREEDOM_URGE_JOURNEYS.first().id, "np_first_nights", "follicular_fresh_start").forEach { id ->
            assertEquals(id, "health", ScreenKeys.keyFor("sanctuary/{id}") { if (it == "id") id else null })
        }
        assertTrue(SANCTUARY_JOURNEYS.filter { it.moment == SanctuaryMoment.CYCLE || it.moment == SanctuaryMoment.MENOPAUSE }
            .all { j -> ScreenKeys.sessionKey(j.id) == "health" })
    }

    @Test fun ordinaryRoutesMapToTheirKeys() {
        val expected = mapOf(
            "home" to "home", "faith" to "faith", "walk" to "fitness", "profile" to "profile", "audio" to "listen",
            "bible?book={book}&ch={ch}" to "bible_reader", "bible_studies" to "bible_studies", "devotional" to "devotionals",
            "prayer_list" to "prayer_list", "verses" to "verse_memory", "duels" to "duels", "bible_quiz" to "quiz",
            "music_hymns" to "hymns", "music" to "music", "sleep" to "sleep", "kids" to "other", "true_stories" to "true_stories",
            "walk_live?go={go}&venue={venue}&plan={plan}&prayer={prayer}" to "walk", "coach_routine/{id}" to "workout",
            "form_coach" to "form_coach", "programs" to "programs", "challenges" to "challenges", "leagues" to "leagues",
            "rewards" to "rewards", "habit_circles" to "circles", "testimony_wall" to "testimonies", "church/{id}" to "church",
            "live_room?ct={ct}&cid={cid}&rid={rid}" to "live_rooms", "pricing" to "plans", "account" to "account",
            "backup" to "backup", "link_computer" to "link_computer", "search" to "search", "my_reminders" to "notifications",
            "onboarding" to "onboarding", "wellness_profile" to "profile", "mens_health" to "health", "breath_pace" to "breathe", "mindful_walk" to "walk",
            "journeys" to "journeys",
            "join?c={c}&t={t}" to "community", "legal/{doc}" to "settings", "prayer_garden" to "prayer_garden",
        )
        expected.forEach { (route, key) -> assertEquals(route, key, ScreenKeys.keyFor(route, faith = true)) }
        // Wellness mode: the Faith tab, the chat and the Listen screen have their own keys.
        assertEquals("wellness", ScreenKeys.keyFor("faith", faith = false))
        assertEquals("wellness", ScreenKeys.keyFor("chat", faith = false))
        assertEquals("calm", ScreenKeys.keyFor("audio", faith = false))
        // A session is never sent by name.
        fun session(id: String?) = ScreenKeys.keyFor("sanctuary/{id}") { if (it == "id") id else null }
        assertEquals("declarations", session("decl_morning_01"))
        assertEquals("sermon", session("sermon_faith_01"))
        assertEquals("breathe", session("breath_box_5"))
        assertEquals("sanctuary", session("bold_morning"))
        assertEquals("sanctuary", session(null))
        // Unknown routes, and keys off the allowlist, are "other".
        assertEquals("other", ScreenKeys.keyFor("brand_new_screen"))
        assertEquals("other", ScreenKeys.keyFor(null))
        assertEquals("other", ScreenKeys.allowed("cycle_log"))
        assertEquals("paywall", ScreenKeys.allowed("paywall"))
    }

    /** Every route the NavHost really has: an allowlisted key, and nothing that sounds like health goes out by name. */
    @Test fun everyNavHostRouteIsCovered() {
        val nav = listOf(File("src/main/kotlin/com/holysteps/app/navigation/Navigation.kt"), File("app/src/main/kotlin/com/holysteps/app/navigation/Navigation.kt"))
            .first { it.exists() }.readText()
        val screens = Regex("""object (\w+)\s*:\s*Screen\("([^"]+)"""").findAll(nav).associate { it.groupValues[1] to it.groupValues[2] }
        val routes = Regex("""composable\(\s*(?:route\s*=\s*)?(?:"([^"]*)"|Screen\.(\w+)\.route)""").findAll(nav)
            .map { m -> m.groupValues[1].ifEmpty { screens.getValue(m.groupValues[2]) } }.toSet()
        assertTrue("found ${routes.size} routes", routes.size > 100)
        val healthWords = Regex("cycle|freedom|preg|baby|np_|mind/|mind_t|mood|symptom|blood|temperature|headache|health_|about_you|daily_truth|men_care|women_care|vitality|new_parents")
        routes.forEach { r ->
            val key = ScreenKeys.keyFor(r, faith = true)
            assertTrue("$r -> $key", key in ScreenKeys.ALLOWLIST)
            if (healthWords.containsMatchIn(r)) assertEquals("$r must be masked", "health", key)
        }
        healthRoutes.forEach { assertTrue("$it is a real route", it in routes) }
        // Every route has a key of its own except these few, which are "other" on purpose (Kids profiles are never
        // named: COPPA, teen legal package §4.1).
        assertEquals(setOf("journal", "how_it_works", "wake_alarm", "morning_light", "habits", "year_review", "kids", "kids_mode/{id}"),
            routes.filter { ScreenKeys.keyFor(it) == "other" }.toSet())
    }

    // ── Batching ──

    @Test fun batchesHoldAtMostAHundredAndKeepTheirOrder() {
        val b = ScreenBatch(cap = 500)
        repeat(250) { b.add(if (it % 2 == 0) "home" else "bible", 1_000_000L + it * 5_000L) }
        assertEquals(250, b.size)
        val first = b.take(100)
        assertEquals(100, first.size)
        assertEquals(1_000_000L, first.first().second)
        assertEquals(100, b.take(100).size)
        val last = b.take(100)
        assertEquals(50, last.size)
        assertEquals(0, b.size)
        // A failed post goes back in front, in order.
        b.add("walk", 9_000_000L)
        b.putBack(last)
        assertEquals(51, b.size)
        assertEquals(last, b.take(50))
        assertEquals("walk", b.take(100).single().first)
        // The same screen again within two seconds is one event; later, it counts again.
        b.add("home", 1_000L); b.add("home", 2_500L); b.add("home", 4_000L)
        assertEquals(2, b.size)
        b.clear()
        // Full: the oldest go first.
        val small = ScreenBatch(cap = 3)
        listOf("a", "b", "c", "d").forEachIndexed { i, k -> small.add(k, i * 10_000L) }
        assertEquals(listOf("b", "c", "d"), small.take(100).map { it.first })
        assertEquals(100, AppTelemetry.MAX_PER_POST)
    }

    // ── Hello timing ──

    @Test fun helloOnColdStartUpdateAndLongAbsence() {
        val build = 375
        assertEquals("launch", TelemetryRules.foregroundEvent(coldStart = true, savedBuild = null, build = build, awayMs = null))   // first launch
        assertEquals("launch", TelemetryRules.foregroundEvent(true, 375, build, null))
        assertEquals("update", TelemetryRules.foregroundEvent(true, 374, build, null))
        assertEquals("resume", TelemetryRules.foregroundEvent(false, 375, build, 30 * 60_000L))
        assertNull(TelemetryRules.foregroundEvent(false, 375, build, 29 * 60_000L))
        assertNull(TelemetryRules.foregroundEvent(false, 375, build, null))
        assertFalse(TelemetryRules.isUpdate(null, build))
        assertFalse(TelemetryRules.isUpdate(375, build))
        assertTrue(TelemetryRules.isUpdate(370, build))
        assertEquals(listOf(30_000L, 120_000L, 480_000L), (1..3).map { TelemetryRules.backoffMs(it) })
    }

    // ── The "Share app activity with HolySteps" switch in every hello ──

    @Test fun helloCarriesTheActivitySwitch() {
        val on = TelemetryRules.putActivity(org.json.JSONObject(), on = true, setAt = null)
        assertTrue(on.getBoolean("activity"))
        assertFalse(on.has("activitySetAt"))   // never flipped: no time, so an older "no" on the server stays
        val off = TelemetryRules.putActivity(org.json.JSONObject().put("installId", "x"), on = false, setAt = 1_796_400_000_000L)
        assertFalse(off.getBoolean("activity"))
        assertEquals(1_796_400_000_000L, off.getLong("activitySetAt"))
        assertEquals("x", off.getString("installId"))
        assertFalse(TelemetryRules.putActivity(org.json.JSONObject(), true, 0L).has("activitySetAt"))
        // Since 1.4.392 no hello is sent at all (subpoena-free): AppTelemetry makes no network call.
        val src = (File("src/main/kotlin/com/holysteps/app/data/AppTelemetry.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/data/AppTelemetry.kt")).readText()
        assertFalse(src.contains("Vault.request") || src.contains("HttpURLConnection") || src.contains("/app/hello"))
    }

    // ── The phone ──

    @Test fun emulatorAndTestLabDetection() {
        assertTrue(TelemetryRules.isTestLab("true"))
        assertFalse(TelemetryRules.isTestLab(null))
        assertFalse(TelemetryRules.isTestLab("false"))
        // Android Studio emulators.
        assertTrue(TelemetryRules.looksLikeEmulator("google/sdk_gphone64_arm64/emu64a:15/AE3A.240806.005/12228598:user/release-keys",
            "sdk_gphone64_arm64", "Google", "google", "emu64a", "sdk_gphone64_arm64", "ranchu"))
        assertTrue(TelemetryRules.looksLikeEmulator("generic/sdk/generic:7.0/NYC/123:eng/test-keys", "Android SDK built for x86", "unknown", "generic", "generic", "sdk", "goldfish"))
        assertTrue(TelemetryRules.looksLikeEmulator("x", "Custom Phone", "Genymotion", "generic", "vbox86p", "vbox86p", "vbox86"))
        // Real phones.
        assertFalse(TelemetryRules.looksLikeEmulator("samsung/e3quew/e3q:15/AP3A.240905.015.A2/S938USQU1AYA1:user/release-keys",
            "SM-S938U", "samsung", "samsung", "e3q", "e3quew", "qcom"))
        assertFalse(TelemetryRules.looksLikeEmulator("google/husky/husky:15/AP4A.250105.002/12701944:user/release-keys",
            "Pixel 8 Pro", "Google", "google", "husky", "husky", "husky"))
    }

    @Test fun installerClassAndFriendlyName() {
        assertEquals("play", TelemetryRules.installerKey("com.android.vending"))
        assertEquals("galaxy", TelemetryRules.installerKey("com.sec.android.app.samsungapps"))
        assertEquals("sideload", TelemetryRules.installerKey("com.google.android.packageinstaller"))
        assertEquals("sideload", TelemetryRules.installerKey(null))
        assertEquals("tablet", TelemetryRules.deviceClass(600))
        assertEquals("phone", TelemetryRules.deviceClass(411))
        assertEquals("Galaxy S25 Ultra", TelemetryRules.friendlyName("samsung", "SM-S938U", null))
        assertEquals("Galaxy S22 Ultra", TelemetryRules.friendlyName("samsung", "SM-S908U1", "Sam's phone"))
        assertEquals("Pixel 8 Pro", TelemetryRules.friendlyName("Google", "Pixel 8 Pro", null))
        assertEquals("Galaxy A56 5G", TelemetryRules.friendlyName("samsung", "SM-A566B", "Galaxy A56 5G"))
        // A phone renamed after its owner never sends the name.
        assertNull(TelemetryRules.friendlyName("samsung", "SM-A566B", "Samuel's A56"))
        assertNull(TelemetryRules.friendlyName("samsung", "SM-A566B", "My phone"))
        assertNull(TelemetryRules.friendlyName("motorola", "moto g", "Kitchen"))
        assertNull(TelemetryRules.friendlyName("samsung", "SM-A566B", null))
    }
}
