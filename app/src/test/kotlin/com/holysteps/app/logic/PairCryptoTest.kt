package com.holysteps.app.logic

import com.holysteps.app.data.PairCrypto
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PairCryptoTest {
    @Test fun theInviteCarriesTheSecretButOnlyTheCodeGoesToTheServer() {
        val s = PairCrypto.newSecret()
        assertEquals(PairCrypto.SECRET_CHARS, s.length)
        val invite = PairCrypto.invite("PAIR-ABCDEFGHJK", s)
        assertEquals("PAIR-ABCDEFGHJK" to s, PairCrypto.split(invite, "PAIR"))
        assertEquals("PAIR-ABCDEFGHJK" to s, PairCrypto.split(" " + invite.lowercase() + " ", "PAIR"))
        assertNull("an old short code has no secret", PairCrypto.split("PAIR-ABCDEFGHJK", "PAIR"))
        assertNull("the wrong kind of invite", PairCrypto.split(invite, "LINK"))
        assertNotEquals(s, PairCrypto.newSecret())
    }

    @Test fun onlyTheRightKeyAndPlaceOpenWhatWasSealed() {
        val s = PairCrypto.newSecret()
        val key = PairCrypto.key(s, "pair1")
        val box = PairCrypto.seal(key, JSONObject().put("kind", "SLIP").put("text", "I slipped"), "msg|pair1|m1")
        assertFalse(box.contains("SLIP")); assertFalse(String(java.util.Base64.getDecoder().decode(box), Charsets.ISO_8859_1).contains("slipped"))
        assertEquals("I slipped", PairCrypto.open(key, box, "msg|pair1|m1")?.getString("text"))
        assertNull(PairCrypto.open(PairCrypto.key(PairCrypto.newSecret(), "pair1"), box, "msg|pair1|m1"))
        assertNull("bound to its pairing", PairCrypto.open(PairCrypto.key(s, "pair2"), box, "msg|pair1|m1"))
        assertNull("moved to another document", PairCrypto.open(key, box, "msg|pair1|m2"))
        assertNull(PairCrypto.open(key, "not base64!", "msg|pair1|m1"))
    }

    @Test fun tagsHideTheKindButStayStable() {
        val key = PairCrypto.key(PairCrypto.newSecret(), "pair1")
        val slip = PairCrypto.tag(key, "SLIP")
        assertTrue(slip.matches(Regex("^[0-9a-f]{12}$")))      // what the Firestore rule accepts
        assertEquals(slip, PairCrypto.tag(key, "SLIP"))
        assertNotEquals(slip, PairCrypto.tag(key, "NUDGE"))
        assertNotEquals(slip, PairCrypto.tag(PairCrypto.key(PairCrypto.newSecret(), "pair1"), "SLIP"))
    }
}
