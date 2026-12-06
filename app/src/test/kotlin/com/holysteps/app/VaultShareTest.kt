package com.holysteps.app

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.holysteps.app.data.Backup
import com.holysteps.app.data.BabyData
import com.holysteps.app.data.BabyLog
import com.holysteps.app.data.BabyShare
import com.holysteps.app.data.Vault
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultShareTest {
    @Test fun base32RoundTripsAndForgivesTyping() {
        repeat(50) {
            val b = Vault.randomBytes(15)
            assertArrayEquals(b, Vault.unbase32(Vault.base32(b), 15))
        }
        val code = Vault.newRecoveryCode()
        assertEquals(24, code.length)
        val typed = Vault.grouped(code).lowercase().replace('0', 'o').replace('1', 'l')
        assertEquals(code, Vault.normalizeRecoveryCode(typed))
        assertNull(Vault.normalizeRecoveryCode(code.dropLast(1)))
        assertNull(Vault.normalizeRecoveryCode(code.dropLast(1) + "U"))
    }

    @Test fun keysComeOnlyFromTheCode() {
        val code = Vault.newRecoveryCode()
        val a = Vault.backupKeys(code); val b = Vault.backupKeys(code)
        assertEquals(a.lookup, b.lookup); assertEquals(a.secret, b.secret); assertArrayEquals(a.key, b.key)
        assertTrue(Regex("[0-9a-f]{32}").matches(a.lookup)); assertTrue(Regex("[0-9a-f]{64}").matches(a.secret))
        assertNotEquals(a.lookup, Vault.backupKeys(Vault.newRecoveryCode()).lookup)
        val fam = Vault.newFamily()
        val joined = Vault.familyFromInvite(Vault.grouped(fam.invite).lowercase())!!
        assertEquals(fam.fid, joined.fid); assertEquals(fam.secret, joined.secret); assertArrayEquals(fam.key, joined.key)
        assertTrue(Regex("[0-9a-f]{20}").matches(fam.fid))
        assertNull(Vault.familyFromInvite("not a code"))
    }

    @Test fun sealedDataOpensOnlyWithTheSameKeyAndContext() {
        val key = Vault.randomBytes(32)
        val sealed = Vault.seal(key, "hello".toByteArray(), "ctx-1")
        assertEquals("hello", String(Vault.open(key, sealed, "ctx-1")!!))
        assertNull("a backup can't be swapped into another place", Vault.open(key, sealed, "ctx-2"))
        assertNull(Vault.open(Vault.randomBytes(32), sealed, "ctx-1"))
        val tampered = sealed.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        assertNull(Vault.open(key, tampered, "ctx-1"))
        assertEquals("abc".repeat(1000), String(Vault.gunzip(Vault.gzip("abc".repeat(1000).toByteArray()))!!))
        assertNull("a zip bomb is refused", Vault.gunzip(Vault.gzip(ByteArray(2_000_000)), max = 1_000_000))
    }

    @Test fun settingsSurviveTheBackupFormat() {
        val p = mutablePreferencesOf(stringPreferencesKey("user_name") to "Ama", intPreferencesKey("step_goal") to 8000,
            booleanPreferencesKey("pacing_mode") to true, stringSetPreferencesKey("tags") to setOf("a", "b"),
            stringPreferencesKey("league_id") to "L1", intPreferencesKey("last_sensor_steps") to 99)
        val json = Backup.encode(p, Backup.DEVICE_KEYS)
        assertFalse(json.has("league_id")); assertFalse(json.has("last_sensor_steps"))
        val back = mutablePreferencesOf()
        Backup.decodeInto(back, org.json.JSONObject(json.toString()), Backup.DEVICE_KEYS)
        assertEquals("Ama", back[stringPreferencesKey("user_name")])
        assertEquals(8000, back[intPreferencesKey("step_goal")])
        assertEquals(true, back[booleanPreferencesKey("pacing_mode")])
        assertEquals(setOf("a", "b"), back[stringSetPreferencesKey("tags")])
    }

    private val baby = BabyLog.Baby("b1", "Ama", "2026-10-30", BabyLog.Sex.GIRL)
    private val share = BabyShare.Share("b1", "0123456789abcdef0123", "d3JhcHBlZA==", 0, 0)

    @Test fun localChangesBecomeSharedChangesAndApplyOnTheOtherPhone() {
        val e1 = BabyLog.Entry("e1", "b1", BabyLog.Kind.DIAPER, 1000, diaper = BabyLog.Diaper.WET)
        val e2 = BabyLog.Entry("e2", "b1", BabyLog.Kind.BOTTLE, 2000, ml = 90)
        val other = BabyLog.Entry("x", "b2", BabyLog.Kind.DIAPER, 3000, diaper = BabyLog.Diaper.DIRTY)
        val before = BabyData(babies = listOf(baby), entries = listOf(e1), shares = listOf(share))
        val after = before.copy(babies = listOf(baby.copy(name = "Ama K")), entries = listOf(e2, other), milestones = setOf("b1:2:0:1"))
        val ops = BabyShare.diff(before, after)
        val kinds = ops.map { org.json.JSONObject(it.op).optString("t") }.sorted()
        assertEquals(listOf("baby", "del", "ms", "put"), kinds)
        assertTrue("another baby's entries aren't shared", ops.none { it.op.contains("\"x~") || it.op.contains("x~b2") })
        // The other phone, starting from "before", ends up like "after" for the shared baby.
        val keys = Vault.newFamily()
        val event = BabyShare.sealEvent(keys, ops.map { it.op })
        val received = BabyShare.openEvent(keys, event)!!
        val applied = BabyShare.apply(before.copy(shares = emptyList()), "b1", received)
        assertEquals("Ama K", applied.babies.single().name)
        assertEquals(listOf("e2"), applied.entries.map { it.id })
        assertEquals(setOf("b1:2:0:1"), applied.milestones)
        assertNull("another family's key can't open it", BabyShare.openEvent(Vault.newFamily(), event))
    }

    @Test fun aNewShareIsNotDiffedAndOpsArePacked() {
        val before = BabyData(babies = listOf(baby))
        val after = before.copy(shares = listOf(share), entries = listOf(BabyLog.Entry("e1", "b1", BabyLog.Kind.DIAPER, 1, diaper = BabyLog.Diaper.WET)))
        assertTrue(BabyShare.diff(before, after).isEmpty())
        val many = (1..500).map { BabyShare.Pending("f", "o$it", BabyShare.opPut(BabyLog.Entry("e$it", "b1", BabyLog.Kind.DIAPER, it.toLong(), diaper = BabyLog.Diaper.WET)).toString()) }
        val packs = BabyShare.pack(many)
        assertTrue(packs.size > 1)
        assertEquals(many, packs.flatten())
        val keys = Vault.newFamily()
        packs.forEach { assertTrue(BabyShare.sealEvent(keys, it.map { p -> p.op }).size < 6 * 1024) }
        assertEquals(many, BabyShare.parseOutbox(BabyShare.serializeOutbox(many)))
        assertEquals(listOf(share), BabyShare.parseShares(BabyShare.serializeShares(listOf(share))))
    }

    @Test fun momentsAndFeedReminder() {
        val m = listOf(BabyLog.Moment("m1", "b1", "2026-11-01", "First smile | yes", "so sweet~", true))
        val back = BabyLog.parseMoments(BabyLog.serializeMoments(m)).single()
        assertEquals("First smile yes", back.title); assertEquals("so sweet", back.note); assertTrue(back.photo)
        val feed = BabyLog.Entry("f", "b1", BabyLog.Kind.BOTTLE, 1_000_000L, ml = 60)
        assertEquals(1_000_000L + 180 * 60_000L, BabyLog.nextFeedReminder(listOf(feed), "b1", 180, 1_000_001L))
        assertNull(BabyLog.nextFeedReminder(listOf(feed), "b1", 0, 0))
        assertNull(BabyLog.nextFeedReminder(listOf(feed), "b1", 60, 1_000_000L + 61 * 60_000L))
    }
}
