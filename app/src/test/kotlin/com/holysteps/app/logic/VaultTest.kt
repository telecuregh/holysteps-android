package com.holysteps.app.logic

import com.holysteps.app.data.Vault
import org.junit.Assert.*
import org.junit.Test

/** The cryptography behind the encrypted backup and the shared baby log: if this breaks, a backup can't be restored. */
class VaultTest {

    // ── Codes people write down and type back ───────────────────────────────

    @Test fun base32RoundTripsAnyLength() {
        for (n in 1..40) {
            val b = Vault.randomBytes(n)
            assertArrayEquals("length $n", b, Vault.unbase32(Vault.base32(b), n))
        }
    }

    @Test fun codesAreReadTheWayPeopleTypeThem() {
        val code = Vault.newRecoveryCode()
        assertEquals(24, code.length)
        val typed = Vault.grouped(code).lowercase().replace("-", " - ")
        assertEquals(code, Vault.normalizeRecoveryCode(typed))
        assertEquals(code, Vault.normalizeRecoveryCode(code))
    }

    @Test fun lookAlikeLettersAreForgiven() {
        // O reads as 0, and I or L as 1 (a real code never contains those letters).
        val zeros = ByteArray(Vault.RECOVERY_BYTES)
        assertEquals("0".repeat(24), Vault.base32(zeros))
        assertArrayEquals(zeros, Vault.unbase32("O".repeat(24), Vault.RECOVERY_BYTES))
        val pattern = intArrayOf(0x08, 0x42, 0x10, 0x84, 0x21)          // five bits at a time: 00001 00001 00001 ...
        val ones = ByteArray(Vault.RECOVERY_BYTES) { pattern[it % 5].toByte() }
        assertEquals("1".repeat(24), Vault.base32(ones))
        assertArrayEquals(ones, Vault.unbase32("IlIlIlIlIlIlIlIlIlIlIlIl", Vault.RECOVERY_BYTES))
    }

    @Test fun badCodesAreRefused() {
        assertNull(Vault.normalizeRecoveryCode(""))
        assertNull(Vault.normalizeRecoveryCode("ABCD-EFGH"))                         // too short
        assertNull(Vault.normalizeRecoveryCode(Vault.newRecoveryCode() + "A"))       // too long
        assertNull(Vault.normalizeRecoveryCode("U".repeat(24)))                      // U isn't in the alphabet
        assertNull(Vault.normalizeRecoveryCode("!".repeat(24)))
    }

    @Test fun groupsOfFour() {
        assertEquals("ABCD-EFGH-JKMN", Vault.grouped("ABCDEFGHJKMN"))
    }

    @Test fun newCodesDontRepeat() {
        assertEquals(50, (1..50).map { Vault.newRecoveryCode() }.toSet().size)
    }

    // ── Standard answers, so a change in the maths is caught ────────────────

    @Test fun sha256KnownAnswer() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Vault.hex(Vault.sha256("abc".toByteArray())))
    }

    @Test fun hmacKnownAnswer() {
        assertEquals(
            "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8",
            Vault.hex(Vault.hmac("key".toByteArray(), "The quick brown fox jumps over the lazy dog"))
        )
    }

    // ── Keys from the recovery code ─────────────────────────────────────────

    @Test fun theSameCodeAlwaysGivesTheSameKeys() {
        val code = Vault.newRecoveryCode()
        val a = Vault.backupKeys(code); val b = Vault.backupKeys(code)
        assertEquals(a.lookup, b.lookup); assertEquals(a.secret, b.secret); assertArrayEquals(a.key, b.key)
        assertEquals(32, a.key.size)
        assertEquals(32, a.lookup.length)       // 16 bytes in hex
        assertEquals(64, a.secret.length)       // sha-256 in hex
    }

    @Test fun differentCodesGiveDifferentKeys() {
        val a = Vault.backupKeys(Vault.newRecoveryCode()); val b = Vault.backupKeys(Vault.newRecoveryCode())
        assertNotEquals(a.lookup, b.lookup); assertNotEquals(a.secret, b.secret); assertFalse(a.key.contentEquals(b.key))
    }

    @Test fun whatTheServerSeesRevealsNothingAboutTheKey() {
        val k = Vault.backupKeys(Vault.newRecoveryCode())
        val keyHex = Vault.hex(k.key)
        assertFalse(k.lookup.contains(keyHex.take(16)) || k.secret.contains(keyHex.take(16)))
        assertNotEquals(keyHex, k.secret)
    }

    // ── Sealing ─────────────────────────────────────────────────────────────

    @Test fun sealedDataOpensWithTheSameKeyAndContext() {
        val key = Vault.randomBytes(32); val plain = "My prayers, my cycle, my journal. ✝️".toByteArray()
        assertArrayEquals(plain, Vault.open(key, Vault.seal(key, plain, "holysteps-backup-v1"), "holysteps-backup-v1"))
    }

    @Test fun emptyAndLargeDataRoundTrip() {
        val key = Vault.randomBytes(32)
        assertArrayEquals(ByteArray(0), Vault.open(key, Vault.seal(key, ByteArray(0), "c"), "c"))
        val big = Vault.randomBytes(3 * 1024 * 1024)
        assertArrayEquals(big, Vault.open(key, Vault.seal(key, big, "c"), "c"))
    }

    @Test fun theWrongKeyOrContextOpensNothing() {
        val key = Vault.randomBytes(32); val sealed = Vault.seal(key, "secret".toByteArray(), "holysteps-backup-v1")
        assertNull(Vault.open(Vault.randomBytes(32), sealed, "holysteps-backup-v1"))
        assertNull(Vault.open(key, sealed, "holysteps-backup-file-v1"))      // a server copy can't be passed off as a file, or the reverse
    }

    @Test fun damagedOrCutDataOpensNothing() {
        val key = Vault.randomBytes(32); val sealed = Vault.seal(key, "secret data here".toByteArray(), "c")
        val flipped = sealed.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        assertNull(Vault.open(key, flipped, "c"))
        assertNull(Vault.open(key, sealed.copyOf(sealed.size - 3), "c"))
        assertNull(Vault.open(key, sealed.copyOf(10), "c"))
        assertNull(Vault.open(key, ByteArray(0), "c"))
        assertNull(Vault.open(key, "not sealed at all, just some text".toByteArray(), "c"))
    }

    @Test fun everySealIsDifferent() {
        val key = Vault.randomBytes(32); val plain = "same".toByteArray()
        assertFalse(Vault.seal(key, plain, "c").contentEquals(Vault.seal(key, plain, "c")))   // a fresh nonce each time
    }

    @Test fun aWholeBackupRoundTripsThroughTheCodeAndCompression() {
        val code = Vault.newRecoveryCode()
        val json = """{"v":1,"main":{"streak":["i",41]},"notes":"${"x".repeat(5000)}"}""".toByteArray()
        val sealed = Vault.seal(Vault.backupKeys(code).key, Vault.gzip(json), "holysteps-backup-file-v1")
        // Typed back from a piece of paper:
        val typed = Vault.grouped(code).lowercase()
        val key2 = Vault.backupKeys(Vault.normalizeRecoveryCode(typed)!!).key
        assertArrayEquals(json, Vault.gunzip(Vault.open(key2, sealed, "holysteps-backup-file-v1")!!))
    }

    // ── Compression ─────────────────────────────────────────────────────────

    @Test fun gzipRoundTrips() {
        val b = "hello ".repeat(1000).toByteArray()
        assertTrue(Vault.gzip(b).size < b.size)
        assertArrayEquals(b, Vault.gunzip(Vault.gzip(b)))
    }

    @Test fun gunzipRefusesGarbageAndBombs() {
        assertNull(Vault.gunzip("definitely not gzip".toByteArray()))
        val bomb = Vault.gzip(ByteArray(2 * 1024 * 1024))                       // tiny when squeezed, big when opened
        assertNull(Vault.gunzip(bomb, max = 1024 * 1024))
        assertNotNull(Vault.gunzip(bomb, max = 4 * 1024 * 1024))
    }

    // ── Family invites (shared baby log) ────────────────────────────────────

    @Test fun anInviteGivesTheSameFamilyKeys() {
        val a = Vault.newFamily()
        val b = Vault.familyFromInvite(Vault.grouped(a.invite).lowercase())
        assertNotNull(b)
        assertEquals(a.fid, b!!.fid); assertEquals(a.secret, b.secret); assertArrayEquals(a.key, b.key); assertEquals(a.invite, b.invite)
    }

    @Test fun badInvitesAreRefused() {
        assertNull(Vault.familyFromInvite(""))
        assertNull(Vault.familyFromInvite("ABCD-EFGH"))
        assertNull(Vault.familyFromInvite("U".repeat(42)))
    }

    @Test fun twoFamiliesNeverShareKeys() {
        val a = Vault.newFamily(); val b = Vault.newFamily()
        assertNotEquals(a.fid, b.fid); assertFalse(a.key.contentEquals(b.key))
        assertNotEquals(a.secret, Vault.hex(a.key))      // the server's password isn't the encryption key
    }
}
