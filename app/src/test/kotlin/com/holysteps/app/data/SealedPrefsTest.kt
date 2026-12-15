package com.holysteps.app.data

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A software AES-256-GCM key in LocalCrypto's format, standing in for the phone's Keystore on a computer. */
class TestSealer(private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()) : ByteSealer {
    var broken = false
    private val magic = "HSE1".toByteArray()
    override fun isSealed(data: ByteArray) = data.size >= 32 && data.copyOfRange(0, 4).contentEquals(magic)
    override fun seal(plain: ByteArray): ByteArray {
        if (broken) return plain   // like LocalCrypto when the Keystore can't be used: kept, not lost
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key)
        return magic + c.iv + c.doFinal(plain)
    }
    override fun open(data: ByteArray): ByteArray {
        if (!isSealed(data)) return data
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data.copyOfRange(4, 16)))
        return c.doFinal(data.copyOfRange(16, data.size))
    }
}

/** The older plain file, as Android kept it: readable text on disk in shared_prefs/NAME.xml. */
class FakeLegacy(root: File, name: String) : SealedSharedPreferences.Legacy {
    val file = File(File(root, "shared_prefs"), "$name.xml")
    var failDelete = false
    fun write(values: Map<String, Any?>) {
        file.parentFile.mkdirs()
        val sb = StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n")
        for ((k, v) in values) sb.append("  <entry name=\"$k\" type=\"${v!!::class.simpleName}\">${if (v is Set<*>) v.joinToString("\u0001") else v}</entry>\n")
        sb.append("</map>\n")
        file.writeText(sb.toString())
        File(file.path + ".types").writeText(JSONObject(values.mapValues { (_, v) -> if (v is Set<*>) "ss" else v!!::class.simpleName }).toString())
    }
    override fun exists() = file.exists()
    override fun read(): Map<String, Any?> {
        val types = JSONObject(File(file.path + ".types").readText())
        return Regex("<entry name=\"([^\"]+)\" type=\"[^\"]+\">([^<]*)</entry>").findAll(file.readText()).associate { m ->
            val k = m.groupValues[1]; val raw = m.groupValues[2]
            k to when (types.getString(k)) {
                "String" -> raw; "Int" -> raw.toInt(); "Long" -> raw.toLong(); "Float" -> raw.toFloat(); "Boolean" -> raw.toBoolean()
                else -> raw.split("\u0001").toSet()
            }
        }
    }
    override fun delete(): Boolean {
        if (failDelete) return false
        File(file.path + ".types").delete()
        return file.delete()
    }
}

fun newStore(root: File, name: String, sealer: ByteSealer, legacy: SealedSharedPreferences.Legacy? = FakeLegacy(root, name)) =
    SealedSharedPreferences(name, File(File(root, "no_backup/sealed_prefs"), "$name.hsp"), sealer, legacy, dispatch = { it.run() })

class SealedPrefsTest {
    private val root: File = Files.createTempDirectory("sealedprefs").toFile()
    private val sealer = TestSealer()

    @Test fun everyTypeRoundTripsAndSurvivesAReopen() {
        val p = newStore(root, "t", sealer)
        assertTrue(p.edit().putString("s", "hello").putInt("i", 7).putLong("l", 1L shl 40).putFloat("f", 0.1f)
            .putBoolean("b", true).putStringSet("ss", mutableSetOf("a", "b")).commit())
        val q = newStore(root, "t", sealer)
        assertEquals("hello", q.getString("s", null)); assertEquals(7, q.getInt("i", 0)); assertEquals(1L shl 40, q.getLong("l", 0))
        assertEquals(0.1f, q.getFloat("f", 0f), 0f); assertTrue(q.getBoolean("b", false)); assertEquals(setOf("a", "b"), q.getStringSet("ss", null))
        assertTrue(sealer.isSealed(File(root, "no_backup/sealed_prefs/t.hsp").readBytes()))
    }

    @Test fun removeClearNullAndApplyBehaveLikeSharedPreferences() {
        val p = newStore(root, "t", sealer)
        p.edit().putString("a", "1").putString("b", "2").putString("c", "3").apply()
        p.edit().remove("a").putString("b", null).apply()
        assertFalse(p.contains("a")); assertFalse(p.contains("b")); assertEquals("3", p.getString("c", null))
        p.edit().clear().putString("d", "4").apply()        // clear first, then the puts of the same edit
        p.awaitWrites()
        val q = newStore(root, "t", sealer)
        assertEquals(mapOf("d" to "4"), q.all)
    }

    @Test fun listenersHearChangedKeysOnly() {
        val p = newStore(root, "t", sealer)
        val heard = ArrayList<String?>()
        val l = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, k -> heard.add(k) }
        p.registerOnSharedPreferenceChangeListener(l)
        p.edit().putString("a", "1").commit()
        p.edit().putString("a", "1").commit()   // no change: no call
        p.edit().putInt("n", 2).remove("a").commit()
        assertEquals(listOf("a", "a", "n"), heard.sortedBy { it })
    }

    @Test fun plainFileMovesOverVerifiedThenIsDeleted() {
        val legacy = FakeLegacy(root, "m").apply { write(mapOf("journal" to "Dear God, thank you", "n" to 3, "set" to setOf("x", "y"))) }
        val p = newStore(root, "m", sealer, legacy)
        assertEquals("Dear God, thank you", p.getString("journal", null)); assertEquals(3, p.getInt("n", 0)); assertEquals(setOf("x", "y"), p.getStringSet("set", null))
        assertFalse(legacy.file.exists())
        assertEquals("Dear God, thank you", newStore(root, "m", sealer, legacy).getString("journal", null))
    }

    @Test fun moveIsIdempotentAndNeverLosesDataWhenThePlainFileCantBeDeleted() {
        val legacy = FakeLegacy(root, "m").apply { write(mapOf("a" to "old", "b" to "plain only")); failDelete = true }
        val p = newStore(root, "m", sealer, legacy)
        p.edit().putString("a", "new").commit()
        assertTrue(legacy.file.exists())
        // Next launch: the plain file is still there (a crash between writing and deleting). Newer sealed values win.
        legacy.failDelete = false
        val q = newStore(root, "m", sealer, legacy)
        assertEquals("new", q.getString("a", null)); assertEquals("plain only", q.getString("b", null))
        assertFalse(legacy.file.exists())
        assertEquals(mapOf("a" to "new", "b" to "plain only"), newStore(root, "m", sealer, legacy).all)
    }

    @Test fun withoutAWorkingKeystoreDataIsKeptAndSealedLater() {
        sealer.broken = true
        val legacy = FakeLegacy(root, "k").apply { write(mapOf("a" to "keep me")) }
        assertEquals("keep me", newStore(root, "k", sealer, legacy).getString("a", null))
        sealer.broken = false
        val q = newStore(root, "k", sealer, legacy)
        assertEquals("keep me", q.getString("a", null))
        assertTrue("sealed on the next launch", sealer.isSealed(File(root, "no_backup/sealed_prefs/k.hsp").readBytes()))
    }

    @Test fun anUnreadableFileIsKeptAsideAndRecoveredWhenTheKeyWorksAgain() {
        newStore(root, "u", sealer).edit().putString("a", "precious").commit()
        val f = File(root, "no_backup/sealed_prefs/u.hsp")
        val good = f.readBytes()
        // A launch where the key can't open it (a different key): starts clean, keeps a copy.
        val other = TestSealer()
        val p = newStore(root, "u", object : ByteSealer by other {
            override fun open(data: ByteArray): ByteArray = throw IllegalStateException("Keystore busy")
        })
        assertNull(p.getString("a", null))
        p.edit().putString("b", "new").commit()
        assertTrue(File(f.path + ".unreadable").exists())
        assertArrayEquals(good, File(f.path + ".unreadable").readBytes())
        // The key works again: what the copy held comes back, the newer value stays.
        f.writeBytes(sealer.seal(SealedSharedPreferences.encode(mapOf("b" to "new"))))
        val q = newStore(root, "u", sealer)
        assertEquals("precious", q.getString("a", null)); assertEquals("new", q.getString("b", null))
        assertFalse(File(f.path + ".unreadable").exists())
    }

    @Test fun floatsAndOddStringsKeepExactly() {
        val m = mapOf("f" to Float.MIN_VALUE, "s" to "line\nbreak \"quotes\" ü 🙏", "e" to "")
        assertEquals(m, SealedSharedPreferences.decode(SealedSharedPreferences.encode(m)))
    }
}
