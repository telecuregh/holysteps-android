package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Walk Safety's pure rules: who sees what, when a position is sent, how the SOS text reads, and that the app and the security rules agree. */
class SafetyLogicTest {
    private fun walk(updatedAt: Long, shareUntil: Long = 0, sos: Boolean = false, dueAt: Long = 0) = SafetyWalk(
        uid = "u1", name = "Ama", activity = "WALK", lat = 5.6, lng = -0.19, accuracyM = 8.0, speedMps = 1.4, distanceM = 1200.0,
        startedAt = 0, updatedAt = updatedAt, shareUntil = shareUntil, dueAt = dueAt, sos = sos
    )

    @Test fun circleSizeFollowsThePlan() {
        assertEquals(SAFETY_FREE_CIRCLE_MAX, SafetyLogic.circleLimit(0))
        assertEquals(SAFETY_FREE_CIRCLE_MAX, SafetyLogic.circleLimit(5))
        assertEquals(SAFETY_FAMILY_CIRCLE_MAX, SafetyLogic.circleLimit(6))
        assertEquals(4, SAFETY_FREE_CIRCLE_MAX); assertEquals(10, SAFETY_FAMILY_CIRCLE_MAX)
    }

    @Test fun freshnessIsLiveStaleOrEnded() {
        val now = 1_000_000L
        assertEquals(ShareFreshness.LIVE, SafetyLogic.freshness(walk(now - 10_000), now))
        assertEquals(ShareFreshness.LIVE, SafetyLogic.freshness(walk(now - SafetyLogic.LIVE_MS), now))
        assertEquals(ShareFreshness.STALE, SafetyLogic.freshness(walk(now - SafetyLogic.LIVE_MS - 1), now))
        assertEquals(ShareFreshness.ENDED, SafetyLogic.freshness(walk(now - 5_000, shareUntil = now - 1), now))
        assertEquals(ShareFreshness.LIVE, SafetyLogic.freshness(walk(now - 5_000, shareUntil = now + 60_000), now))
    }

    @Test fun agoAndUntilTextRead() {
        assertEquals("just now", SafetyLogic.agoText(3_000))
        assertEquals("30 sec ago", SafetyLogic.agoText(30_000))
        assertEquals("5 min ago", SafetyLogic.agoText(5 * 60_000))
        assertEquals("3 h ago", SafetyLogic.agoText(3 * 3_600_000L))
        assertEquals("2 d ago", SafetyLogic.agoText(2 * 86_400_000L))
        assertEquals("just now", SafetyLogic.agoText(-500))
        assertEquals("12 min", SafetyLogic.untilText(12 * 60_000))
        assertEquals("1 min", SafetyLogic.untilText(1))                          // rounds up, never shows 0 while time is left
        assertEquals("1 h 05 min", SafetyLogic.untilText(65 * 60_000))
        assertEquals("0 min", SafetyLogic.untilText(-5))
    }

    @Test fun publishingIsPacedAndKeepsAHeartbeat() {
        val last = SafetyLogic.PublishedFix(5.6, -0.19, 100_000)
        assertTrue(SafetyLogic.shouldPublish(null, 5.6, -0.19, 100_000))                                  // first fix always goes
        assertFalse(SafetyLogic.shouldPublish(last, 5.7, -0.19, 100_000 + 2_000))                          // too soon, even if far
        assertFalse(SafetyLogic.shouldPublish(last, 5.6, -0.19, 100_000 + 12_000))                         // hasn't moved
        assertTrue(SafetyLogic.shouldPublish(last, 5.6005, -0.19, 100_000 + 12_000))                       // ~55 m
        assertTrue(SafetyLogic.shouldPublish(last, 5.6, -0.19, 100_000 + SafetyLogic.HEARTBEAT_MS))       // still here
    }

    @Test fun distanceIsRight() {
        assertEquals(0.0, SafetyLogic.distanceM(5.6, -0.19, 5.6, -0.19), 1e-6)
        assertEquals(111_195.0, SafetyLogic.distanceM(0.0, 0.0, 1.0, 0.0), 100.0)
    }

    @Test fun coordinatesAreValidated() {
        assertTrue(SafetyLogic.validCoords(5.6, -0.19))
        assertFalse(SafetyLogic.validCoords(0.0, 0.0))                           // "no fix" placeholder
        assertFalse(SafetyLogic.validCoords(91.0, 0.0))
        assertFalse(SafetyLogic.validCoords(0.0, 181.0))
        assertFalse(SafetyLogic.validCoords(Double.NaN, 1.0))
        assertFalse(SafetyLogic.validCoords(1.0, Double.POSITIVE_INFINITY))
    }

    @Test fun inviteCodesAreFoundInPastedText() {
        assertEquals("ABCD2345", SafetyLogic.parseInvite("abcd-2345"))
        assertEquals("ABCD2345", SafetyLogic.parseInvite("  ABCD 2345  "))
        assertEquals("ABCD2345", SafetyLogic.parseInvite("Join me, code ABCD-2345. It works once and expires in 24 hours."))
        assertNull(SafetyLogic.parseInvite("hello"))
        assertNull(SafetyLogic.parseInvite("ABC-1234"))                          // too short
        assertNull(SafetyLogic.parseInvite("ABCD-0123"))                         // 0 and 1 are never in a code
        assertEquals("ABCD-2345", SafetyLogic.inviteDisplay("abcd2345"))
        // The share text carries a code that parses back to itself.
        assertEquals("ABCD2345", SafetyLogic.parseInvite(SafetyLogic.inviteShareText("ABCD2345")))
    }

    @Test fun sosTextGivesALocationOrAdmitsItHasNone() {
        val t = SafetyLogic.smsBody("Ama", 5.6, -0.19)
        assertTrue(t, t.startsWith("SOS from Ama."))
        assertTrue(t, t.contains("https://maps.google.com/?q=5.60000,-0.19000"))
        assertTrue(SafetyLogic.smsBody("", 5.6, -0.19).startsWith("SOS. I need help."))
        assertTrue(SafetyLogic.smsBody("Ama", null, null).contains("couldn't get a location"))
        assertTrue(SafetyLogic.smsBody("Ama", 0.0, 0.0).contains("couldn't get a location"))
        assertFalse(SafetyLogic.smsBody("Ama", 91.0, 5.0).contains("maps.google"))
    }

    @Test fun emergencyNumbersAreCleaned() {
        assertEquals("911", SafetyLogic.cleanEmergencyNumber("911"))
        assertEquals("112", SafetyLogic.cleanEmergencyNumber(" 1 1 2 "))
        assertEquals("+233302772446", SafetyLogic.cleanEmergencyNumber("+233 30-277-2446"))
        assertNull(SafetyLogic.cleanEmergencyNumber("91"))
        assertNull(SafetyLogic.cleanEmergencyNumber("call me"))
        assertNull(SafetyLogic.cleanEmergencyNumber("911; rm"))
        assertNull(SafetyLogic.cleanEmergencyNumber("1234567890123456"))
    }

    @Test fun activeAlertsKeepOnlyTheLatestUnresolvedPerPerson() {
        val now = 100 * 3_600_000L
        fun a(id: String, uid: String, kind: String, at: Long) = SafetyAlert(id, uid, uid, kind, at, 5.6, -0.19)
        val feed = listOf(
            a("1", "ama", "SOS", now - 3_600_000),
            a("2", "ama", "SAFE", now - 3_000_000),               // she cancelled: cleared
            a("3", "kofi", "OVERDUE", now - 600_000),
            a("4", "yaw", "SOS", now - 30 * 3_600_000L),          // more than a day old: no longer active
            a("5", "esi", "SOS", now - 900_000),
            a("6", "esi", "ARRIVED", now - 100_000)               // not an alarm, but it is her latest word
        )
        val active = SafetyLogic.activeAlerts(feed, now)
        assertEquals(setOf("kofi", "esi").minus("esi"), active.keys)             // only Kofi is still unresolved
        assertEquals("OVERDUE", active["kofi"]!!.kind)
    }

    @Test fun walkDocHasExactlyTheKeysTheSecurityRulesAllow() {
        val doc = SafetyLogic.walkDoc("  Ama  ", "WALK", 5.6000049, -0.1900051, 8.0, 1.4, 1200.0, 1, 2, 3, 4, false)
        val rules = listOf(File("../firestore.rules"), File("firestore.rules")).first { it.exists() }.readText()
        val block = Regex("""function safetyWalkClean\(d\)\s*\{\s*return d\.keys\(\)\.hasOnly\(\[([^\]]*)\]""").find(rules)
        assertNotNull("safetyWalkClean not found in firestore.rules", block)
        val allowed = Regex("""'([A-Za-z]+)'""").findAll(block!!.groupValues[1]).map { it.groupValues[1] }.toSet()
        assertEquals(allowed, doc.keys)
        assertEquals("Ama", doc["displayName"])
        assertEquals(5.6, doc["lat"] as Double, 1e-9)                              // rounded to 5 places (about a meter)
        assertEquals(-0.19001, doc["lng"] as Double, 1e-9)
    }

    @Test fun walkDocKeepsEverythingInsideTheRulesLimits() {
        val d = SafetyLogic.walkDoc("x".repeat(500), "ACTIVITY-NAME-THAT-IS-FAR-TOO-LONG", 5.6, -0.19, -3.0, 999.0, 9e9, 1, 2, 3, 4, true)
        assertTrue((d["displayName"] as String).length <= 80)
        assertTrue((d["activity"] as String).length <= 16)
        assertTrue(d["accuracy"] as Double >= 0.0)
        assertTrue(d["speedMps"] as Double <= 120.0)
        assertTrue(d["distanceM"] as Double <= 1_000_000.0)
        assertEquals("A friend", SafetyLogic.walkDoc("   ", "WALK", 5.6, -0.19, 1.0, 1.0, 1.0, 1, 2, 3, 4, false)["displayName"])
    }

    @Test fun chosenDurationsAreSane() {
        assertEquals(1, SafetyLogic.clampShareHours(0)); assertEquals(8, SafetyLogic.clampShareHours(99)); assertEquals(4, SafetyLogic.clampShareHours(4))
        assertTrue(SafetyLogic.SHARE_HOURS.all { it in 1..SafetyLogic.MAX_SHARE_HOURS })
        assertEquals(0, SafetyLogic.DUE_MINUTES.first())                         // "no timer" is always available
        assertTrue(SafetyLogic.DUE_MINUTES.drop(1).all { it >= 15 })
    }

    @Test fun reachNoteNeverOverpromises() {
        assertTrue(SafetyText.reachNote(0, 0).contains("only one"))
        assertEquals("Everyone in your circle was alerted.", SafetyText.reachNote(3, 3))
        assertTrue(SafetyText.reachNote(3, 0).contains("Phone them"))
        assertTrue(SafetyText.reachNote(4, 1).startsWith("1 of 4"))
    }

    @Test fun limitNoteMentionsTheBiggerPlanOnlyWhenItHelps() {
        // Fitness increases the limit on every store. SELF_UPDATE controls APK updates only.
        val note = SafetyText.limitNote(SAFETY_FREE_CIRCLE_MAX)
        assertTrue(note.contains("Fitness plan"))
        assertTrue(note.contains(SAFETY_FAMILY_CIRCLE_MAX.toString()))
        assertFalse(note.contains("Family plan"))
        assertFalse(SafetyText.limitNote(SAFETY_FAMILY_CIRCLE_MAX).contains("plan"))
    }

    @Test fun honestLimitsAreStatedAndNothingPromisesTooMuch() {
        assertTrue(SafetyText.HONEST_LIMITS.contains("emergency services"))
        val all = listOf(SafetyText.TITLE, SafetyText.TAGLINE, SafetyText.HONEST_LIMITS, SafetyText.WHAT_THEY_SEE, SafetyText.TIMER_HELP,
            SafetyText.SOS_HELP, SafetyText.NO_NOTIFICATIONS, SafetyText.INVITE_NOTE, SafetyLogic.inviteShareText("ABCD2345"),
            SafetyText.limitNote(4), SafetyText.reachNote(3, 1), SafetyLogic.smsBody("Ama", 5.6, -0.19))
        for (t in all) {
            assertFalse(t, Regex("""(?i)\b(guarantee[sd]?|always safe|100%|never fails|cannot fail)\b""").containsMatchIn(t))
        }
    }

    @Test fun safetyWordingIsTheSameInFaithAndWellnessMode() {
        val all = listOf(SafetyText.TITLE, SafetyText.TAGLINE, SafetyText.HONEST_LIMITS, SafetyText.WHAT_THEY_SEE, SafetyText.TIMER_HELP,
            SafetyText.SOS_HELP, SafetyText.NO_NOTIFICATIONS, SafetyText.INVITE_NOTE, SafetyLogic.inviteShareText("ABCD2345"),
            SafetyText.limitNote(4), SafetyText.limitNote(10), SafetyText.reachNote(3, 1), SafetyLogic.smsBody("Ama", 5.6, -0.19))
        for (t in all) assertFalse("faith wording in: $t", looksFaith(t))
        // And in the screens and notifications themselves (the visible strings live in these files).
        val root = listOf(File("src/main/kotlin/com/holysteps/app"), File("app/src/main/kotlin/com/holysteps/app")).first { it.isDirectory }
        for (f in listOf("data/SafetyPush.kt", "ui/screens/SafetyScreens.kt")) {
            val strings = Regex(""""((?:[^"\\\n]|\\.)*)"""").findAll(File(root, f).readText()).map { it.groupValues[1] }.filter { it.length > 3 }
            for (s in strings) assertFalse("faith wording in $f: $s", looksFaith(s))
        }
    }
}

/** The outbox: the order calls reach the circle in, what is merged, and what is given up. */
class SafetyOutboxTest {
    private fun op(id: String, action: String, kind: String = "", checkin: Boolean = false, at: Long = 0, tries: Int = 0) =
        SafetyOp(id, action, kind, null, null, checkin, at, tries)

    @Test fun sosAndSafeGoFirstInTheOrderTheyWereMade() {
        var l = emptyList<SafetyOp>()
        l = SafetyOutbox.add(l, op("1", "alert", "START"), 40)
        l = SafetyOutbox.add(l, op("2", "due"), 40)
        l = SafetyOutbox.add(l, op("3", "alert", "SOS"), 40)
        l = SafetyOutbox.add(l, op("4", "alert", "SAFE"), 40)
        assertEquals("3", SafetyOutbox.next(l)!!.id)                         // the SOS before anything else
        l = SafetyOutbox.afterSend(l, "3", delivered = true)
        assertEquals("4", SafetyOutbox.next(l)!!.id)                         // then "I'm safe", never before the SOS
        l = SafetyOutbox.afterSend(l, "4", delivered = true)
        assertEquals("1", SafetyOutbox.next(l)!!.id)
        l = SafetyOutbox.afterSend(l, "1", delivered = true)
        assertEquals("2", SafetyOutbox.next(l)!!.id)
        l = SafetyOutbox.afterSend(l, "2", delivered = true)
        assertNull(SafetyOutbox.next(l))
    }

    @Test fun onlyTheNewestTimerIsKeptAndACheckInIsNeverLost() {
        var l = emptyList<SafetyOp>()
        l = SafetyOutbox.add(l, op("a", "due", checkin = true), 40)
        l = SafetyOutbox.add(l, op("b", "alert", "SOS"), 40)
        l = SafetyOutbox.add(l, op("c", "due"), 40)
        assertEquals(listOf("b", "c"), l.map { it.id })                      // the old timer call is gone, the new one is after the SOS
        assertTrue(l.last().checkin)                                          // the person's answer still counts
        l = SafetyOutbox.add(l, op("d", "rename"), 40)
        l = SafetyOutbox.add(l, op("e", "rename"), 40)
        assertEquals(1, l.count { it.action == "rename" })
    }

    @Test fun aFailedTryIsCountedAndOnlyNonUrgentCallsAreGivenUp() {
        var l = listOf(op("s", "alert", "SOS", tries = SafetyOutbox.MAX_TRIES + 5), op("x", "alert", "START", tries = SafetyOutbox.MAX_TRIES - 1))
        l = SafetyOutbox.afterSend(l, "s", delivered = false)
        assertEquals(SafetyOutbox.MAX_TRIES + 6, l.first { it.id == "s" }.tries)   // an SOS keeps trying until it is too old
        l = SafetyOutbox.afterSend(l, "x", delivered = false)
        assertNull(l.firstOrNull { it.id == "x" })
        assertEquals(l, SafetyOutbox.afterSend(l, "missing", delivered = true))
    }

    @Test fun theOutboxIsBoundedAndKeepsUrgentCalls() {
        var l = emptyList<SafetyOp>()
        l = SafetyOutbox.add(l, op("sos", "alert", "SOS"), 3)
        repeat(10) { l = SafetyOutbox.add(l, op("s$it", "alert", "START"), 3) }
        assertEquals(3, l.size)
        assertTrue(l.any { it.id == "sos" })
    }

    @Test fun oldCallsExpire() {
        val h = 3_600_000L
        assertFalse(SafetyOutbox.expired(op("1", "alert", "SOS", at = 0), 5 * h))
        assertTrue(SafetyOutbox.expired(op("1", "alert", "SOS", at = 0), 7 * h))
        assertTrue(SafetyOutbox.expired(op("2", "alert", "START", at = 0), 3 * h))
        assertFalse(SafetyOutbox.expired(op("3", "due", at = 0), 11 * h))
    }

    @Test fun storedAndReadBackExactly() {
        val l = listOf(SafetyOp("id1", "alert", "SOS", 5.6, -0.19, true, 123L, 2), op("id2", "due"))
        assertEquals(l, SafetyOutbox.decode(SafetyOutbox.encode(l)))
        assertEquals(emptyList<SafetyOp>(), SafetyOutbox.decode("not json"))
        assertEquals(emptyList<SafetyOp>(), SafetyOutbox.decode("[{\"id\":1}]"))
    }
}

class SafetyCheckInTest {
    @Test fun answeringAfterAMissedCheckInClearsTheAlarm() {
        val now = 10 * 3_600_000L
        fun a(id: String, kind: String, at: Long) = SafetyAlert(id, "kofi", "Kofi", kind, at, null, null)
        assertEquals(setOf("kofi"), SafetyLogic.activeAlerts(listOf(a("1", "OVERDUE", now - 60_000)), now).keys)
        assertTrue(SafetyLogic.activeAlerts(listOf(a("1", "OVERDUE", now - 60_000), a("2", "CHECKIN", now - 1_000)), now).isEmpty())
        // A new SOS after checking in is open again.
        assertEquals("SOS", SafetyLogic.activeAlerts(listOf(a("1", "OVERDUE", now - 9_000), a("2", "CHECKIN", now - 5_000), a("3", "SOS", now - 1_000)), now)["kofi"]!!.kind)
    }

    @Test fun noEmergencyNumberIsAssumed() {
        // HolySteps is used worldwide: the SOS number is only ever one the person entered; until then Call opens the
        // phone's dialer empty.
        assertEquals("", SAFETY_DEFAULT_EMERGENCY_NUMBER)
        assertEquals("", SafetyLocal().emergencyNumber)
        assertNull(SafetyLogic.cleanEmergencyNumber(""))
        assertEquals("112", SafetyLogic.cleanEmergencyNumber("112"))
    }

    @Test fun crisisHelpIsTheSameEverywhere() {
        assertTrue(HELP_CRISIS.emergency)
        assertEquals(CrisisLine.MESSAGE, HELP_CRISIS.detail)
        assertEquals(CrisisLine.DIRECTORY, HELP_CRISIS.web)
        assertTrue(CrisisLine.MESSAGE.contains("local emergency number"))
        // Every helpline the app lists, in every Freedom profile and for new parents: no phone numbers anywhere.
        val all = FreedomKind.values().flatMap { freedomProfile(it, true).helplines + freedomProfile(it, false).helplines } + Postpartum.HELP
        assertTrue(all.isNotEmpty())
        all.forEach { h -> assertFalse("${h.name} carries a number", Regex("""\d{3}""").containsMatchIn(h.name + " " + h.detail)) }
        assertTrue(FreedomKind.values().all { k -> freedomProfile(k, true).helplines.any { it.emergency } })
    }
}
