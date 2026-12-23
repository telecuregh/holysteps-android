package com.holysteps.app.data

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * HolySteps Link (phone → computer), protocol v1: the parts with no Android in them, so they can be tested and so the
 * web and iPhone apps can be checked against the same values. The full contract is hs-webapp/docs/SYNC_PROTOCOL.md.
 *
 *  - [LinkCode]: what the computer's QR code (or the holysteps.org/link#… / holysteps://link#… address) carries.
 *  - [LinkBox]: the sealed envelope every signaling message travels in (AES-256-GCM under the QR's key).
 *  - [LinkPayload]: the backup, gzip-compressed, cut into data-channel frames.
 */

/** The pairing code from the computer: protocol version, session id and the 32-byte key. Never logged or stored. */
class LinkCode(val version: Int, val sid: String, val key: ByteArray) {
    override fun toString() = "LinkCode(v=$version, sid=$sid)"   // never the key

    sealed interface Parsed {
        data class Ok(val code: LinkCode) : Parsed
        /** A HolySteps link code, but from a newer protocol than this app knows. */
        data object TooNew : Parsed
        /** Not a link code at all, or a damaged one. */
        data object Invalid : Parsed
    }

    companion object {
        const val VERSION = 1
        private val SID = Regex("^[A-Za-z0-9_-]{22}$")

        /** True for the two addresses a link code can arrive in (the scheme, host and path only; the code is in the fragment). */
        fun isLinkAddress(scheme: String?, host: String?, path: String?): Boolean =
            (scheme.equals("https", ignoreCase = true) && host.equals(InviteLinks.HOST, ignoreCase = true) && (path == "/link" || path == "/link/")) ||
                (scheme.equals("holysteps", ignoreCase = true) && host.equals("link", ignoreCase = true) && (path.isNullOrEmpty() || path == "/"))

        /** The phone's relay token for a QR-keyed session: base64url(HMAC-SHA256(k, "hs-link-phone-v2")), no padding. */
        fun phoneToken(key: ByteArray): String {
            val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(key, "HmacSHA256")) }
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal("hs-link-phone-v2".toByteArray(Charsets.US_ASCII)))
        }

        /** Reads `https://holysteps.org/link#v=1&s=<sid>&k=<key>` or `holysteps://link#…` (what the QR code holds). */
        fun parse(text: String): Parsed {
            val t = text.trim()
            if (t.length > 512) return Parsed.Invalid
            val hash = t.indexOf('#')
            if (hash < 0) return Parsed.Invalid
            val base = t.substring(0, hash)
            val m = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://([^/?#]*)([^?#]*)(\\?[^#]*)?$").matchEntire(base) ?: return Parsed.Invalid
            if (!isLinkAddress(m.groupValues[1], m.groupValues[2], m.groupValues[3])) return Parsed.Invalid
            return parseFragment(t.substring(hash + 1))
        }

        /** The part after "#": `v=1&s=<sid>&k=<base64url key>`, in any order. */
        fun parseFragment(fragment: String?): Parsed {
            if (fragment.isNullOrBlank() || fragment.length > 400) return Parsed.Invalid
            val fields = HashMap<String, String>()
            for (part in fragment.split('&')) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val name = part.substring(0, eq)
                if (name in fields) return Parsed.Invalid           // a repeated field is never ours
                fields[name] = part.substring(eq + 1)
            }
            val v = fields["v"]?.toIntOrNull() ?: return Parsed.Invalid
            if (v > VERSION) return Parsed.TooNew
            if (v != VERSION) return Parsed.Invalid
            val sid = fields["s"]?.takeIf { SID.matches(it) } ?: return Parsed.Invalid
            val key = fields["k"]?.let { LinkBase64.decodeUrl(it) }?.takeIf { it.size == 32 } ?: return Parsed.Invalid
            return Parsed.Ok(LinkCode(v, sid, key))
        }
    }
}

/**
 * The sealed envelope: `box = base64url( iv(12) || AES-256-GCM(K, iv, utf8(JSON)) )` with the 16-byte tag at the end
 * (Java and WebCrypto both append it), AAD = utf8("hs-link-v1|<sid>|<from>"). base64url without padding.
 */
object LinkBox {
    const val PHONE = "phone"
    const val WEB = "web"
    private const val IV = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    fun aad(sid: String, from: String): ByteArray = "hs-link-v1|$sid|$from".toByteArray(Charsets.UTF_8)

    fun seal(key: ByteArray, sid: String, from: String, message: JSONObject, iv: ByteArray = ByteArray(IV).also { random.nextBytes(it) }): String {
        require(key.size == 32 && iv.size == IV)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        c.updateAAD(aad(sid, from))
        val ct = c.doFinal(message.toString().toByteArray(Charsets.UTF_8))
        return LinkBase64.encodeUrl(iv + ct)
    }

    /** The message inside [box], or null if it wasn't sealed with this key for this session and sender. */
    fun open(key: ByteArray, sid: String, from: String, box: String): JSONObject? = runCatching {
        val raw = LinkBase64.decodeUrl(box) ?: return null
        if (raw.size < IV + 16) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, raw, 0, IV))
        c.updateAAD(aad(sid, from))
        JSONObject(String(c.doFinal(raw, IV, raw.size - IV), Charsets.UTF_8)).takeIf { it.optString("t").isNotEmpty() }
    }.getOrNull()
}

/**
 * The backup as it crosses the data channel: gzip of the backup JSON's UTF-8 bytes. `bytes` and `sha256` describe
 * those gzip bytes (exactly what the chunks decode to, joined in order). Each chunk carries [RAW_CHUNK] bytes at most,
 * which is 12,288 characters of base64 (12 KB), so a whole frame stays well under the 16 KB limit.
 */
object LinkPayload {
    const val LABEL = "hs-link"
    const val RAW_CHUNK = 9 * 1024
    const val MAX_FRAME = 16 * 1024
    /** The web acks every 32 chunks; the phone stops sending while more than this many are unacknowledged. */
    const val MAX_UNACKED = 64

    fun format(backupVersion: Int) = "android-backup-v$backupVersion"

    /**
     * The backup without what the browser doesn't need and shouldn't hold: recorded walk routes (`walks`), the steps
     * signature (`stepsSig`) and the partner-coaching pairing secrets (`shared[pairKeysFile]`). Everything else, Freedom
     * included only when the person opted it into backups, goes as the backup has it. [snapshot] isn't changed.
     */
    fun forComputer(snapshot: JSONObject, vararg leftOutFiles: String): JSONObject {
        val out = JSONObject(snapshot.toString())
        out.optJSONObject("shared")?.remove(VisionBook.FILE)
        out.remove("walks"); out.remove("stepsSig")
        // The pairing secrets and My Faith Family (its tokens and slot secret) never go to a computer.
        leftOutFiles.forEach { out.optJSONObject("shared")?.remove(it) }
        return out
    }

    /** Teen Mode's own cycle file (TeenLocal: period starts, symptoms, the hormonal flag, "not yet"). */
    const val TEEN_CYCLE_FILE = "teen_local"

    /**
     * Teen Mode (TEEN-CONTRACT §3.2, owner decision Dec 10): a teen's cycle data never leaves the phone, not even to
     * their own computer. Takes out the cycle keys of the main store, every cycle file, Teen Mode's own cycle file and
     * the sealed cycle section; the rest of the Link payload is unchanged.
     */
    fun withoutTeenCycle(payload: JSONObject): JSONObject {
        val out = JSONObject(payload.toString())
        out.optJSONObject("main")?.let { m -> Backup.CYCLE_MAIN_KEYS.forEach { m.remove(it) } }
        out.optJSONObject("shared")?.let { sh -> (Backup.CYCLE_FILES + TEEN_CYCLE_FILE).forEach { sh.remove(it) } }
        out.remove("cycleSealed"); out.remove("cycleTag"); out.remove("cycleLeftOut")
        return out
    }

    fun gzip(data: ByteArray): ByteArray = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(data) } }.toByteArray()

    fun sha256Hex(data: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    fun chunkCount(size: Int): Int = if (size == 0) 0 else (size + RAW_CHUNK - 1) / RAW_CHUNK

    fun meta(format: String, payload: ByteArray, sentAt: Long): JSONObject = JSONObject()
        .put("t", "meta").put("format", format).put("bytes", payload.size).put("chunks", chunkCount(payload.size))
        .put("sha256", sha256Hex(payload)).put("sentAt", sentAt)

    fun chunk(payload: ByteArray, i: Int): JSONObject {
        val from = i * RAW_CHUNK
        require(i >= 0 && from < payload.size)
        val part = payload.copyOfRange(from, minOf(payload.size, from + RAW_CHUNK))
        return JSONObject().put("t", "chunk").put("i", i).put("d", LinkBase64.encode(part))
    }

    fun done(): JSONObject = JSONObject().put("t", "done")

    /** Whether chunk [next] may go out now, given the last chunk index the web acknowledged (-1 for none yet). */
    fun maySend(next: Int, lastAck: Int): Boolean = next - (lastAck + 1) < MAX_UNACKED
}

/** base64 without android.util (which isn't there in unit tests) and without java.util.Base64 (Android 8+ only). */
object LinkBase64 {
    private const val STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /** Standard base64 with padding (the data channel's chunks). */
    fun encode(b: ByteArray): String = enc(b, STD, pad = true)
    /** base64url without padding (boxes, keys, session ids). */
    fun encodeUrl(b: ByteArray): String = enc(b, URL, pad = false)

    private fun enc(b: ByteArray, alphabet: String, pad: Boolean): String {
        val sb = StringBuilder((b.size + 2) / 3 * 4)
        var i = 0
        while (i + 3 <= b.size) {
            val n = (b[i].toInt() and 0xff shl 16) or (b[i + 1].toInt() and 0xff shl 8) or (b[i + 2].toInt() and 0xff)
            sb.append(alphabet[n ushr 18 and 63]).append(alphabet[n ushr 12 and 63]).append(alphabet[n ushr 6 and 63]).append(alphabet[n and 63])
            i += 3
        }
        when (b.size - i) {
            1 -> { val n = b[i].toInt() and 0xff shl 16; sb.append(alphabet[n ushr 18 and 63]).append(alphabet[n ushr 12 and 63]); if (pad) sb.append("==") }
            2 -> { val n = (b[i].toInt() and 0xff shl 16) or (b[i + 1].toInt() and 0xff shl 8)
                sb.append(alphabet[n ushr 18 and 63]).append(alphabet[n ushr 12 and 63]).append(alphabet[n ushr 6 and 63]); if (pad) sb.append('=') }
        }
        return sb.toString()
    }

    /** Decodes base64url, with or without padding. Null when it isn't valid base64url. */
    fun decodeUrl(s: String): ByteArray? = dec(s, URL)
    /** Decodes standard base64, with or without padding. */
    fun decode(s: String): ByteArray? = dec(s, STD)

    private fun dec(input: String, alphabet: String): ByteArray? {
        val s = input.trimEnd('=')
        if (s.length % 4 == 1) return null
        val out = ByteArray(s.length * 3 / 4)
        var buf = 0; var bits = 0; var o = 0
        for (ch in s) {
            val v = alphabet.indexOf(ch)
            if (v < 0) return null
            buf = (buf shl 6) or v; bits += 6
            if (bits >= 8) { bits -= 8; out[o++] = (buf shr bits and 0xff).toByte() }
        }
        return if (o == out.size) out else out.copyOf(o)
    }
}
