package com.holysteps.app.logic

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Wellness mode promises "no Bible, prayer, Christian music or church wording anywhere". These tests scan every
 * piece of Wellness text for faith words, so a leak fails the build instead of reaching a user.
 */
class WellnessModeTest {

    private fun clean(where: String, text: String) {
        val w = firstFaithWord(text)
        assertNull("Faith word \"$w\" in Wellness text at $where: ${text.take(160)}", w)
    }

    private fun cleanAll(where: String, vararg texts: String) = texts.forEachIndexed { i, t -> clean("$where #$i", t) }

    // ── Mode basics ──

    @Test fun unknownOrMissingModeIsFaith() {
        assertEquals(ContentMode.FAITH, ContentMode.fromName(null))
        assertEquals(ContentMode.FAITH, ContentMode.fromName(""))
        assertEquals(ContentMode.FAITH, ContentMode.fromName("SOMETHING_ELSE"))
        assertEquals(ContentMode.WELLNESS, ContentMode.fromName("WELLNESS"))
        assertTrue(ContentMode.FAITH.isFaith)
        assertFalse(ContentMode.WELLNESS.isFaith)
    }

    @Test fun userProfileDefaultsToFaithSoExistingUsersAreUnchanged() {
        assertEquals(ContentMode.FAITH, UserProfile().contentMode)
    }

    @Test fun modeLabelsAreThemselvesClean() {
        // The Wellness blurb is shown to people who pick it, so it must not contain faith words except to say they're absent.
        assertEquals("Wellness", ContentMode.WELLNESS.label)
        assertEquals("Faith", ContentMode.FAITH.label)
    }

    @Test fun eachModeKeepsItsOwnStorage() {
        val faith = mutablePreferencesOf()
        val wellness = mutablePreferencesOf(PrefKeys.CONTENT_MODE to "WELLNESS")
        assertEquals(PrefKeys.JOURNEY_ID, faith.journeyIdKey())
        assertEquals(PrefKeys.WELLNESS_JOURNEY_ID, wellness.journeyIdKey())
        assertEquals(PrefKeys.JOURNEY_START_TOTAL, faith.journeyStartKey())
        assertEquals(PrefKeys.WELLNESS_JOURNEY_START_TOTAL, wellness.journeyStartKey())
        assertEquals(PrefKeys.PRAYER_REQUESTS, faith.requestsKey())
        assertEquals(PrefKeys.INTENTIONS, wellness.requestsKey())
        assertEquals(PrefKeys.CHAT_HISTORY, faith.chatKey())
        assertEquals(PrefKeys.WELLNESS_CHAT_HISTORY, wellness.chatKey())
        assertEquals(PrefKeys.JOURNAL_ENTRIES, faith.journalKey())
        assertEquals(PrefKeys.WELLNESS_JOURNAL_ENTRIES, wellness.journalKey())
        // Four separate keys per mode, none shared.
        val all = listOf(
            faith.journeyIdKey(), faith.journeyStartKey(), faith.requestsKey(), faith.chatKey(), faith.journalKey(),
            wellness.journeyIdKey(), wellness.journeyStartKey(), wellness.requestsKey(), wellness.chatKey(), wellness.journalKey()
        ).map { it.name }
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun activeJourneyDefaultsPerMode() {
        assertEquals(defaultJourneyId(ContentMode.FAITH), mutablePreferencesOf().activeJourneyId())
        assertEquals(defaultJourneyId(ContentMode.WELLNESS), mutablePreferencesOf(PrefKeys.CONTENT_MODE to "WELLNESS").activeJourneyId())
        assertTrue(journeysFor(ContentMode.WELLNESS).any { it.id == defaultJourneyId(ContentMode.WELLNESS) })
        assertTrue(journeysFor(ContentMode.FAITH).any { it.id == defaultJourneyId(ContentMode.FAITH) })
    }

    // ── Calm sessions ──

    @Test fun calmSessionsAreClean() {
        assertTrue("Wellness needs a real session library", WELLNESS_SESSIONS.size >= 12)
        for (s in WELLNESS_SESSIONS) {
            assertTrue("Wellness session ids start with w_: ${s.id}", s.id.startsWith("w_"))
            cleanAll("session ${s.id}", s.title, s.subtitle, s.script)
        }
        assertEquals(WELLNESS_SESSIONS.size, WELLNESS_SESSIONS.map { it.id }.toSet().size)
    }

    @Test fun sessionsParseAndHaveLength() {
        for (s in WELLNESS_SESSIONS) {
            assertTrue("${s.id} has no spoken segments", s.segments.isNotEmpty())
            assertTrue("${s.id} is too short", s.estimatedSeconds >= 60)
        }
    }

    @Test fun everyFaithSessionIdMapsToARealWellnessSession() {
        val wellnessIds = sessionsFor(ContentMode.WELLNESS).map { it.id }.toSet()
        for (j in SANCTUARY_JOURNEYS) {
            val mapped = sessionIdFor(j.id, ContentMode.WELLNESS)
            assertTrue("sessionIdFor(${j.id}) = $mapped is not a Wellness session", mapped in wellnessIds)
            assertEquals(j.id, sessionIdFor(j.id, ContentMode.FAITH))
        }
    }

    @Test fun wellnessSessionsShareNoNarrationWithFaithSessions() {
        // Voice packs are keyed by narration text, so a shared paragraph would play a Faith-voice clip in Wellness.
        fun paras(script: String) = script.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.length > 40 }
        val faithParas = SANCTUARY_JOURNEYS.flatMap { paras(it.script) }.toSet()
        for (s in WELLNESS_SESSIONS) for (p in paras(s.script)) {
            assertFalse("Paragraph shared with a Faith session in ${s.id}: ${p.take(80)}", p in faithParas)
        }
    }

    @Test fun sessionsForPicksTheRightLibrary() {
        assertSame(SANCTUARY_JOURNEYS, sessionsFor(ContentMode.FAITH))
        assertEquals(WELLNESS_SESSIONS + SleepLibrary.CALM_ALL, sessionsFor(ContentMode.WELLNESS))
    }

    @Test fun soundscapeNamesAreClean() {
        for (s in Soundscape.values()) clean("soundscape ${s.name}", s.labelFor(ContentMode.WELLNESS))
        assertEquals("Soft pad", Soundscape.SANCTUARY.labelFor(ContentMode.WELLNESS))
        assertEquals(Soundscape.SANCTUARY.label, Soundscape.SANCTUARY.labelFor(ContentMode.FAITH))
    }

    // ── Daily content ──

    @Test fun reflectionsAreClean() {
        for (zone in EnergyZone.values()) {
            val list = WELLNESS_REFLECTIONS.getValue(zone)
            assertTrue("$zone needs reflections", list.size >= 5)
            for (r in list) cleanAll("reflection ${r.id}", r.theme, r.thought, r.reflection, r.practice)
        }
        assertEquals(ALL_REFLECTIONS.size, ALL_REFLECTIONS.map { it.id }.toSet().size)
        assertNotNull(reflectionOfTheDay(0)); assertNotNull(reflectionOfTheDay(12345))
    }

    @Test fun journalAndWalkPromptsAreClean() {
        assertTrue(WELLNESS_JOURNAL_PROMPTS.isNotEmpty())
        WELLNESS_JOURNAL_PROMPTS.forEachIndexed { i, t -> clean("journal prompt $i", t) }
        MINDFUL_WALK_PROMPTS.forEachIndexed { i, t -> clean("mindful walk prompt $i", t) }
        for (p in DAILY_PRACTICE) cleanAll("practice ${p.title}", p.title, p.hint)
    }

    @Test fun wisdomIsClean() {
        assertTrue(WELLNESS_WISDOM.size >= 8)
        for (w in WELLNESS_WISDOM) {
            cleanAll("wisdom", w.verse, w.reflection, w.prompt)
            assertEquals("Wellness wisdom has no scripture reference", "", w.reference)
        }
    }

    @Test fun energyZoneHeadlinesAreClean() {
        for (z in EnergyZone.values()) clean("headline ${z.name}", z.headlineFor(false))
    }

    @Test fun walkingJourneysAreClean() {
        for (j in WELLNESS_JOURNEYS) {
            cleanAll("journey ${j.id}", j.title, j.subtitle)
            assertTrue(j.stops.isNotEmpty())
            for (s in j.stops) cleanAll("journey ${j.id} stop ${s.name}", s.name, s.story, s.reference)
            assertTrue("stops must lie within the route", j.stops.all { it.atKm in 0.0..j.distanceKm })
        }
        assertEquals(WELLNESS_JOURNEYS.size, WELLNESS_JOURNEYS.map { it.id }.toSet().size)
        assertTrue("Wellness and Faith journey ids must not collide", WELLNESS_JOURNEYS.map { it.id }.none { id -> BIBLE_JOURNEYS.any { it.id == id } })
    }

    // ── Workouts ──

    @Test fun workoutsAreCleanInWellness() {
        for (r in ROUTINES) {
            val w = r.forMode(false)
            cleanAll("routine ${w.id}", w.title, w.summary, w.equipment, w.caution)
            w.steps.forEach { cleanAll("routine ${w.id} step ${it.name}", it.name, it.cue) }
        }
        val prayer = routineById("brisk_prayer_walk", false)!!
        assertEquals("mindful_walk", prayer.externalRoute)
        assertEquals("prayer_walk", routineById("brisk_prayer_walk", true)!!.externalRoute)
    }

    @Test fun faithWorkoutsAreUnchanged() {
        for (r in ROUTINES) assertSame(r, r.forMode(true))
    }

    @Test fun libraryIsCleanForEveryFilter() {
        for (venue in listOf(null, Venue.INDOOR, Venue.OUTDOOR, Venue.EITHER)) for (g in UserGender.values()) for (ls in LifeStage.values()) {
            for (r in libraryRoutines(venue, g, ls, faith = false)) cleanAll("library ${r.id}", r.title, r.summary, *r.steps.map { it.cue }.toTypedArray())
        }
    }

    // ── Levels, plans, circles, explainers ──

    @Test fun levelsAreCleanAndMatchFaithThresholds() {
        assertEquals(FAITH_LEVELS.map { it.minPoints }, WELLNESS_LEVELS.map { it.minPoints })
        assertEquals(FAITH_LEVELS.map { it.number }, WELLNESS_LEVELS.map { it.number })
        WELLNESS_LEVELS.forEach { clean("level ${it.title}", it.title) }
        assertSame(FAITH_LEVELS, levelsFor(ContentMode.FAITH))
        assertSame(WELLNESS_LEVELS, levelsFor(ContentMode.WELLNESS))
        for (pts in listOf(0, 99, 100, 5000, 20000)) {
            assertEquals(FAITH_LEVELS.last { pts >= it.minPoints }.number, levelFor(pts, ContentMode.FAITH).number)
            assertEquals(WELLNESS_LEVELS.last { pts >= it.minPoints }.number, levelFor(pts, ContentMode.WELLNESS).number)
        }
    }

    @Test fun planWordingIsCleanInWellness() {
        for (t in PlanTier.entries) {
            clean("plan name ${t.name}", t.nameFor(false))
            clean("plan tagline ${t.name}", t.taglineFor(false))
            t.addsFor(false).forEach { clean("plan adds ${t.name}", it) }
        }
        assertEquals("Stillness", PlanTier.FAITH.nameFor(false))
        assertEquals(PlanTier.FAITH.displayName, PlanTier.FAITH.nameFor(true))
        // Names are the same in both modes except the one that says Faith.
        for (t in PlanTier.entries.filter { it != PlanTier.FAITH }) assertEquals(t.displayName, t.nameFor(false))
    }

    @Test fun habitCircleTemplatesAreClean() {
        val list = habitTemplatesFor(ContentMode.WELLNESS)
        assertTrue(list.isNotEmpty())
        assertTrue("The Scripture circle is Faith-only", list.none { it.id == "daily_word" })
        for (t in list) cleanAll("circle ${t.id}", t.title, t.habit, t.blurb)
        assertSame(HABIT_TEMPLATES, habitTemplatesFor(ContentMode.FAITH))
    }

    @Test fun habitProofNeedsDifferByMode() {
        for (p in HabitProof.values()) clean("proof ${p.name}", p.needsFor(false))
    }

    @Test fun explainersAreCleanInWellness() {
        val list = Explainers.allFor(ContentMode.WELLNESS)
        assertTrue(list.size > 10)
        for (e in list) cleanAll("explainer ${e.id}", e.title, e.what, e.why, e.privacy, *e.how.toTypedArray())
        assertEquals(Explainers.all.size, Explainers.allFor(ContentMode.FAITH).size)
        assertTrue(Explainers.allFor(ContentMode.WELLNESS).size < Explainers.all.size)
        assertNull("Faith-only features have no Wellness explainer", Explainers.forRoute("duels", ContentMode.WELLNESS))
    }

    // ── AI coach ──

    @Test fun aiPromptIsCleanForEveryone() {
        for (g in UserGender.values()) for (ls in LifeStage.values()) {
            val p = wellnessChatPrompt(UserProfile(name = "Sam", gender = g, lifeStage = ls, contentMode = ContentMode.WELLNESS))
            // The prompt tells the model to stay secular; it must not itself be written from a faith angle.
            clean("ai prompt $g $ls", p.replace("religion", "").replace("spirituality", ""))
            assertTrue(p.contains("non-religious", ignoreCase = true))
        }
    }

    // ── Freedom ──

    @Test fun freedomPlansAreCleanAndComplete() {
        val plans = freedomPlansFor(ContentMode.WELLNESS)
        assertSame(FREEDOM_PLANS, freedomPlansFor(ContentMode.FAITH))
        assertEquals("Wellness has a plan for every Faith plan id", FREEDOM_PLANS.keys, plans.keys)
        for ((id, plan) in plans) {
            assertEquals(id, plan.id)
            cleanAll("plan $id", plan.title, plan.subtitle)
            assertEquals("plan $id must have 30 days", 30, plan.days.size)
            plan.days.forEachIndexed { i, d ->
                cleanAll("plan $id day ${i + 1}", d.title, d.verse, d.reflection, d.prayer, d.step)
                assertEquals("Wellness plans carry no scripture reference", "", d.reference)
                assertTrue("plan $id day ${i + 1} needs a thought", d.verse.isNotBlank())
                assertTrue("plan $id day ${i + 1} needs a commitment", d.prayer.isNotBlank())
                assertTrue("plan $id day ${i + 1} needs a step", d.step.isNotBlank())
                assertTrue("plan $id day ${i + 1} needs a reflection", d.reflection.length > 60)
            }
        }
    }

    @Test fun everyFreedomKindHasAPlan() {
        for (k in FreedomKind.values()) {
            val id = planIdFor(k)
            assertNotNull("no Faith plan for $k", FREEDOM_PLANS[id])
            assertNotNull("no Wellness plan for $k", freedomPlansFor(ContentMode.WELLNESS)[id])
        }
    }

    @Test fun soberPlanSendsToADoctorAndGamblingPlanToLocalCrisisHelp() {
        val sober = freedomPlansFor(ContentMode.WELLNESS).getValue("sober_mind")
        assertTrue(sober.days.any { d -> "talk to a doctor" in (d.reflection + d.step + d.verse + d.prayer) })
        val gambling = freedomPlansFor(ContentMode.WELLNESS).getValue("content")
        assertTrue(gambling.days.any { d -> "local emergency number" in (d.reflection + d.step + d.verse + d.prayer) })
        // No hotline numbers in any plan, Faith or Wellness (HolySteps is used worldwide).
        (FREEDOM_PLANS.values + freedomPlansFor(ContentMode.WELLNESS).values).flatMap { it.days }.forEach { d ->
            assertFalse(d.title, Regex("""\b(988|911)\b|1-8\d\d-""").containsMatchIn(d.reflection + d.step + d.prayer))
        }
    }

    @Test fun freedomProfilesAreCleanInWellness() {
        for (k in FreedomKind.values()) {
            val p = freedomProfile(k, faith = false)
            assertTrue("$k needs thoughts", p.verses.size >= 3)
            for (v in p.verses) { clean("thought $k", v.text); assertEquals("", v.reference) }
            p.tips.forEach { clean("tip $k", it) }
            p.helplines.forEach { cleanAll("helpline $k ${it.name}", it.name, it.detail) }
            p.safetyNote?.let { clean("safety $k", it) }
            assertTrue("$k must keep at least one crisis or help line", p.helplines.isNotEmpty())
        }
    }

    @Test fun freedomFaithProfilesStillHaveScripture() {
        for (k in FreedomKind.values()) {
            val p = freedomProfile(k, faith = true)
            assertTrue(p.verses.all { it.reference.isNotBlank() })
            assertFalse(p.verses.isEmpty())
        }
    }

    @Test fun freedomVerseOfTheDayFollowsMode() {
        for (k in FreedomKind.values()) for (day in listOf(1, 100, 365)) {
            clean("thought of the day $k", freedomVerseOfTheDay(k, day, faith = false).text)
            assertTrue(freedomVerseOfTheDay(k, day, faith = true).reference.isNotBlank())
        }
    }

    @Test fun slipContentIsCleanAndAligned() {
        assertEquals(FREEDOM_SLIP_VERSES.size, WELLNESS_SLIP_THOUGHTS.size)
        assertEquals(4, freedomSlipVerses(false).size)
        WELLNESS_SLIP_THOUGHTS.forEach { clean("slip thought", it.text) }
        clean("slip commitment", WELLNESS_SLIP_COMMITMENT)
        assertSame(FREEDOM_SLIP_VERSES, freedomSlipVerses(true))
        assertEquals(FREEDOM_SLIP_PRAYER, freedomSlipPrayer(true))
        assertEquals(WELLNESS_SLIP_COMMITMENT, freedomSlipPrayer(false))
    }

    @Test fun urgeSessionsAreCleanAndCoverEveryFamily() {
        assertEquals(UrgeFamily.values().size, WELLNESS_URGE_JOURNEYS.size)
        for (j in WELLNESS_URGE_JOURNEYS) {
            assertTrue(j.id.startsWith("wfreedom_urge_"))
            assertTrue(isFreedomJourney(j.id))
            cleanAll("urge ${j.id}", j.title, j.subtitle, j.script)
            assertTrue(j.segments.isNotEmpty())
        }
        for (k in FreedomKind.values().toList<FreedomKind?>() + listOf<FreedomKind?>(null)) {
            val faith = urgeJourneyFor(k, true)
            val well = urgeJourneyFor(k, false)
            assertTrue(faith.id.startsWith("freedom_"))
            assertEquals("w" + faith.id, well.id)
        }
        // Faith and Wellness urge sessions must not share narration (voice packs are keyed by text).
        fun paras(script: String) = script.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.length > 40 }
        val faithParas = FREEDOM_URGE_JOURNEYS.flatMap { paras(it.script) }.toSet()
        for (j in WELLNESS_URGE_JOURNEYS) for (p in paras(j.script)) assertFalse("shared narration in ${j.id}", p in faithParas)
    }

    @Test fun partnerAndTrustedMessagesAreClean() {
        clean("struggling", partnerStrugglingText(false)); clean("slip", partnerSlipText(false)); clean("trusted", trustedText(false))
        partnerEncouragements(false).forEach { clean("encouragement", it) }
        assertEquals(PARTNER_ENCOURAGEMENTS.size, partnerEncouragements(false).size)
        assertEquals(PARTNER_STRUGGLING_TEXT, partnerStrugglingText(true))
        assertEquals(PARTNER_SLIP_TEXT, partnerSlipText(true))
        assertEquals(TRUSTED_TEXT, trustedText(true))
        clean("nudge", PARTNER_NUDGE_TEXT); clean("protection", PARTNER_PROTECTION_TEXT)
        assertTrue("Partner messages must fit the partner message limit", partnerEncouragements(false).all { it.length <= PARTNER_MESSAGE_MAX })
        assertTrue(partnerStrugglingText(false).length <= PARTNER_MESSAGE_MAX)
        assertTrue(partnerSlipText(false).length <= PARTNER_MESSAGE_MAX)
    }

    @Test fun smartRecoveryIsSecular() {
        cleanAll("SMART", HELP_SMART.name, HELP_SMART.detail)
        assertNotNull(HELP_SMART.web)
    }

    @Test fun paywallMessagesAreCleanInWellness() {
        for (r in PaywallReason.values()) clean("paywall ${r.name}", com.holysteps.app.ui.screens.paywallMessage(r, faith = false))
    }

    @Test fun challengeGoalsAreCleanInWellness() {
        for (m in ChallengeMetric.values()) {
            cleanAll("challenge ${m.name}", m.labelFor(false), m.descriptionFor(false))
            assertEquals(m.label, m.labelFor(true))
            assertEquals(m.emoji, m.emojiFor(true))
            assertEquals(m.description, m.descriptionFor(true))
        }
        assertEquals("Daily practice", ChallengeMetric.PRAYER.labelFor(false))
        assertEquals("Daily prayer", ChallengeMetric.PRAYER.labelFor(true))
    }
}
