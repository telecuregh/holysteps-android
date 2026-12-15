package com.holysteps.app.data.relay

import com.holysteps.app.data.LocalCrypto

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * Sealed SharedPreferences for the local-only parts (relay groups, identity, entitlements, metrics): each value is
 * sealed with [LocalCrypto] (AES-256-GCM, Android Keystore key). Plain values from older files still read and are
 * sealed on first open; a value that can't be opened right now is never overwritten.
 */
object RelayPrefs {
    private val open = HashMap<String, RelaySealedPrefs>()

    /** The sealed store for [name]; one instance per file per process so every caller sees the same values. */
    fun of(ctx: Context, name: String): SharedPreferences = synchronized(open) {
        open.getOrPut(name) {
            @Suppress("DiscouragedApi")
            val backing = ctx.applicationContext.let { it ?: ctx }.getSharedPreferences(name, Context.MODE_PRIVATE)
            RelaySealedPrefs(backing, RelayKeystoreSealer).also { it.migrate() }
        }
    }

    /**
     * For stores that must also be read before the phone is unlocked after a restart (device-protected storage).
     * Keystore keys without an unlock requirement work there; anything that can't be opened reads as its default.
     */
    fun ofDeviceProtected(ctx: Context, name: String): SharedPreferences = synchronized(open) {
        open.getOrPut("dp:$name") {
            val dp = if (android.os.Build.VERSION.SDK_INT >= 24) ctx.createDeviceProtectedStorageContext() else ctx
            RelaySealedPrefs(dp.getSharedPreferences(name, Context.MODE_PRIVATE), RelayKeystoreSealer).also { it.migrate() }
        }
    }

    /** Drops cached instances (tests, and after "Erase HolySteps on this phone"). */
    fun forgetInstances() = synchronized(open) { open.clear() }
}

/** Seals bytes. The phone uses [RelayKeystoreSealer]; tests use a software key. */
interface RelaySealer {
    /** Returns sealed bytes, or the input unchanged when sealing isn't possible right now. */
    fun seal(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray
    fun isSealed(b: ByteArray): Boolean
}

object RelayKeystoreSealer : RelaySealer {
    override fun seal(plain: ByteArray) = LocalCrypto.seal(plain)
    override fun open(sealed: ByteArray) = LocalCrypto.open(sealed)
    override fun isSealed(b: ByteArray) = LocalCrypto.isSealed(b)
}

/** The value format: "hsp2:" + base64(seal(type char + payload)). Pure, so it can be tested on a computer. */
internal object RelaySealedValue {
    const val PREFIX = "hsp2:"

    fun isSealedString(v: Any?): Boolean = v is String && v.startsWith(PREFIX)

    /** Encodes [value]; returns the value unchanged when the sealer couldn't seal (so it is kept, plain, not lost). */
    fun encode(value: Any?, sealer: RelaySealer): Any? {
        if (value == null) return null
        val tagged = when (value) {
            is String -> "s$value"
            is Int -> "i$value"
            is Long -> "l$value"
            is Float -> "f${java.lang.Float.floatToRawIntBits(value)}"
            is Boolean -> if (value) "b1" else "b0"
            is Set<*> -> "S" + JSONArray(value.map { it?.toString() }).toString()
            else -> return value
        }
        val sealed = sealer.seal(tagged.toByteArray(Charsets.UTF_8))
        if (!sealer.isSealed(sealed)) return value
        return PREFIX + java.util.Base64.getEncoder().encodeToString(sealed)
    }

    /** Decodes a stored value. Plain (older) values come back as they are. Throws if a sealed value can't be opened. */
    fun decode(stored: Any?, sealer: RelaySealer): Any? {
        if (!isSealedString(stored)) return stored
        val raw = java.util.Base64.getDecoder().decode((stored as String).substring(PREFIX.length))
        val t = String(sealer.open(raw), Charsets.UTF_8)
        require(t.isNotEmpty())
        val body = t.substring(1)
        return when (t[0]) {
            's' -> body
            'i' -> body.toInt()
            'l' -> body.toLong()
            'f' -> java.lang.Float.intBitsToFloat(body.toInt())
            'b' -> body == "1"
            'S' -> JSONArray(body).let { a -> (0 until a.length()).map { a.getString(it) }.toMutableSet() }
            else -> throw IllegalArgumentException("unknown type")
        }
    }
}

/** A SharedPreferences whose values are sealed in [backing]. Keys stay as they are (they are fixed names, not data). */
class RelaySealedPrefs(private val backing: SharedPreferences, private val sealer: RelaySealer) : SharedPreferences {
    private val lock = Any()
    private var cache: HashMap<String, Any?>? = null
    private val listeners = java.util.WeakHashMap<SharedPreferences.OnSharedPreferenceChangeListener, Boolean>()

    private fun values(): HashMap<String, Any?> = synchronized(lock) {
        cache ?: HashMap<String, Any?>().also { m ->
            for ((k, v) in backing.all) {
                // A value that can't be opened now stays out of the cache and stays in the file untouched.
                runCatching { RelaySealedValue.decode(v, sealer) }.onSuccess { m[k] = it }
            }
            cache = m
        }
    }

    /** Seals every plain value still in the file. Idempotent; a value that can't be sealed now is kept plain. */
    fun migrate(): Int = synchronized(lock) {
        val plain = backing.all.filter { (_, v) -> v != null && !RelaySealedValue.isSealedString(v) }
        if (plain.isEmpty()) return 0
        val e = backing.edit()
        var n = 0
        for ((k, v) in plain) {
            val enc = RelaySealedValue.encode(v, sealer)
            if (RelaySealedValue.isSealedString(enc)) { e.putString(k, enc as String); n++ }
        }
        if (n > 0 && !e.commit()) return 0
        cache = null
        n
    }

    override fun getAll(): MutableMap<String, *> = HashMap(values())
    override fun getString(key: String?, defValue: String?): String? = values()[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (values()[key] as? Set<String>)?.toMutableSet() ?: defValues
    override fun getInt(key: String?, defValue: Int): Int = (values()[key] as? Number)?.toInt() ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (values()[key] as? Number)?.toLong() ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (values()[key] as? Number)?.toFloat() ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = values()[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = values().containsKey(key) || backing.contains(key)

    override fun edit(): SharedPreferences.Editor = Ed()

    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {
        if (l != null) synchronized(lock) { listeners[l] = true }
    }
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {
        if (l != null) synchronized(lock) { listeners.remove(l) }
    }

    private inner class Ed : SharedPreferences.Editor {
        private val puts = LinkedHashMap<String, Any?>()   // null value = remove
        private var clear = false

        override fun putString(key: String, value: String?) = apply { puts[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { puts[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { puts[key] = value }
        override fun putLong(key: String, value: Long) = apply { puts[key] = value }
        override fun putFloat(key: String, value: Float) = apply { puts[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { puts[key] = value }
        override fun remove(key: String) = apply { puts[key] = null }
        override fun clear() = apply { clear = true }

        private fun write(sync: Boolean): Boolean {
            val changed: List<String>
            val ok: Boolean
            synchronized(lock) {
                val m = values()
                val e = backing.edit()
                if (clear) { e.clear(); m.clear() }
                for ((k, v) in puts) {
                    if (v == null) { e.remove(k); m.remove(k); continue }
                    when (val enc = RelaySealedValue.encode(v, sealer)) {
                        is String -> e.putString(k, enc)
                        is Int -> e.putInt(k, enc)
                        is Long -> e.putLong(k, enc)
                        is Float -> e.putFloat(k, enc)
                        is Boolean -> e.putBoolean(k, enc)
                        is Set<*> -> @Suppress("UNCHECKED_CAST") e.putStringSet(k, enc as Set<String>)
                    }
                    m[k] = v
                }
                ok = if (sync) e.commit() else { e.apply(); true }
                changed = puts.keys.toList()
            }
            val ls = synchronized(lock) { listeners.keys.toList() }
            for (l in ls) for (k in changed) runCatching { l.onSharedPreferenceChanged(this@RelaySealedPrefs, k) }
            return ok
        }

        override fun commit(): Boolean = write(true)
        override fun apply() { write(false) }
    }
}
