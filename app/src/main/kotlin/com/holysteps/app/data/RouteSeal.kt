package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Routes that do something on arrival (start recording a walk, open a live room) are accepted from a notification only
 * when it carries this app's own seal: an HMAC of the route with a random key that never leaves the phone (in
 * no-backup storage). MainActivity is exported, so without this any other app could start one with an Intent.
 */
object RouteSeal {
    const val EXTRA = "open_route_seal"
    private const val PREFS = "route_seal"

    private fun key(ctx: Context): ByteArray {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString("k", null)?.let { s -> return s.chunked(2).map { it.toInt(16).toByte() }.toByteArray() }
        val k = ByteArray(32).also { SecureRandom().nextBytes(it) }
        p.edit().putString("k", k.joinToString("") { "%02x".format(it) }).apply()
        return k
    }

    fun seal(ctx: Context, route: String): String {
        val mac = Mac.getInstance("HmacSHA256"); mac.init(SecretKeySpec(key(ctx), "HmacSHA256"))
        return mac.doFinal(route.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    /** [intent] with [route] and its seal. */
    fun put(ctx: Context, intent: Intent, route: String): Intent = intent.putExtra("open_route", route).putExtra(EXTRA, seal(ctx, route))

    fun valid(ctx: Context, route: String, seal: String?): Boolean =
        seal != null && MessageDigest.isEqual(seal(ctx, route).toByteArray(), seal.toByteArray())

    /** Routes that act on arrival and so need a seal. */
    fun needsSeal(route: String): Boolean = route == "walk_live?go=1" || route.startsWith("live_room?")
}
