package com.holysteps.app

import com.holysteps.app.data.relay.RelayClose
import com.holysteps.app.data.relay.RelayCrypto
import com.holysteps.app.live.LiveE2ee
import com.holysteps.app.live.LiveRoomInfo
import com.holysteps.app.live.LiveStudy
import com.holysteps.app.live.LiveKind
import com.holysteps.app.live.LiveStatus
import com.holysteps.app.live.StudySignal
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Shared spec (Dec 17 2026): Live Rooms E2EE key, host detection by hs_role, and closing the old mailbox after a rekey. */
class LiveE2eeRevokeTest {

    /**
     * The shared test vector all three platforms reproduce (/home/claude/e2ee-vectors.json, computed by the web agent):
     * Kg = 0x00..0x1f, roomName "hs-g-test-room".
     */
    @Test fun roomKeyMatchesTheSharedVector() {
        val kg = ByteArray(32) { it.toByte() }
        assertEquals("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f", kg.joinToString("") { "%02x".format(it) })
        assertEquals("fuWH0A2tn81BGBaQxOF8vRqdKHW6I5KaIgwAKmk2ghc", LiveE2ee.roomKey(kg, "hs-g-test-room"))
        // When the shared file is on this machine, it must say the same.
        val f = File("/home/claude/e2ee-vectors.json")
        if (f.exists()) {
            val v = org.json.JSONObject(f.readText())
            val k = v.getString("kg_hex").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            assertEquals(v.getString("key_b64url"), LiveE2ee.roomKey(k, v.getString("room")))
        }
    }

    @Test fun roomKeyIsUnpaddedBase64UrlAndDiffersPerRoomAndKey() {
        val kg = ByteArray(32) { it.toByte() }
        val a = LiveE2ee.roomKey(kg, "hs_aaaa")
        assertTrue(Regex("^[A-Za-z0-9_-]{43}$").matches(a))
        assertFalse(a == LiveE2ee.roomKey(kg, "hs_bbbb"))
        assertFalse(a == LiveE2ee.roomKey(ByteArray(32) { 7 }, "hs_aaaa"))   // a rekey changes the room key
        assertTrue(runCatching { LiveE2ee.roomKey(ByteArray(16), "hs_aaaa") }.isFailure)
        assertTrue(runCatching { LiveE2ee.roomKey(kg, "") }.isFailure)
    }

    @Test fun hostIsTheTokensHsRoleAttribute() {
        assertTrue(LiveE2ee.isHostAttr(mapOf("hs_role" to "host")))
        assertFalse(LiveE2ee.isHostAttr(mapOf("hs_role" to "cohost")))
        assertFalse(LiveE2ee.isHostAttr(emptyMap()))
        assertFalse(LiveE2ee.isHostAttr(null))
    }

    @After fun resetStudy() { LiveStudy.reset(); LiveStudy.env = { LiveStudy.Env("", null, { "Someone" }) } }

    private fun info(cohosts: List<String> = emptyList()) = LiveRoomInfo("r1", "Study", LiveKind.TALK, LiveStatus.LIVE,
        hostUid = "memberHostId", hostName = "Ann", cohostUids = cohosts)

    /** Leader messages come from a random voice identity: accepted from the hs_role host or a listed co-host only. */
    @Test fun studyAcceptsLeaderMessagesFromTheVoiceHostAndListedCohosts() {
        val hostVoice = "p_hostvoice0000000"
        val webCohost = "p_webcohost0000000"
        LiveStudy.reset()
        LiveStudy.env = {
            LiveStudy.Env("myMemberId", info(listOf(webCohost)), { "Someone" },
                isHost = { it == hostVoice }, isLeader = { it == webCohost })
        }
        val passage = StudySignal.Passage(0, "John", 3, 16, 17, 0)
        LiveStudy.onData("p_stranger00000000", passage.encode())
        assertNull("a stranger can't set the passage", LiveStudy.state.value.passage)
        LiveStudy.onData("memberHostId", passage.encode())
        assertNull("a group member id is not a voice identity", LiveStudy.state.value.passage)
        LiveStudy.onData(hostVoice, passage.encode())
        assertEquals(passage, LiveStudy.state.value.passage)
        LiveStudy.onData(webCohost, StudySignal.Notes("Read slowly").encode())
        assertEquals("Read slowly", LiveStudy.state.value.notes)
        LiveStudy.onData(webCohost, StudySignal.Snapshot(null, "x", true).encode())
        assertEquals("only the host sends the catch-up", "Read slowly", LiveStudy.state.value.notes)
        LiveStudy.onData(hostVoice, StudySignal.Snapshot(null, "From the host", false).encode())
        assertEquals("From the host", LiveStudy.state.value.notes)
    }

    // ── Relay: mailbox id (server mbFor) and the close rule ──

    /** Same values as the web client (webapp/src/relay/crypto.ts relayBox) and the server's relayCore.ts mbFor. */
    @Test fun mailboxIdIsTheServersHsMbV1Form() {
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 1, 50)
        assertEquals("3wJeU6ZkviwWiph1XC0PBNdCEZcLC1aRwCx6n7g28wU", b.write)
        assertEquals("M1iMOyvsZpubqPaN990-PDFxyo4pofM5HPqQLWIULGQ", b.read)
        assertEquals("85977e040bb5abef33b0e150e5b98d47", b.mb)
        assertEquals("relay|85977e040bb5abef33b0e150e5b98d47", b.aad())
        assertEquals("78daf250f6ce7c35a1f745b727ea9c45", RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0, 0).mb)
        // The cap is part of the id; the group id is not.
        assertFalse(b.mb == RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 1, 2).mb)
        assertEquals(b.groupId(), RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 1, 2).groupId())
    }

    @Test fun oldMailboxClosesWhenEveryoneMovedOrAfterSevenDays() {
        val t0 = 1_800_000_000_000L
        val p = RelayClose.Pending("g1", 3, "ab".repeat(16), "w", "oc", setOf("m1", "m2"), t0 + RelayClose.GRACE_MS)
        assertFalse(RelayClose.due(p, t0))
        val one = RelayClose.afterCards(p, setOf("m1", "removed"))
        assertEquals(setOf("m2"), one.waiting)
        assertFalse(RelayClose.due(one, t0 + 1000))
        assertTrue(RelayClose.due(RelayClose.afterCards(one, setOf("m2")), t0 + 1000))
        assertTrue("7 days is the relay's item lifetime", RelayClose.due(one, t0 + RelayClose.GRACE_MS))
        assertTrue("nobody left to wait for", RelayClose.due(p.copy(waiting = emptySet()), t0))
        val back = RelayClose.Pending.fromJson(one.toJson())
        assertEquals(one, back)
        assertNull(RelayClose.Pending.fromJson(org.json.JSONObject().put("gid", "g1")))
    }

    @Test fun closeCapsAreRandomAndShapedLikeTheServerWants() {
        val a = RelayClose.newCap(); val b = RelayClose.newCap()
        assertTrue(Regex("^[A-Za-z0-9_-]{43}$").matches(a))
        assertFalse(a == b)
        assertNotNull(a)
    }

    /** The close body is exactly {mb, c}: the server refuses {mb, w}; the invite-gone wording is the shared one. */
    @Test fun closeSendsTheOwnerCapAndJoinSaysTheInviteNoLongerWorks() {
        fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()
        val api = src("data/relay/RelayApi.kt")
        assertTrue(api.contains("""call("close", JSONObject().put("mb", mb).put("c", oc))"""))
        assertTrue(api.contains("""body.put("oc", oc)"""))
        assertEquals("That invite no longer works. Ask the group for a new one.", com.holysteps.app.firebase.SealedGroups.InviteGone.MESSAGE)
        assertTrue(src("data/relay/RelayGroups.kt").contains("x.code == 404 || x.code == 410"))
    }
}
