package com.holysteps.app.data

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.WeakHashMap
import java.util.concurrent.Executors

// Shared by the phone app and the watch app (both add src/sealedcore/kotlin as a source folder): an encrypted
// SharedPreferences store with a safe move from the older plain file. No Android classes but the interfaces, so it is
// tested on a computer (SealedPrefsTest, PlaintextScanTest).

/** Encrypts and opens bytes. [KeystoreSealer] on the phone; a software key in the tests. */
interface ByteSealer {
    fun seal(plain: ByteArray): ByteArray
    fun open(data: ByteArray): ByteArray
    fun isSealed(data: ByteArray): Boolean
}

/**
 * The store itself. Free of Android classes apart from the SharedPreferences interfaces, so it is tested on a computer
 * (SealedPrefsTest, PlaintextScanTest).
 */
class SealedSharedPreferences(
    val name: String,
    private val file: File,
    private val sealer: ByteSealer,
    private val legacy: Legacy?,
    private val dispatch: (Runnable) -> Unit,
    private val now: () -> Long = { System.currentTimeMillis() },
) : SharedPreferences {

    interface Legacy {
        fun exists(): Boolean
        fun read(): Map<String, Any?>
        fun delete(): Boolean
    }

    private val lock = Any()
    private val writeLock = Any()
    private var map: HashMap<String, Any?>? = null
    private var generation = 0L
    private var written = 0L
    /** The plain file's values are in memory but the plain file is still there: removed after the next good write. */
    @Volatile private var legacyPending = false
    private val listeners = WeakHashMap<SharedPreferences.OnSharedPreferenceChangeListener, Any>()

    // ── Loading and moving the older plain file over ────────────────────────

    private fun loaded(): HashMap<String, Any?> {
        map?.let { return it }
        synchronized(lock) {
            map?.let { return it }
            val m = load()
            map = m
            return m
        }
    }

    private fun load(): HashMap<String, Any?> {
        val m = HashMap<String, Any?>()
        var rewrite = false
        var justFailed = false
        if (file.exists()) {
            try {
                val raw = file.readBytes()
                if (raw.isNotEmpty()) {
                    m.putAll(decode(sealer.open(raw)))
                    if (!sealer.isSealed(raw)) rewrite = true   // written while the Keystore couldn't be used: seal it now
                }
            } catch (e: Exception) {
                // Can't be opened even after waiting out a Keystore hiccup: keep a copy, start clean, try the copy later.
                keepUnreadable()
                justFailed = true
            }
        }
        // A copy kept on an earlier launch: try it again now (not the one just made from the file that failed this moment).
        if (!justFailed) recoverUnreadable(m)?.let { if (it) rewrite = true }
        if (legacy != null) {
            val moved = runCatching { migrateLegacy(m) }.getOrDefault(false)
            if (moved) rewrite = false else legacyPending = runCatching { legacy?.exists() == true }.getOrDefault(false)
        }
        if (rewrite) runCatching { writeSnapshot(HashMap(m)) }
        return m
    }

    /**
     * Folds the plain file's values in (values already sealed win: they are newer), writes the sealed file, checks it
     * reads back the same, and only then deletes the plain file. Returns true when the sealed file was written.
     */
    private fun migrateLegacy(m: HashMap<String, Any?>): Boolean {
        val l = legacy ?: return false
        if (!l.exists()) return false
        val old = l.read()
        for ((k, v) in old) if (!m.containsKey(k) && v != null) m[k] = copyValue(v)
        val snapshot = HashMap(m)
        if (!writeSnapshot(snapshot)) return false
        val back = runCatching { decode(sealer.open(file.readBytes())) }.getOrNull() ?: return false
        if (!sameContent(back, snapshot)) return false
        // Every value of the plain file is now in the sealed one and reads back: the plain file can go.
        l.delete()
        return true
    }

    private fun dropLegacyIfSaved(snap: Map<String, Any?>) {
        runCatching {
            val back = decode(sealer.open(file.readBytes()))
            if (sameContent(back, snap)) { legacy?.delete(); legacyPending = false }
        }
    }

    // ── The copy kept when a sealed file can't be opened ────────────────────

    private val unreadable get() = File(file.parentFile, file.name + ".unreadable")

    private fun keepUnreadable() {
        runCatching {
            val copy = unreadable
            if (!copy.exists() && file.isFile && file.length() in 1..MAX_BYTES) file.copyTo(copy)
        }
    }

    /** Returns true when something came back from the kept copy, null when there was no copy. */
    private fun recoverUnreadable(m: HashMap<String, Any?>): Boolean? {
        val copy = unreadable
        if (!copy.exists()) return null
        return try {
            val got = decode(sealer.open(copy.readBytes()))
            var any = false
            for ((k, v) in got) if (!m.containsKey(k)) { m[k] = v; any = true }
            copy.delete()
            any
        } catch (e: Exception) {
            if (isPermanent(e) || e is org.json.JSONException || now() - copy.lastModified() > KEEP_MS) copy.delete()
            false
        }
    }

    // ── Writing ─────────────────────────────────────────────────────────────

    /** Writes [snapshot] sealed, atomically (temporary file, flushed to disk, then renamed). */
    private fun writeSnapshot(snapshot: Map<String, Any?>): Boolean = synchronized(writeLock) {
        try {
            file.parentFile?.mkdirs()
            val bytes = sealer.seal(encode(snapshot))
            // Never plaintext on disk: a sealer that couldn't seal fails the write, and the data stays in memory (retried).
            if (!sealer.isSealed(bytes)) return false
            val tmp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
            if (!tmp.renameTo(file)) { file.delete(); if (!tmp.renameTo(file)) { tmp.delete(); return false } }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Writes the newest state, unless a later write already did. */
    private fun flush(): Boolean = synchronized(writeLock) {
        val (gen, snap) = synchronized(lock) { generation to HashMap(loaded()) }
        if (gen <= written) return true
        val ok = writeSnapshot(snap)
        if (ok) {
            written = maxOf(written, gen)
            if (legacyPending) dropLegacyIfSaved(snap)
            failures = 0
            StorageHealth.set("prefs:$name", false)
        } else {
            // The Keystore couldn't seal it: keep everything in memory, tell the person, and try again with growing pauses.
            StorageHealth.set("prefs:$name", true)
            val delay = StorageHealth.retryDelayMs(failures++)
            StorageHealth.schedule(delay) { WRITER.execute { flush() } }
        }
        ok
    }

    @Volatile private var failures = 0

    /** True when changes are only in memory because the last write couldn't be sealed. */
    val unsaved: Boolean get() = synchronized(lock) { generation > written }

    // ── SharedPreferences ───────────────────────────────────────────────────

    override fun getAll(): MutableMap<String, *> = synchronized(lock) { HashMap(loaded().mapValues { (_, v) -> copyValue(v) }) }

    override fun getString(key: String, defValue: String?): String? = synchronized(lock) { (loaded()[key] as String?) ?: defValue }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        synchronized(lock) { (loaded()[key] as Set<String>?)?.toMutableSet() ?: defValues }

    override fun getInt(key: String, defValue: Int): Int = synchronized(lock) { (loaded()[key] as Int?) ?: defValue }
    override fun getLong(key: String, defValue: Long): Long = synchronized(lock) { (loaded()[key] as Long?) ?: defValue }
    override fun getFloat(key: String, defValue: Float): Float = synchronized(lock) { (loaded()[key] as Float?) ?: defValue }
    override fun getBoolean(key: String, defValue: Boolean): Boolean = synchronized(lock) { (loaded()[key] as Boolean?) ?: defValue }
    override fun contains(key: String): Boolean = synchronized(lock) { loaded().containsKey(key) }

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        synchronized(lock) { listeners[listener] = Unit }
    }

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        synchronized(lock) { listeners.remove(listener) }
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private val changes = LinkedHashMap<String, Any?>()   // null value: remove
        private var clear = false

        private fun put(key: String, value: Any?): SharedPreferences.Editor { synchronized(changes) { changes[key] = value }; return this }

        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, values: MutableSet<String>?) = put(key, values?.toSet())
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = put(key, null)
        override fun clear(): SharedPreferences.Editor { synchronized(changes) { clear = true }; return this }

        /** Applies the edit in memory; returns the keys that changed (a null entry: the store was cleared). */
        private fun toMemory(): List<String?> {
            val c: Map<String, Any?>
            val cl: Boolean
            synchronized(changes) { c = LinkedHashMap(changes); cl = clear; changes.clear(); clear = false }
            val keys = ArrayList<String?>()
            synchronized(lock) {
                val m = loaded()
                var changed = false
                if (cl && m.isNotEmpty()) { m.clear(); changed = true }
                if (cl) keys.add(null)
                for ((k, v) in c) {
                    if (v == null) {
                        if (m.containsKey(k)) { m.remove(k); changed = true; keys.add(k) }
                    } else if (!m.containsKey(k) || !sameValue(m[k], v)) {
                        m[k] = v; changed = true; keys.add(k)
                    }
                }
                if (changed) generation++
            }
            return keys
        }

        private fun notify(keys: List<String?>) {
            if (keys.isEmpty()) return
            val ls = synchronized(lock) { listeners.keys.toList() }
            if (ls.isEmpty()) return
            dispatch(Runnable { for (k in keys.asReversed()) for (l in ls) l.onSharedPreferenceChanged(this@SealedSharedPreferences, k) })
        }

        override fun commit(): Boolean {
            val keys = toMemory()
            val ok = flush()
            notify(keys)
            return ok
        }

        override fun apply() {
            val keys = toMemory()
            WRITER.execute { flush() }
            notify(keys)
        }
    }

    /** For tests: waits for every pending apply() to reach the disk. */
    fun awaitWrites() {
        val done = java.util.concurrent.CountDownLatch(1)
        WRITER.execute { done.countDown() }
        done.await()
    }

    companion object {
        private const val MAX_BYTES = 8L * 1024 * 1024
        private const val KEEP_MS = 30L * 24 * 60 * 60 * 1000

        /** One background thread writes every store, in order (as Android's own SharedPreferences do). */
        private val WRITER = Executors.newSingleThreadExecutor { r -> Thread(r, "sealed-prefs").apply { isDaemon = true } }

        /** The store's content as JSON: {"v":1,"m":{key:[type, value]}}; float bits are kept exactly. */
        fun encode(m: Map<String, Any?>): ByteArray {
            val o = JSONObject()
            for ((k, v) in m) {
                val a = when (v) {
                    is String -> JSONArray().put("s").put(v)
                    is Int -> JSONArray().put("i").put(v)
                    is Long -> JSONArray().put("l").put(v)
                    is Float -> JSONArray().put("f").put(java.lang.Float.floatToRawIntBits(v))
                    is Boolean -> JSONArray().put("b").put(v)
                    is Set<*> -> JSONArray().put("ss").put(JSONArray().also { s -> v.forEach { s.put(it.toString()) } })
                    else -> continue
                }
                o.put(k, a)
            }
            return JSONObject().put("v", 1).put("m", o).toString().toByteArray(Charsets.UTF_8)
        }

        fun decode(bytes: ByteArray): Map<String, Any?> {
            val m = JSONObject(String(bytes, Charsets.UTF_8)).getJSONObject("m")
            val out = HashMap<String, Any?>()
            for (k in m.keys()) {
                val a = m.getJSONArray(k)
                out[k] = when (a.getString(0)) {
                    "s" -> a.getString(1)
                    "i" -> a.getInt(1)
                    "l" -> a.getLong(1)
                    "f" -> java.lang.Float.intBitsToFloat(a.getInt(1))
                    "b" -> a.getBoolean(1)
                    "ss" -> a.getJSONArray(1).let { s -> (0 until s.length()).map { s.getString(it) }.toSet() }
                    else -> continue
                }
            }
            return out
        }

        /** The key worked but the bytes don't belong to it or are damaged: trying again can't help. */
        private fun isPermanent(e: Throwable): Boolean {
            var t: Throwable? = e
            var depth = 0
            while (t != null && depth < 5) {
                if (t is javax.crypto.BadPaddingException || t is javax.crypto.IllegalBlockSizeException) return true
                t = t.cause; depth++
            }
            return false
        }

        private fun copyValue(v: Any?): Any? = if (v is Set<*>) v.toSet() else v

        private fun sameValue(a: Any?, b: Any?): Boolean = when {
            a is Set<*> && b is Set<*> -> a.map { it.toString() }.toSet() == b.map { it.toString() }.toSet()
            else -> a == b
        }

        private fun sameContent(a: Map<String, Any?>, b: Map<String, Any?>): Boolean =
            a.keys == b.keys && a.all { (k, v) -> sameValue(v, b[k]) }
    }
}

/**
 * Whether anything personal is waiting in memory because the Keystore couldn't seal it (SECURITY-REVIEW 14: never write
 * plaintext instead). The app shows a notice while [unsaved] is true; every source retries on its own.
 */
object StorageHealth {
    private val bad = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile var listener: ((Boolean) -> Unit)? = null

    val unsaved: Boolean get() = bad.isNotEmpty()

    fun set(source: String, failing: Boolean) {
        val changed = if (failing) bad.add(source) else bad.remove(source)
        if (changed) listener?.invoke(bad.isNotEmpty())
    }

    /** Pauses between tries: 2 s, 10 s, 30 s, 1 min, then every 5 minutes. */
    fun retryDelayMs(failures: Int): Long = when (failures) { 0 -> 2_000L; 1 -> 10_000L; 2 -> 30_000L; 3 -> 60_000L; else -> 300_000L }

    private val timer by lazy {
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "sealed-retry").apply { isDaemon = true } }
    }

    fun schedule(delayMs: Long, r: () -> Unit) { timer.schedule({ runCatching(r) }, delayMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
}

/**
 * Writes sealed files. When the Keystore can't seal, nothing is written: the bytes are kept in memory (readers get them
 * from [pending]), the notice is shown, and the write is retried with growing pauses until it succeeds.
 */
class SealedFileWriter(private val sealer: ByteSealer, private val schedule: (Long, () -> Unit) -> Unit = StorageHealth::schedule) {
    private val pending = LinkedHashMap<String, Pair<File, ByteArray>>()
    private var failures = 0
    private var retryQueued = false

    /** Returns true when [plain] reached the disk sealed; false when it is kept in memory for now. */
    fun write(f: File, plain: ByteArray): Boolean {
        val ok = tryWrite(f, plain)
        synchronized(this) {
            if (ok) pending.remove(f.path) else pending[f.path] = f to plain.copyOf()
            update()
        }
        return ok
    }

    /** The newest bytes for [f] still waiting in memory, or null. */
    fun pending(f: File): ByteArray? = synchronized(this) { pending[f.path]?.second?.copyOf() }

    fun hasPending(): Boolean = synchronized(this) { pending.isNotEmpty() }

    /** Drops what waits for [f] (the file was deleted on purpose). */
    fun forget(f: File) = synchronized(this) { pending.remove(f.path); update() }

    fun retryNow() {
        val todo = synchronized(this) { retryQueued = false; pending.values.toList() }
        for ((f, b) in todo) {
            if (tryWrite(f, b)) synchronized(this) { if (pending[f.path]?.second === b) pending.remove(f.path) }
        }
        synchronized(this) { update() }
    }

    private fun update() {
        StorageHealth.set("files", pending.isNotEmpty())
        if (pending.isEmpty()) { failures = 0; return }
        if (!retryQueued) { retryQueued = true; schedule(StorageHealth.retryDelayMs(failures++)) { retryNow() } }
    }

    private fun tryWrite(f: File, plain: ByteArray): Boolean = try {
        val bytes = sealer.seal(plain)
        if (!sealer.isSealed(bytes)) false else {
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp")
            FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
            if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) { tmp.delete(); false } else true } else true
        }
    } catch (e: Exception) { false }
}
