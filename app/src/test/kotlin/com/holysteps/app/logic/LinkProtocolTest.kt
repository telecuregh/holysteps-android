package com.holysteps.app.logic

import com.holysteps.app.data.LinkBase64
import com.holysteps.app.data.LinkBox
import com.holysteps.app.data.LinkCode
import com.holysteps.app.data.LinkPayload
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import java.util.Base64
import java.util.Random
import java.util.zip.GZIPInputStream

/** HolySteps Link v1 (hs-webapp/docs/SYNC_PROTOCOL.md): the phone must speak exactly what the browser speaks. */
class LinkProtocolTest {
    private val key = ByteArray(32) { it.toByte() }                     // 00 01 … 1f
    private val keyB64 = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
    private val sid = "AAECAwQFBgcICQoLDA0ODw"
    private val iv = ByteArray(12) { it.toByte() }

    // ── base64 ──────────────────────────────────────────────────────────────

    @Test fun base64MatchesTheJdkForEveryLength() {
        val r = Random(7)
        for (n in 0..300) {
            val b = ByteArray(n).also { r.nextBytes(it) }
            assertEquals(Base64.getEncoder().encodeToString(b), LinkBase64.encode(b))
            assertEquals(Base64.getUrlEncoder().withoutPadding().encodeToString(b), LinkBase64.encodeUrl(b))
            assertArrayEquals(b, LinkBase64.decode(Base64.getEncoder().encodeToString(b)))
            assertArrayEquals(b, LinkBase64.decodeUrl(Base64.getUrlEncoder().encodeToString(b)))               // padded too
            assertArrayEquals(b, LinkBase64.decodeUrl(Base64.getUrlEncoder().withoutPadding().encodeToString(b)))
        }
        assertNull(LinkBase64.decodeUrl("ab+c"))      // standard alphabet isn't base64url
        assertNull(LinkBase64.decodeUrl("abcde"))     // impossible length
    }

    // ── The envelope ────────────────────────────────────────────────────────

    /** Made with Node's crypto (aes-256-gcm, the same as WebCrypto): key 00..1f, iv 00..0b. */
    @Test fun sealMatchesWebCryptoByteForByte() {
        val box = LinkBox.seal(key, sid, "phone", JSONObject().put("t", "hello"), iv)
        assertEquals("AAECAwQFBgcICQoLPCCiOf_Hqn7hLfipzDffl-4S67polkAzD5qPeR8", box)
    }

    @Test fun opensWhatTheBrowserSealed() {
        val box = "AAECAwQFBgcICQoLPCCiOf_Ho3X-NvL5k8VaHuempQ7SDWJMZBW563JULZIwMJzc5o8y0SSQX9y6sAYIwGlOvAak_7Qd6qzCQdaS2jRp39Noocp0_RI"
        val m = LinkBox.open(key, sid, "web", box)
        assertNotNull(m)
        assertEquals("answer", m!!.getString("t"))
        assertEquals("v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n", m.getString("sdp"))
    }

    @Test fun theAadBindsSessionAndSender() {
        assertEquals("hs-link-v1|$sid|phone", String(LinkBox.aad(sid, "phone"), Charsets.UTF_8))
        val box = LinkBox.seal(key, sid, "phone", JSONObject().put("t", "offer").put("sdp", "x"))
        assertNotNull(LinkBox.open(key, sid, "phone", box))
        assertNull("a phone box must not pass as the web's", LinkBox.open(key, sid, "web", box))
        assertNull("nor open in another session", LinkBox.open(key, "BBECAwQFBgcICQoLDA0ODw", "phone", box))
        assertNull("nor with another key", LinkBox.open(ByteArray(32), sid, "phone", box))
        val tampered = LinkBase64.decodeUrl(box)!!.also { it[20] = (it[20].toInt() xor 1).toByte() }
        assertNull(LinkBox.open(key, sid, "phone", LinkBase64.encodeUrl(tampered)))
        assertNull(LinkBox.open(key, sid, "phone", "short"))
    }

    @Test fun freshIvEveryTime() {
        val a = LinkBox.seal(key, sid, "phone", JSONObject().put("t", "hello"))
        val b = LinkBox.seal(key, sid, "phone", JSONObject().put("t", "hello"))
        assertNotEquals(a, b)
        assertFalse(a.contains('=') || a.contains('+') || a.contains('/'))
    }

    // ── The QR code / link ──────────────────────────────────────────────────

    private fun ok(text: String): LinkCode = (LinkCode.parse(text) as LinkCode.Parsed.Ok).code

    @Test fun readsTheQrCodeAndBothLinks() {
        for (t in listOf("https://holysteps.org/link#v=1&s=$sid&k=$keyB64", "holysteps://link#v=1&s=$sid&k=$keyB64",
            "  HTTPS://HolySteps.org/link#k=$keyB64&v=1&s=$sid\n", "https://holysteps.org/link/#v=1&s=$sid&k=$keyB64")) {
            val c = ok(t)
            assertEquals(1, c.version); assertEquals(sid, c.sid); assertArrayEquals(key, c.key)
        }
        assertFalse("the key never shows in logs", ok("holysteps://link#v=1&s=$sid&k=$keyB64").toString().contains(keyB64))
    }

    @Test fun refusesAnythingElse() {
        val bad = listOf(
            "", "hello", "https://holysteps.org/link", "https://holysteps.org/link?v=1&s=$sid&k=$keyB64",
            "https://evil.example/link#v=1&s=$sid&k=$keyB64", "https://holysteps.org.evil.example/link#v=1&s=$sid&k=$keyB64",
            "https://holysteps.org/join#v=1&s=$sid&k=$keyB64", "http://holysteps.org/link#v=1&s=$sid&k=$keyB64",
            "holysteps://join#v=1&s=$sid&k=$keyB64",
            "https://holysteps.org/link#v=1&s=$sid",                               // no key
            "https://holysteps.org/link#v=1&s=short&k=$keyB64",                     // sid not 22 chars
            "https://holysteps.org/link#v=1&s=$sid&k=AAEC",                         // key not 32 bytes
            "https://holysteps.org/link#v=1&s=$sid&k=$keyB64&k=$keyB64",            // repeated field
            "https://holysteps.org/link#v=0&s=$sid&k=$keyB64",
            "FAITH-ABC123",
        )
        for (t in bad) assertEquals(t, LinkCode.Parsed.Invalid, LinkCode.parse(t))
        assertEquals(LinkCode.Parsed.TooNew, LinkCode.parse("https://holysteps.org/link#v=2&s=$sid&k=$keyB64"))
    }

    @Test fun onlyTheTwoLinkAddressesOpenTheScreen() {
        assertTrue(LinkCode.isLinkAddress("https", "holysteps.org", "/link"))
        assertTrue(LinkCode.isLinkAddress("holysteps", "link", ""))
        assertTrue(LinkCode.isLinkAddress("holysteps", "link", null))
        assertFalse(LinkCode.isLinkAddress("https", "holysteps.org", "/join"))
        assertFalse(LinkCode.isLinkAddress("https", "evil.example", "/link"))
        assertFalse(LinkCode.isLinkAddress("holysteps", "open", "/link"))
    }

    // ── The payload on the data channel ─────────────────────────────────────

    private fun gunzip(b: ByteArray) = GZIPInputStream(b.inputStream()).use { it.readBytes() }

    @Test fun chunksRebuildTheExactPayloadAndStayUnderTheFrameLimit() {
        val json = JSONObject().put("v", 1).put("main", JSONObject().put("x", "y".repeat(10))).toString()
        val r = Random(3)
        // A realistic mix: some JSON that compresses, plus random bytes that don't (walk routes are base64 in the backup).
        val raw = (json + Base64.getEncoder().encodeToString(ByteArray(150_000).also { r.nextBytes(it) })).toByteArray()
        val payload = LinkPayload.gzip(raw)
        assertArrayEquals(raw, gunzip(payload))

        val meta = LinkPayload.meta(LinkPayload.format(1), payload, 1_700_000_000_000L)
        assertEquals("meta", meta.getString("t"))
        assertEquals("android-backup-v1", meta.getString("format"))
        assertEquals(payload.size, meta.getInt("bytes"))
        val n = meta.getInt("chunks")
        assertEquals((payload.size + LinkPayload.RAW_CHUNK - 1) / LinkPayload.RAW_CHUNK, n)
        val hex = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        assertEquals(hex, meta.getString("sha256"))
        assertEquals(1_700_000_000_000L, meta.getLong("sentAt"))

        val out = java.io.ByteArrayOutputStream()
        for (i in 0 until n) {
            val c = LinkPayload.chunk(payload, i)
            assertEquals("chunk", c.getString("t")); assertEquals(i, c.getInt("i"))
            val d = c.getString("d")
            assertTrue("base64 at most 12 KB", d.length <= 12 * 1024)
            assertTrue("frame at most 16 KB", c.toString().toByteArray().size <= LinkPayload.MAX_FRAME)
            out.write(Base64.getDecoder().decode(d))           // standard base64, as atob() reads it
        }
        assertArrayEquals(payload, out.toByteArray())
        assertEquals("{\"t\":\"done\"}", LinkPayload.done().toString())
    }

    @Test fun theComputerGetsNoRoutesStepsSignatureOrPairingSecrets() {
        val snap = JSONObject().put("v", 1).put("createdAt", 5L).put("app", "1.4.357")
            .put("main", JSONObject().put("cycle", JSONArray().put("s").put("x")))
            .put("stepsSig", "sig").put("walks", JSONObject().put("a.rt", "AAAA"))
            .put("shared", JSONObject().put("hs_pairkeys", JSONObject().put("k", JSONArray().put("s").put("secret")))
                .put("cycle_log", JSONObject().put("d", JSONArray().put("s").put("2026-12-01"))))
            .put("freedom", "{}")
        val out = LinkPayload.forComputer(snap, "hs_pairkeys")
        assertFalse(out.has("walks")); assertFalse(out.has("stepsSig"))
        assertFalse(out.getJSONObject("shared").has("hs_pairkeys"))
        assertTrue(out.getJSONObject("shared").has("cycle_log"))
        assertEquals("{}", out.getString("freedom"))
        assertEquals(1, out.getInt("v")); assertTrue(out.has("main"))
        assertTrue("the backup itself is untouched", snap.has("walks") && snap.getJSONObject("shared").has("hs_pairkeys"))
        assertFalse(LinkPayload.forComputer(JSONObject().put("v", 1), "hs_pairkeys").has("shared"))
    }

    @Test fun chunkCountEdges() {
        assertEquals(0, LinkPayload.chunkCount(0))
        assertEquals(1, LinkPayload.chunkCount(1))
        assertEquals(1, LinkPayload.chunkCount(LinkPayload.RAW_CHUNK))
        assertEquals(2, LinkPayload.chunkCount(LinkPayload.RAW_CHUNK + 1))
        val p = ByteArray(LinkPayload.RAW_CHUNK + 1) { 1 }
        assertEquals(1, Base64.getDecoder().decode(LinkPayload.chunk(p, 1).getString("d")).size)
    }

    @Test fun waitsWhenMoreThan64ChunksAreUnacknowledged() {
        assertTrue(LinkPayload.maySend(0, -1))
        assertTrue(LinkPayload.maySend(63, -1))           // 0..63 out: 64 unacknowledged
        assertFalse(LinkPayload.maySend(64, -1))
        assertTrue(LinkPayload.maySend(64, 31))           // the web acked 0..31
        assertTrue(LinkPayload.maySend(95, 31))
        assertFalse(LinkPayload.maySend(96, 31))
    }
}
