package com.holysteps.app.localonly

import android.content.SharedPreferences
import com.holysteps.app.data.relay.RelaySealedPrefs as SealedPrefs
import com.holysteps.app.data.relay.RelaySealer as Sealer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** A software AES-256-GCM sealer with the same shape as LocalCrypto (magic + IV + ciphertext). */
class SoftSealer(var broken: Boolean = false) : Sealer {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val magic = "HSE1".toByteArray()
    override fun seal(plain: ByteArray): ByteArray {
        if (broken) return plain
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key)
        return magic + c.iv + c.doFinal(plain)
    }
    override fun open(sealed: ByteArray): ByteArray {
        if (broken) throw IllegalStateException("keystore busy")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed.copyOfRange(4, 16)))
        return c.doFinal(sealed.copyOfRange(16, sealed.size))
    }
    override fun isSealed(b: ByteArray) = b.size > 32 && b.copyOfRange(0, 4).contentEquals(magic)
}

/** An in-memory SharedPreferences: what the file on disk would hold. */
class MemPrefs : SharedPreferences {
    val map = LinkedHashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
    override fun getString(k: String?, d: String?) = map[k] as? String ?: d
    @Suppress("UNCHECKED_CAST") override fun getStringSet(k: String?, d: MutableSet<String>?) = (map[k] as? Set<String>)?.toMutableSet() ?: d
    override fun getInt(k: String?, d: Int) = map[k] as? Int ?: d
    override fun getLong(k: String?, d: Long) = map[k] as? Long ?: d
    override fun getFloat(k: String?, d: Float) = map[k] as? Float ?: d
    override fun getBoolean(k: String?, d: Boolean) = map[k] as? Boolean ?: d
    override fun contains(k: String?) = map.containsKey(k)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val puts = LinkedHashMap<String, Any?>(); var clr = false
        override fun putString(k: String, v: String?) = apply { puts[k] = v }
        override fun putStringSet(k: String, v: MutableSet<String>?) = apply { puts[k] = v }
        override fun putInt(k: String, v: Int) = apply { puts[k] = v }
        override fun putLong(k: String, v: Long) = apply { puts[k] = v }
        override fun putFloat(k: String, v: Float) = apply { puts[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { puts[k] = v }
        override fun remove(k: String) = apply { puts[k] = null }
        override fun clear() = apply { clr = true }
        override fun commit(): Boolean { if (clr) map.clear(); for ((k, v) in puts) if (v == null) map.remove(k) else map[k] = v; return true }
        override fun apply() { commit() }
    }
}

class RelayPrefsTest {
    private val personal = "Period started heavy, cramps, prayed for Mom"

    @Test fun nothingPersonalIsWrittenUnencrypted() {
        val disk = MemPrefs(); val p = SealedPrefs(disk, SoftSealer())
        p.edit().putString("note", personal).putInt("cycle_len", 28).putLong("last", 1234567L)
            .putFloat("temp", 36.7f).putBoolean("avoiding", true).putStringSet("tags", mutableSetOf("cramps", "mood")).commit()
        for ((_, v) in disk.map) {
            assertTrue("stored as sealed string: $v", v is String && v.startsWith("hsp2:"))
            assertFalse((v as String).contains("cramps") || v.contains("Period") || v.contains("28"))
        }
        assertEquals(personal, p.getString("note", null))
        assertEquals(28, p.getInt("cycle_len", 0))
        assertEquals(1234567L, p.getLong("last", 0))
        assertEquals(36.7f, p.getFloat("temp", 0f))
        assertTrue(p.getBoolean("avoiding", false))
        assertEquals(setOf("cramps", "mood"), p.getStringSet("tags", null))
    }

    @Test fun migrationSealsEveryOldValueAndLosesNothing() {
        val disk = MemPrefs()
        disk.map["note"] = personal; disk.map["n"] = 7; disk.map["l"] = 9L; disk.map["f"] = 1.5f; disk.map["b"] = true
        disk.map["set"] = setOf("a", "b"); disk.map["legacy"] = "hse1:abc"
        val before = HashMap(disk.map)
        val sealer = SoftSealer()
        val p = SealedPrefs(disk, sealer)
        assertEquals(7, p.migrate())
        assertTrue(disk.map.values.all { it is String && it.startsWith("hsp2:") })
        val after = SealedPrefs(disk, sealer)    // a fresh open reads the sealed file
        for ((k, v) in before) assertEquals(k, v, after.all[k])
        assertEquals(0, after.migrate())         // idempotent
    }

    @Test fun keystoreUnavailableKeepsPlainValuesAndRetriesLater() {
        val disk = MemPrefs(); disk.map["note"] = personal
        val sealer = SoftSealer(broken = true)
        val p = SealedPrefs(disk, sealer)
        assertEquals(0, p.migrate())
        assertEquals(personal, disk.map["note"])     // not lost
        p.edit().putString("other", "x").commit()
        assertEquals("x", p.getString("other", null))
        sealer.broken = false
        assertEquals(2, SealedPrefs(disk, sealer).migrate())
        assertEquals(personal, SealedPrefs(disk, sealer).getString("note", null))
    }

    @Test fun anUnreadableValueIsNeverOverwrittenByOtherWrites() {
        val disk = MemPrefs(); val sealer = SoftSealer()
        SealedPrefs(disk, sealer).edit().putString("journal", personal).commit()
        val stored = disk.map["journal"]
        sealer.broken = true
        val p = SealedPrefs(disk, sealer)
        assertNull(p.getString("journal", null))
        p.edit().putString("x", "y").apply()
        assertEquals(stored, disk.map["journal"])
        sealer.broken = false
        assertEquals(personal, SealedPrefs(disk, sealer).getString("journal", null))
    }

    @Test fun removeAndClear() {
        val disk = MemPrefs(); val p = SealedPrefs(disk, SoftSealer())
        p.edit().putString("a", "1").putString("b", "2").commit()
        p.edit().remove("a").commit()
        assertFalse(p.contains("a")); assertFalse(disk.map.containsKey("a"))
        p.edit().clear().putString("c", "3").commit()
        assertEquals(setOf("c"), p.all.keys)
    }

}
