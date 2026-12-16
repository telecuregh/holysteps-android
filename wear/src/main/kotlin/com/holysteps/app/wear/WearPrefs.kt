package com.holysteps.app.wear

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.holysteps.app.data.ByteSealer
import com.holysteps.app.data.SealedSharedPreferences
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The watch's settings (the phone's Faith in Fitness level and language, which prayers are done today), encrypted on
 * the watch like the phone's own: AES-256-GCM with a key in the watch's Keystore, through the same store the phone
 * uses (SealedSharedPreferences). The older plain files move over by themselves the first time they are opened.
 */
object WearPrefs {
    private val stores = HashMap<String, SealedSharedPreferences>()

    fun of(ctx: Context, name: String): SharedPreferences {
        val app = ctx.applicationContext ?: ctx
        synchronized(stores) {
            stores[name]?.let { return it }
            val um = app.getSystemService(android.os.UserManager::class.java)
            if (um != null && !um.isUserUnlocked) throw IllegalStateException("Settings are not available until the watch is unlocked")
            val s = SealedSharedPreferences(
                name = name,
                file = File(File(app.noBackupFilesDir, "sealed_prefs"), "$name.hsp"),
                sealer = WearSealer,
                legacy = object : SealedSharedPreferences.Legacy {
                    private val xml get() = File(File(app.applicationInfo.dataDir, "shared_prefs"), "$name.xml")
                    override fun exists() = xml.exists() || File(xml.path + ".bak").exists()
                    override fun read(): Map<String, Any?> = app.getSharedPreferences(name, Context.MODE_PRIVATE).all
                    override fun delete() = app.deleteSharedPreferences(name)
                },
                dispatch = { r ->
                    val main = android.os.Looper.getMainLooper()
                    if (android.os.Looper.myLooper() == main) r.run() else android.os.Handler(main).post(r)
                },
            )
            stores[name] = s
            return s
        }
    }
}

/** Same format as the phone's LocalCrypto: "HSE1", a 12-byte IV, then AES-GCM. Plain data reads back unchanged. */
internal object WearSealer : ByteSealer {
    private const val ALIAS = "holysteps_wear_local_v1"
    private val MAGIC = "HSE1".toByteArray(Charsets.US_ASCII)
    private const val IV = 12
    @Volatile private var cached: SecretKey? = null

    @Synchronized private fun key(): SecretKey {
        cached?.let { return it }
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val k = if (ks.containsAlias(ALIAS)) ks.getKey(ALIAS, null) as? SecretKey ?: throw IllegalStateException("The saved key couldn't be loaded.")
        else KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
        cached = k
        return k
    }

    override fun isSealed(data: ByteArray) = data.size >= MAGIC.size + IV + 16 && data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    /** Throws when the Keystore can't be used: the store keeps the data in memory and retries; never plaintext on disk. */
    override fun seal(plain: ByteArray): ByteArray {
        var last: Exception? = null
        for (pause in longArrayOf(0, 250, 700)) {
            if (pause > 0) Thread.sleep(pause)
            try {
                val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
                return MAGIC + c.iv + c.doFinal(plain)
            } catch (e: Exception) { last = e; cached = null }
        }
        throw last ?: IllegalStateException("Couldn't seal.")
    }

    override fun open(data: ByteArray): ByteArray {
        if (!isSealed(data)) return data
        var last: Exception? = null
        for (pause in longArrayOf(0, 250, 700)) {
            if (pause > 0) Thread.sleep(pause)
            try {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(MAGIC.size, MAGIC.size + IV)))
                return c.doFinal(data.copyOfRange(MAGIC.size + IV, data.size))
            } catch (e: javax.crypto.BadPaddingException) { throw e }
            catch (e: Exception) { last = e; cached = null }
        }
        throw last ?: IllegalStateException("Couldn't open.")
    }
}
