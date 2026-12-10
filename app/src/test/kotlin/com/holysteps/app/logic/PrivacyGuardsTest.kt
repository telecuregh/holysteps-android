package com.holysteps.app.logic

import com.holysteps.app.data.*
import com.holysteps.app.firebase.ProfileFields
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Guards for the Dec 2026 privacy fixes: each test fails if a broken promise comes back. Pure logic where there is
 * some; otherwise a check of the source (as AppTelemetryTest does), for code that needs a phone to run.
 */
class PrivacyGuardsTest {
    private fun src(path: String): String =
        (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    /** The body of `fun name(` up to the next top-level member (good enough for these short functions). */
    private fun body(file: String, name: String): String {
        val s = src(file)
        val i = s.indexOf("fun $name(")
        assertTrue("fun $name not found in $file", i >= 0)
        val end = s.indexOf("\n    fun ", i + 1).let { if (it < 0) s.length else it }
        return s.substring(i, end)
    }

    // ── S3 / D4: leagues are opt-in, with a nickname ──────────────────────────────────────────────────────────────

    @Test fun leaguesAreOptInWithANickname() {
        assertFalse("nobody is in a league by default", LeagueUiState().joined)
        assertEquals("Walker 4821", LeagueConsent.nicknameFor(4821))
        assertTrue(LeagueConsent.isNickname(LeagueConsent.nicknameFor(1000)) && LeagueConsent.isNickname(LeagueConsent.nicknameFor(99999)))
        assertFalse(LeagueConsent.isNickname("Believer1234"))
        assertEquals("Walker 1234", LeagueConsent.displayName(showName = false, realName = "Sam Danquah", nickname = "Walker 1234"))
        assertEquals("Sam Danquah", LeagueConsent.displayName(showName = true, realName = "Sam Danquah", nickname = "Walker 1234"))
        assertEquals("Walker 1234", LeagueConsent.displayName(showName = true, realName = "  ", nickname = "Walker 1234"))
        // Every way into a league checks the person's own choice first, and the row only ever carries the nickname or
        // the name they chose to show.
        assertTrue(body("data/AppViewModel.kt", "loadLeague").contains("LeagueConsent.inLeague"))
        assertTrue(body("data/AppViewModel.kt", "loadLeague").contains("setLeagueOptIn(uid, true)"))
        assertTrue("no opt-in is written for someone who hasn't chosen", body("data/AppViewModel.kt", "loadLeague").contains("!askingToKeep"))
        val sync = body("data/AppViewModel.kt", "syncLeagueProgress")
        assertTrue(sync.contains("LeagueConsent.inLeague") && sync.contains("LeagueConsent.displayName"))
        // Until an earlier player answers, only the nickname shows (their name needs them to have joined).
        assertTrue(sync.contains("LeagueConsent.showName(ctx) && LeagueConsent.optedIn(ctx)"))
        // Leaving deletes the row and takes the uid off the list (the rules' leave flow), and says no on the account.
        val leave = body("firebase/FirebaseRepository.kt", "leaveLeague")
        assertTrue(leave.contains("removeLeagueMember") && leave.contains("arrayRemove(uid)"))
        assertTrue(body("data/AppViewModel.kt", "leaveLeague").contains("setLeagueOptIn(uid, false)"))
        assertEquals("leagueOptIn", ProfileFields.LEAGUE_OPT_IN)
    }

    // ── Owner rule (Dec 8, 23:25): earlier league players keep their place and are asked ──────────────────────────

    @Test fun earlierLeaguePlayersAreAskedAndKeepTheirPlace() {
        // Opened Leagues, or moved a level by competing: played. Placed automatically and never looked: not played.
        assertTrue(LeagueConsent.playedBefore(hadLeague = true, sawLeagues = true, tier = DEFAULT_LEAGUE_TIER))
        assertTrue(LeagueConsent.playedBefore(hadLeague = true, sawLeagues = false, tier = DEFAULT_LEAGUE_TIER - 1))
        assertTrue(LeagueConsent.playedBefore(hadLeague = true, sawLeagues = false, tier = DEFAULT_LEAGUE_TIER + 1))
        assertFalse(LeagueConsent.playedBefore(hadLeague = true, sawLeagues = false, tier = DEFAULT_LEAGUE_TIER))
        assertFalse(LeagueConsent.playedBefore(hadLeague = true, sawLeagues = false, tier = null))
        assertFalse("not in a league now: nobody is put back in one", LeagueConsent.playedBefore(hadLeague = false, sawLeagues = true, tier = 2))
        // Sign-in sorts earlier members (keep and ask, or take out) instead of taking everyone out.
        val vm = src("data/AppViewModel.kt")
        assertTrue(vm.contains("LeagueConsent.sortEarlierMembers("))
        assertFalse(vm.contains("LeagueConsent.removeAutoRow("))
        // The level is never reset by the opt-in work.
        val consent = src("data/LeagueConsent.kt")
        assertFalse(consent.contains("remove(PrefKeys.LEAGUE_TIER)") || consent.contains("[PrefKeys.LEAGUE_TIER] ="))
        assertEquals("Keep competing in leagues?", LeagueConsent.KEEP_TITLE)
    }

    // ── S15: no step totals or prayer streak on the account; trust days only for step groups ─────────────────────────

    @Test fun theAccountNeverCarriesStepTotalsOrThePrayerStreak() {
        val p = ProfileFields.privateProfile("Walker 1234", 1000, 1L, "1.4.386")
        assertFalse(p.containsKey("weeklySteps") || p.containsKey("prayerStreak"))
        assertEquals(listOf("weeklySteps", "prayerStreak"), ProfileFields.OLD_TOTALS)
        val upsert = body("firebase/FirebaseRepository.kt", "upsertPublicProfile")
        assertFalse(upsert.contains("doc.weeklySteps") || upsert.contains("doc.prayerStreak"))
        assertTrue(upsert.contains("FieldValue.delete()"))
        // The step-trust report sends daily totals only for someone in a step group (or settling a money challenge).
        assertFalse(StepSharing.needed(league = false, churchShares = false, missions = false))
        assertTrue(StepSharing.needed(league = true, churchShares = false, missions = false))
        assertTrue(StepSharing.needed(league = false, churchShares = true, missions = false))
        assertTrue(StepSharing.needed(league = false, churchShares = false, missions = true))
        assertTrue(src("security/TrustReporter.kt").contains("if (force || com.holysteps.app.data.StepSharing.needed(app))"))
    }

    // ── S4: AI off by default, typed chat only unless "Use my data with AI" ──────────────────────────────────────────

    @Test fun aiIsOffByDefaultAndSendsNoDataUnlessAllowed() {
        val s = AppState()
        assertFalse(s.aiFeaturesOn); assertFalse(s.aiUseMyData); assertFalse(s.aiHealthContext)
        // Off for new people; someone who already used AI keeps it on (owner rule), with "Use my data" off.
        // Teen Mode turns AI off whatever was chosen before.
        assertTrue(src("data/AppViewModel.kt").contains("aiFeaturesOn = !TeenMode.isTeen && (prefs[PrefKeys.AI_FEATURES] ?: AiDataUse.usedBefore("))
        assertFalse("a new install has no AI history", AiDataUse.usedBefore(null, null, null))
        assertFalse(AiDataUse.usedBefore("[]", " [] ", ""))
        assertTrue(AiDataUse.usedBefore("[{\"role\":\"user\"}]", null, null))
        assertTrue(AiDataUse.usedBefore(null, "[{}]", null))
        assertTrue(AiDataUse.usedBefore(null, null, "2026-12-01"))
        assertTrue(src("data/AppViewModel.kt").contains("aiUseMyData = prefs[PrefKeys.AI_USE_MY_DATA] ?: false"))
        // Notes and the walk check need both switches; health needs all three.
        assertFalse(AiDataUse.mayUseActivity(aiOn = true, useMyData = false))
        assertFalse(AiDataUse.mayUseActivity(aiOn = false, useMyData = true))
        assertTrue(AiDataUse.mayUseActivity(aiOn = true, useMyData = true))
        assertFalse(AiDataUse.mayUseHealth(aiOn = true, useMyData = false, healthOn = true))
        // Since 1.4.392 health details never go to AI, whatever the switches say (subpoena-free).
        assertFalse(AiDataUse.mayUseHealth(aiOn = true, useMyData = true, healthOn = true))
        // Typed chat: nothing personal in the prompt's profile.
        val me = UserProfile(name = "Sam", gender = UserGender.MALE, goals = setOf("Walk more"))
        val sent = AiDataUse.chatProfile(me, useMyData = false)
        assertEquals("", sent.name); assertTrue(sent.goals.isEmpty()); assertEquals(UserGender.UNSET, sent.gender)
        assertEquals(me, AiDataUse.chatProfile(me, useMyData = true))
        // The chat adds this week's steps and walks only with "Use my data with AI", and so do the daily notes.
        val chat = body("data/AppViewModel.kt", "sendChatMessage")
        assertTrue(chat.contains("if (useMyData) \"\\n\" + coachContext(current) else \"\""))
        assertTrue(body("data/AppViewModel.kt", "refreshLivingFaithMessage").contains("AiDataUse.mayUseActivity"))
        assertTrue(body("data/AppViewModel.kt", "refreshAdaptiveCoachNote").contains("AiDataUse.mayUseActivity"))
        assertTrue(body("data/AppViewModel.kt", "requestWalkAiCheck").contains("AiDataUse.mayUseActivity"))
    }

    // ── S4 / monitoring: the screen timeline is off by default; city/country only, no phone name ─────────────────────

    @Test fun screenTimelineIsOffByDefaultAndTheHelloCarriesNoPersonalDetails() {
        assertFalse(TelemetryRules.timelineOn(saved = null, oldChoice = null))
        assertFalse(TelemetryRules.timelineOn(saved = null, oldChoice = false))
        assertTrue(TelemetryRules.timelineOn(saved = null, oldChoice = true))
        assertTrue(TelemetryRules.timelineOn(saved = true, oldChoice = null))
        assertFalse(TelemetryRules.timelineOn(saved = false, oldChoice = true))
        assertEquals("Galaxy S25 Ultra", TelemetryRules.modelName("samsung", "SM-S938U"))
        assertNull(TelemetryRules.modelName("samsung", "SM-X999"))
        val t = src("data/AppTelemetry.kt")
        assertFalse("the phone's own name is never read", t.contains("\"device_name\""))
        assertFalse("no time zone: location is city and country, from the server", t.contains("\"timezone\""))
    }

    // ── Map tiles: never the sign-in token ───────────────────────────────────────────────────────────────────────

    @Test fun mapTilesCarryNoSignInToken() {
        val m = src("ui/screens/WalkMap.kt")
        assertFalse(m.contains("getIdToken"))
        assertFalse(m.contains("\"Authorization\""))
        assertTrue(m.contains("X-Firebase-AppCheck"))
    }

    // ── S14: App Check ships (monitor mode) ──────────────────────────────────────────────────────────────────────

    @Test fun appCheckIsInstalledFirst() {
        val gradle = (File("build.gradle.kts").takeIf { it.exists() && it.readText().contains("android {") } ?: File("app/build.gradle.kts")).readText()
        assertTrue(gradle.contains("implementation(\"com.google.firebase:firebase-appcheck-playintegrity\")"))
        assertTrue(gradle.contains("debugImplementation(\"com.google.firebase:firebase-appcheck-debug\")"))
        val start = body("HolyStepsApp.kt", "startApp")
        assertTrue(start.trimStart().lines()[1].contains("AppCheckSetup.install(this)"))
    }

    // ── S5: the church prayer map stays on the phone ─────────────────────────────────────────────────────────────

    @Test fun churchPrayerMapIsLocalOnly() {
        val c = ChurchCenter(39.95, -75.16)
        var raw = PrayerMapLocal.merge(null, c, listOf("10_10", "10_11", "bad", "99_99"), "2026-12-08")
        raw = PrayerMapLocal.merge(raw, c, listOf("10_10"), "2026-12-09")
        val sq = PrayerMapLocal.read(raw, c).toMap()
        assertEquals(setOf("10_10", "10_11"), sq.keys)
        assertEquals(2L, sq.getValue("10_10").walks)
        assertEquals("2026-12-09", sq.getValue("10_10").lastDay)
        // A leader moved the map: it starts again.
        assertTrue(PrayerMapLocal.read(raw, ChurchCenter(40.10, -75.16)).isEmpty())
        assertTrue(PrayerMapLocal.read(PrayerMapLocal.merge(raw, ChurchCenter(40.10, -75.16), listOf("1_1"), "d"), c).isEmpty())
        assertTrue(PrayerMapLocal.read("not json", c).isEmpty())
        // Nothing is uploaded, and the screen shows only this phone's squares.
        assertFalse(src("data/AppViewModel.kt").contains("repo.addPrayerWalk"))
        assertTrue(body("data/AppViewModel.kt", "addPrayerWalkToChurches").contains("PrayerMapLocal.add"))
        assertFalse(src("data/AppViewModel.kt").contains("observePrayerSquares"))
        assertFalse(src("ui/screens/ChurchCareScreens.kt").contains("ch.prayerSquares"))
    }

    // ── S6: no prayer prompts near hospitals, clinics or care homes ──────────────────────────────────────────────

    @Test fun noPrayerPromptsNearHealthCare() {
        for (k in PlaceKind.HEALTH_CARE) {
            assertFalse(PrayerWords.covers(k, faith = true)); assertFalse(PrayerWords.covers(k, faith = false))
        }
        assertEquals(setOf(PlaceKind.HOSPITAL, PlaceKind.CARE, PlaceKind.CLINIC), PlaceKind.HEALTH_CARE)
        assertTrue(PrayerWords.covers(PlaceKind.SCHOOL, faith = true))
        // Even if the server still lists them, they are dropped when a map square is read.
        val json = """{"v":1,"cell":"1997_-3758","at":1,"p":[
            ["h1","hospital","General Hospital",39.95,-75.16,39.951,-75.159],
            ["c1","clinic","Walk-in Clinic",39.95,-75.16,39.95,-75.16],
            ["n1","care","Sunrise Care Home",39.95,-75.16,39.95,-75.16],
            ["s1","school","Lincoln Elementary",39.95,-75.16,39.95,-75.16]],"s":[]}"""
        val cell = PlaceCells.parse(json, "1997_-3758")
        assertNotNull(cell)
        assertEquals(listOf("s1"), cell!!.places.map { it.id })
        // The sick are still prayed for, in the neighborhood prayers no place sets off.
        val homes = PrayerWords.all(faith = true).getValue(PlaceKind.HOMES)
        assertTrue(homes.any { "sick" in it && "care for them" in it })
        assertTrue(PrayerWords.all(faith = false).getValue(PlaceKind.HOMES).any { "unwell" in it })
    }

    // ── S10: Month and Year walk statistics are free ─────────────────────────────────────────────────────────────

    @Test fun monthAndYearWalkStatsAreFree() {
        val stats = src("ui/screens/WalkSummaryScreens.kt")
        assertFalse(stats.contains("p != StatPeriod.WEEK && !canPlus"))
        assertTrue(stats.contains("val locked = false"))
        // No plan advertises them as paid any more.
        for (f in listOf("data/Plans.kt", "data/UpgradeMoments.kt", "ui/screens/WebPlansPaywall.kt"))
            assertFalse("$f still sells month and year statistics", src(f).contains("month and year statistics"))
    }
}
