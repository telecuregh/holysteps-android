package com.holysteps.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path.Companion.toPath
import java.io.File
import java.security.KeyStore
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encryption for everything personal HolySteps keeps on the phone: the main settings store (cycle, journals, prayers,
 * check-ins, goals), the baby tracker, walk routes and the medicine list. AES-256-GCM with a key generated inside
 * Android's Keystore, which never leaves the phone's secure hardware, on top of Android's own file encryption.
 *
 * Sealed data starts with [MAGIC]; anything without it is read as the older plain format and is sealed the next time
 * it is written, so updating the app moves existing data over by itself and nothing is lost.
 */
object LocalCrypto {
    private const val ALIAS = "holysteps_local_v1"
    private val MAGIC = byteArrayOf('H'.code.toByte(), 'S'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
    private const val IV = 12

    @Volatile private var cached: SecretKey? = null

    private fun key(): SecretKey {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val k = if (ks.containsAlias(ALIAS)) {
                // The key is already there: use it or fail. A new key made over it would lock away, for good, everything
                // sealed with the old one, so a Keystore that merely answers badly for a moment must never cause that.
                ks.getKey(ALIAS, null) as? SecretKey ?: throw IllegalStateException("The saved key couldn't be loaded.")
            } else {
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                    init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256).build())
                    generateKey()
                }
            }
            cached = k
            return k
        }
    }

    fun isSealed(b: ByteArray): Boolean = b.size >= MAGIC.size + IV + 16 && b.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    /**
     * Encrypts [plain]; a Keystore that is only busy for a moment is waited out. **Throws** when it can't be used: the
     * caller keeps the data in memory and tries again ([files], SealedSharedPreferences, the DataStore serializer), and
     * plaintext is never written instead (SECURITY-REVIEW 14).
     */
    fun seal(plain: ByteArray): ByteArray = CryptoRetry.attempt(RETRY_PAUSES_MS, reset = { cached = null }) {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
        MAGIC + c.iv + c.doFinal(plain)
    }

    /** Pauses before each new try when the Keystore briefly can't answer (right after a restart, for example): at most about a second in all. */
    private val RETRY_PAUSES_MS = longArrayOf(0, 250, 700)

    /**
     * Decrypts what [seal] made; data in the older plain format comes back unchanged. Throws if sealed data can't be opened.
     * A Keystore that is only busy for a moment is waited out, so a short hiccup never looks like lost data.
     */
    fun open(data: ByteArray): ByteArray {
        if (!isSealed(data)) return data
        return CryptoRetry.attempt(RETRY_PAUSES_MS, reset = { cached = null }) {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(MAGIC.size, MAGIC.size + IV)))
            c.doFinal(data.copyOfRange(MAGIC.size + IV, data.size))
        }
    }

    /** True while changes wait in memory because the Keystore couldn't seal them (the app shows a notice). */
    val unsaved = kotlinx.coroutines.flow.MutableStateFlow(false)
    init { StorageHealth.listener = { unsaved.value = it } }

    /** Sealed file writes: kept in memory and retried when the Keystore can't seal, never written plain. */
    val files = SealedFileWriter(KeystoreSealer)

    fun readBytes(f: File): ByteArray = files.pending(f) ?: open(f.readBytes())
    fun readText(f: File): String = String(readBytes(f), Charsets.UTF_8)
    /** Returns false when the text is only in memory for now (the notice shows; it is saved on a later try). */
    fun writeText(f: File, text: String): Boolean = files.write(f, text.toByteArray(Charsets.UTF_8))
    fun writeBytes(f: File, bytes: ByteArray): Boolean = files.write(f, bytes)
    fun exists(f: File): Boolean = f.exists() || files.pending(f) != null
    fun delete(f: File): Boolean { files.forget(f); return f.delete() }

    /**
     * For values kept inside a sealed store (SealedPrefs): sealed again and base64'd, with a prefix so older plain values
     * still read. If the Keystore can't seal it, the value goes in unsealed, but only into the sealed store, whose own
     * write then fails and keeps it in memory until the Keystore answers: it never reaches the disk in the clear.
     */
    fun sealString(plain: String): String {
        val s = runCatching { seal(plain.toByteArray(Charsets.UTF_8)) }.getOrNull() ?: return plain
        return "hse1:" + android.util.Base64.encodeToString(s, android.util.Base64.NO_WRAP)
    }

    fun openString(stored: String?): String? {
        if (stored == null || !stored.startsWith("hse1:")) return stored
        return runCatching { String(open(android.util.Base64.decode(stored.substring(5), android.util.Base64.NO_WRAP)), Charsets.UTF_8) }.getOrNull()
    }
}

/**
 * The Preferences format DataStore already uses, sealed with [LocalCrypto]. Reads the older plain files too.
 * When the Keystore can't seal, the file's current (sealed) bytes are written back unchanged, so DataStore keeps the
 * new values in memory while nothing new reaches the disk; [onSealFailed] then schedules a retry that rewrites them.
 */
private class SealedPreferencesSerializer(private val file: () -> File, private val onSeal: (ok: Boolean) -> Unit) : OkioSerializer<Preferences> {
    override val defaultValue: Preferences get() = emptyPreferences()

    override suspend fun readFrom(source: BufferedSource): Preferences {
        val bytes = source.readByteArray()
        if (bytes.isEmpty()) return emptyPreferences()
        val plain = try { LocalCrypto.open(bytes) } catch (e: Exception) { throw CorruptionException("Couldn't open the saved data.", e) }
        val prefs = PreferencesSerializer.readFrom(Buffer().write(plain))
        // An unencrypted file could have been written by anyone: keep its data, but not a plan.
        return if (LocalCrypto.isSealed(bytes)) prefs else PlanGuard.strip(prefs)
    }

    override suspend fun writeTo(t: Preferences, sink: BufferedSink) {
        val buf = Buffer()
        PreferencesSerializer.writeTo(t, buf)
        val sealed = runCatching { LocalCrypto.seal(buf.readByteArray()) }.getOrNull()
        if (sealed != null && LocalCrypto.isSealed(sealed)) { sink.write(sealed); onSeal(true); return }
        sink.write(runCatching { file().takeIf { it.isFile }?.readBytes() }.getOrNull() ?: ByteArray(0))
        onSeal(false)
    }
}

/**
 * Plan state (what is paid for, when it ends, the free week, the plan clock) is only believed when it comes out of a
 * file this phone's Keystore encrypted. Older unencrypted files are still read so no personal data is lost, but a
 * plan found in one is dropped: otherwise swapping the settings file for a hand-made unencrypted one would switch
 * every plan on. The real plan comes back from the account the next time the phone is online.
 */
internal object PlanGuard {
    val KEYS: Set<String> = setOf(
        "is_premium", "subscription_plan", "subscription_tier", "admin_granted_premium",
        "plan_ends_faith", "plan_ends_fitness", "plan_ends_cycle", "plan_ends_wellness", "trial_used_at", "free_ai_queries",
        "plan_clock_ms", "plan_clock_elapsed", "plan_clock_boot", "plan_clock_sync", "legacy_trackers", "trial_auto_done"
    )

    fun strip(p: Preferences): Preferences {
        val drop = p.asMap().keys.filter { it.name in KEYS }
        if (drop.isEmpty()) return p
        val m = p.toMutablePreferences()
        for (k in drop) {
            @Suppress("UNCHECKED_CAST")
            m.remove(k as Preferences.Key<Any>)
        }
        return m
    }
}

/** One encrypted Preferences store per file name, for the whole process (DataStore must never open a file twice). */
internal object SealedStores {
    private val stores = HashMap<String, DataStore<Preferences>>()

    fun get(ctx: Context, name: String): DataStore<Preferences> = synchronized(stores) {
        stores.getOrPut(name) {
            val app = ctx.applicationContext
            val file = app.preferencesDataStoreFile(name)
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            var storeRef: DataStore<Preferences>? = null
            var failures = 0
            var retryQueued = false
            val serializer = SealedPreferencesSerializer({ file }) { ok ->
                StorageHealth.set("ds:$name", !ok)
                if (ok) { failures = 0; return@SealedPreferencesSerializer }
                if (retryQueued) return@SealedPreferencesSerializer
                retryQueued = true
                StorageHealth.schedule(StorageHealth.retryDelayMs(failures++)) {
                    retryQueued = false
                    storeRef?.let { st -> scope.launch { runCatching { st.edit { it[SEALED_MARK] = (it[SEALED_MARK] ?: 0) + 1 } } } }
                }
            }
            val store = DataStoreFactory.create(
                storage = OkioStorage(
                    fileSystem = FileSystem.SYSTEM,
                    serializer = serializer,
                    producePath = { file.absolutePath.toPath() },
                ),
                // If the file still can't be opened after waiting out a Keystore hiccup (for example the key was wiped), start
                // clean instead of failing on every launch. A copy is kept first, and the encrypted backup brings data back too.
                corruptionHandler = ReplaceFileCorruptionHandler { UnreadableCopy.keep(file); emptyPreferences() },
                scope = scope,
            )
            storeRef = store
            UnreadableCopy.recoverInto(store, file, scope)
            sealIfPlain(store, file, scope)
            store
        }
    }
}

/**
 * A file still in the older plain format is only sealed when it is next written, which for a store nobody touches could
 * be never: write it once now (a marker key forces the write; DataStore skips writes that change nothing).
 */
private fun sealIfPlain(store: DataStore<Preferences>, file: File, scope: CoroutineScope) {
    scope.launch {
        runCatching {
            if (!file.isFile || file.length() == 0L) return@runCatching
            val head = file.inputStream().use { s -> ByteArray(minOf(file.length(), 64L).toInt()).also { s.read(it) } }
            if (LocalCrypto.isSealed(head) || head.size < 4 || head.copyOfRange(0, 4).contentEquals("HSE1".toByteArray())) return@runCatching
            store.data.first()   // read (and so moved into memory) before the write
            store.edit { it[SEALED_MARK] = (it[SEALED_MARK] ?: 0) + 1 }
        }
    }
}

private val SEALED_MARK = androidx.datastore.preferences.core.intPreferencesKey("__sealed_once")

/** Retrying for [LocalCrypto]; kept apart from the Keystore so it can be tested on a computer. */
internal object CryptoRetry {
    /** True when trying again can't help: the key worked, but the saved bytes don't belong to it or are damaged. */
    fun isPermanent(e: Throwable): Boolean {
        var t: Throwable? = e
        var depth = 0
        while (t != null && depth < 5) {
            if (t is BadPaddingException || t is IllegalBlockSizeException) return true   // AEADBadTagException is a BadPaddingException
            t = t.cause
            depth++
        }
        return false
    }

    /**
     * Runs [block]. If it fails for a reason that may pass (the Keystore not ready for a moment), [reset] is called and it
     * is tried again after each pause in [pausesMs]; a failure that can't pass is thrown straight away. The last
     * failure is thrown when every try has failed.
     */
    fun <T> attempt(pausesMs: LongArray, reset: () -> Unit = {}, sleep: (Long) -> Unit = { Thread.sleep(it) }, block: () -> T): T {
        var failure: Exception? = null
        for (i in 0..pausesMs.size) {
            try {
                return block()
            } catch (e: Exception) {
                if (isPermanent(e)) throw e
                failure = e
            }
            if (i < pausesMs.size) {
                reset()
                if (pausesMs[i] > 0) sleep(pausesMs[i])
            }
        }
        throw failure ?: IllegalStateException("No attempt was made.")
    }
}

/**
 * When a store can't be opened, DataStore starts it clean. Before that happens a copy of the file is kept, and on later
 * launches it is tried again: if the trouble was only a Keystore that wasn't ready, everything in it comes back.
 * A copy that can never be opened (or has waited a month) is deleted, so nothing lingers.
 */
internal object UnreadableCopy {
    private const val MAX_BYTES = 8L * 1024 * 1024
    private const val KEEP_MS = 30L * 24 * 60 * 60 * 1000

    fun fileFor(store: File) = File(store.parentFile, store.name + ".unreadable")

    /** Keeps the first copy only: later failures never replace it, since it is the one most likely to hold real data. */
    fun keep(store: File) {
        runCatching {
            val copy = fileFor(store)
            if (!copy.exists() && store.isFile && store.length() in 1..MAX_BYTES) store.copyTo(copy)
        }
    }

    /** Puts into [into] what [from] holds that [into] doesn't have: values already in the new store always win. */
    fun mergeMissing(into: MutablePreferences, from: Preferences) {
        for ((key, value) in from.asMap()) {
            if (!into.contains(key)) {
                @Suppress("UNCHECKED_CAST")
                into[key as Preferences.Key<Any>] = value
            }
        }
    }

    /** At startup: if a copy was kept earlier, try it again now and fold in whatever the new store lacks. */
    fun recoverInto(store: DataStore<Preferences>, file: File, scope: CoroutineScope) {
        val copy = fileFor(file)
        if (!copy.exists()) return
        scope.launch {
            runCatching {
                val recovered = try {
                    val raw = copy.readBytes()
                    val read = PreferencesSerializer.readFrom(Buffer().write(LocalCrypto.open(raw)))
                    if (LocalCrypto.isSealed(raw)) read else PlanGuard.strip(read)
                } catch (e: Exception) {
                    val hopeless = CryptoRetry.isPermanent(e) || e is CorruptionException
                    if (hopeless || System.currentTimeMillis() - copy.lastModified() > KEEP_MS) copy.delete()
                    return@runCatching
                }
                store.edit { mergeMissing(it, recovered) }
                copy.delete()
            }
        }
    }
}
