package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Base64

/** One account preference. No measurements, logs, age or device identifier. */
internal object WellnessPreference {
    private const val PATH = "/account/wellness"
    private fun context(uid: String) = "holysteps-wellness-v1:$uid"

    fun encode(uid: String, code: String, value: UserGender): String? {
        val flag = when (value) {
            UserGender.MALE -> 1
            UserGender.FEMALE -> 2
            UserGender.UNSET -> return null
        }
        val sealed = Vault.seal(Vault.backupKeys(code).key, byteArrayOf(flag.toByte()), context(uid))
        return Base64.getEncoder().encodeToString(sealed)
    }

    fun decode(uid: String, code: String, box: String): UserGender? {
        if (box.length != 44) return null
        val bytes = runCatching { Base64.getDecoder().decode(box) }.getOrNull() ?: return null
        return when (Vault.open(Vault.backupKeys(code).key, bytes, context(uid))?.singleOrNull()?.toInt()) {
            1 -> UserGender.MALE
            2 -> UserGender.FEMALE
            else -> null
        }
    }

    private fun current(raw: String?) = when (raw) {
        "MALE" -> UserGender.MALE
        "FEMALE" -> UserGender.FEMALE
        else -> UserGender.UNSET
    }

    suspend fun sync(ctx: Context) = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        val uid = FirebaseGate.auth(app)?.currentUser?.uid ?: return@withContext
        val owner = Account.username(app) ?: return@withContext
        val code = Backup.recoveryCode(app) ?: return@withContext
        fun stillOwner(): Boolean {
            val user = FirebaseGate.auth(app)?.currentUser ?: return false
            return TeenMode.band.value == AgeBand.ADULT && KidsMode.savedKid(app) == null &&
                !user.isAnonymous && user.uid == uid && user.email == AccountRules.email(owner) &&
                Account.status.value.signedIn && Account.username(app) == owner && Account.ownsCode(app, code)
        }
        if (!stillOwner()) return@withContext
        val headers = mapOf("X-HolySteps-Adult" to "1", "Content-Type" to "application/json")
        val response = Vault.request("GET", PATH, headers, maxBytes = 1024, owner = owner)
        ensureActive()
        if (!response.ok || !stillOwner()) return@withContext
        val data = JSONObject(response.text())
        if (!data.has("choice")) return@withContext
        val store = app.holyDataStore
        val local = current(store.data.first()[PrefKeys.USER_GENDER])
        if (data.isNull("choice")) {
            val sealed = encode(uid, code, local) ?: return@withContext
            val body = JSONObject().put("choice", sealed).put("version", data.getString("version"))
            ensureActive()
            if (stillOwner()) Vault.request("PUT", PATH, headers, body.toString().toByteArray(), owner = owner)
        } else if (local == UserGender.UNSET) {
            val restored = decode(uid, code, data.getString("choice")) ?: return@withContext
            ensureActive()
            store.edit { prefs ->
                if (stillOwner() && current(prefs[PrefKeys.USER_GENDER]) == UserGender.UNSET)
                    prefs[PrefKeys.USER_GENDER] = restored.name
            }
        }
    }
}
