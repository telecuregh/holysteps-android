package com.holysteps.app

import com.holysteps.app.live.LiveApi
import com.holysteps.app.live.LiveGroupType
import com.holysteps.app.live.LiveJoin
import com.holysteps.app.live.LiveKind
import com.holysteps.app.live.LiveNotifier
import com.holysteps.app.live.LiveOrder
import com.holysteps.app.live.LivePerson
import com.holysteps.app.live.LiveRole
import com.holysteps.app.live.LiveRoomInfo
import com.holysteps.app.live.LiveRules
import com.holysteps.app.live.LiveSignal
import com.holysteps.app.live.LiveStatus
import com.holysteps.app.live.StepTally
import com.holysteps.app.live.Throttle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveModelsTest {
    private val now = 1_800_000_000_000L

    private fun doc(vararg pairs: Pair<String, Any?>) = mapOf(
        "title" to "Evening walk", "kind" to "walk", "status" to "live", "hostUid" to "host_1", "hostName" to "Ann",
        "cohostUids" to listOf("co_1"), "speakerUids" to listOf("spk_1"), "openMic" to false, "locked" to false,
        "scheduledAt" to 0L, "startedAt" to now, "participantCount" to 3L
    ) + pairs

    @Test fun `room documents are read safely`() {
        val r = LiveRoomInfo.from("room1", doc())!!
        assertEquals(LiveStatus.LIVE, r.status)
        assertEquals(LiveKind.WALK, r.kind)
        assertEquals(3, r.participantCount)
        assertEquals(LiveRole.HOST, r.roleOf("host_1"))
        assertEquals(LiveRole.COHOST, r.roleOf("co_1"))
        assertEquals(LiveRole.SPEAKER, r.roleOf("spk_1"))
        assertEquals(LiveRole.LISTENER, r.roleOf("anyone"))
        assertEquals(LiveRole.LISTENER, r.roleOf(""))
        assertFalse(r.canSpeak("anyone"))
        assertTrue(r.copy(openMic = true).canSpeak("anyone"))
        // Unknown status: not a room we show. Junk fields fall back to safe values.
        assertNull(LiveRoomInfo.from("x", doc("status" to "weird")))
        val junk = LiveRoomInfo.from("x", doc("title" to "<b>Hi</b>\u0007", "cohostUids" to listOf(1, "co_2"), "participantCount" to -5L, "kind" to 9))!!
        assertEquals("b Hi /b", junk.title)
        assertEquals(listOf("co_2"), junk.cohostUids)
        assertEquals(0, junk.participantCount)
        assertEquals(LiveKind.TALK, junk.kind)
    }

    @Test fun `titles and times are checked before asking the server`() {
        assertEquals("Give the room a name.", LiveRules.problem(" ", 0, now))
        assertNull(LiveRules.problem("Prayer walk", 0, now))
        assertNotNull(LiveRules.problem("Prayer walk", now + 30_000, now))                       // too soon to be "scheduled"
        assertNull(LiveRules.problem("Prayer walk", now + 3600_000, now))
        assertNotNull(LiveRules.problem("Prayer walk", now + LiveRules.MAX_SCHEDULE_AHEAD_MS + 1, now))
        assertEquals(LiveRules.TITLE_MAX, LiveRules.cleanTitle("x".repeat(300)).length)
    }

    @Test fun `the list shows the live room first, then upcoming soonest first, and never ended ones`() {
        val live = LiveRoomInfo.from("a", doc())!!
        val later = LiveRoomInfo.from("b", doc("status" to "scheduled", "scheduledAt" to now + 7200_000L))!!
        val soon = LiveRoomInfo.from("c", doc("status" to "scheduled", "scheduledAt" to now + 3600_000L))!!
        val ended = LiveRoomInfo.from("d", doc("status" to "ended"))!!
        assertEquals(listOf("a", "c", "b"), LiveRules.forList(listOf(later, ended, soon, live)).map { it.id })
    }

    @Test fun `stage and audience ordering`() {
        val people = listOf(
            LivePerson("l2", "zed", LiveRole.LISTENER, false, handAt = 0),
            LivePerson("l1", "amy", LiveRole.LISTENER, false, handAt = 200),
            LivePerson("l3", "bea", LiveRole.LISTENER, false, handAt = 100),
            LivePerson("s1", "Sam", LiveRole.SPEAKER, false),
            LivePerson("h", "Host", LiveRole.HOST, true),
            LivePerson("c", "Co", LiveRole.COHOST, false)
        )
        assertEquals(listOf("h", "c", "s1"), LiveOrder.stage(people, openMic = false).map { it.uid })
        assertEquals(listOf("l3", "l1", "l2"), LiveOrder.audience(people, openMic = false).map { it.uid })
        assertEquals(listOf("l3", "l1"), LiveOrder.hands(people).map { it.uid })
        // With an open mic, whoever is talking joins the stage.
        val talking = people.map { if (it.uid == "l2") it.copy(micOn = true) else it }
        assertTrue(LiveOrder.stage(talking, openMic = true).any { it.uid == "l2" })
        assertFalse(LiveOrder.audience(talking, openMic = true).any { it.uid == "l2" })
    }

    @Test fun `signals round-trip, and anything unexpected is ignored`() {
        assertEquals(LiveSignal.Reaction("🙏"), LiveSignal.decode(LiveSignal.Reaction("🙏").encode()))
        assertEquals(LiveSignal.Steps(1234, true), LiveSignal.decode(LiveSignal.Steps(1234, true).encode()))
        assertNull(LiveSignal.decode("""{"t":"react","e":"💣"}""".toByteArray()))          // not one of ours
        assertNull(LiveSignal.decode("""{"t":"steps","n":99999999}""".toByteArray()))      // impossible
        assertNull(LiveSignal.decode("""{"t":"html","x":1}""".toByteArray()))
        assertNull(LiveSignal.decode("not json".toByteArray()))
        assertNull(LiveSignal.decode(ByteArray(600) { 'a'.code.toByte() }))
    }

    @Test fun `reactions are rate limited`() {
        var t = 0L
        val th = Throttle(900) { t }
        assertTrue(th.allow())
        t = 500; assertFalse(th.allow())
        t = 950; assertTrue(th.allow())
    }

    @Test fun `steps count from joining, and survive the phone's counter restarting`() {
        val s = StepTally()
        s.onSensor(10_000); assertEquals(0, s.total)
        s.onSensor(10_250); assertEquals(250, s.total)
        s.onSensor(12); assertEquals(250, s.total)          // the phone restarted; its counter began again
        s.onSensor(112); assertEquals(350, s.total)
    }

    @Test fun `voice passes may only point at our own server`() {
        assertTrue(LiveApi.allowedVoiceUrl("wss://holysteps.org/holysteps/live"))
        assertFalse(LiveApi.allowedVoiceUrl("ws://holysteps.org/holysteps/live"))
        assertFalse(LiveApi.allowedVoiceUrl("wss://evil.example/holysteps/live"))
        assertFalse(LiveApi.allowedVoiceUrl("wss://holysteps.org.evil.example/holysteps/live"))
        assertFalse(LiveApi.allowedVoiceUrl("wss://holysteps.org/other"))
        val ok = JSONObject().put("rid", "AbCdEfGhIjKlMnOpQrSt").put("url", "wss://holysteps.org/holysteps/live")
            .put("token", "x".repeat(40)).put("role", "speaker").put("title", "Walk").put("kind", "walk")
        val j = LiveJoin.from(ok)!!
        assertEquals(LiveRole.SPEAKER, j.role)
        assertEquals(LiveKind.WALK, j.kind)
        assertNull(LiveJoin.from(JSONObject(ok.toString()).put("url", "wss://evil.example/holysteps/live")))
        assertNull(LiveJoin.from(JSONObject(ok.toString()).put("token", "short")))
    }

    @Test fun `notification routes match what the app accepts`() {
        val route = LiveNotifier.route(LiveGroupType.FAMILY, "family_12345", "AbCdEfGhIjKlMnOpQrSt")
        assertEquals("live_room?ct=family&cid=family_12345&rid=AbCdEfGhIjKlMnOpQrSt", route)
        // The same pattern MainActivity uses to vet routes from notifications.
        val allowed = Regex("""^live_room(\?ct=(habit|cycle|family|faith)&cid=[A-Za-z0-9_-]{6,64}&rid=[A-Za-z0-9_-]{6,64})?$""")
        assertTrue(allowed.matches(route))
        assertTrue(allowed.matches("live_room"))
        assertFalse(allowed.matches("live_room?ct=family&cid=x&rid=y/../z"))
        for (t in LiveGroupType.entries) assertEquals(t, LiveGroupType.fromCode(t.code))
        assertNull(LiveGroupType.fromCode("safety"))
    }

    @Test fun `kind names follow the person's wording`() {
        assertEquals("Prayer walk", LiveKind.WALK.label(faith = true))
        assertEquals("Walk together", LiveKind.WALK.label(faith = false))
        assertEquals("Live room", LiveKind.TALK.label(faith = true))
    }
}
