package com.holysteps.app.data

import java.math.BigInteger
import java.security.SecureRandom

/**
 * X25519 (RFC 7748), for "Share with support" only. Android has no X25519 KeyAgreement below API 33 (minSdk is 24), and
 * the server's support format (supportReports.ts) is X25519, so this is the RFC's Montgomery ladder over BigInteger.
 * Only ever used with a fresh one-time private key that is thrown away after one report, so timing doesn't matter here.
 * Checked against the RFC 7748 section 6.1 vectors in SubpoenaFreeTest.
 */
object X25519 {
    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24: BigInteger = BigInteger.valueOf(121665)
    private val BASE = ByteArray(32).also { it[0] = 9 }

    /** A new 32-byte private key. */
    fun newPrivate(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

    fun publicKey(priv: ByteArray): ByteArray = scalarMult(priv, BASE)

    /** The shared secret, or null for a public key of small order (all-zero result, RFC 7748 section 6.1). */
    fun shared(priv: ByteArray, pub: ByteArray): ByteArray? {
        if (pub.size != 32) return null
        return scalarMult(priv, pub).takeIf { s -> s.any { it.toInt() != 0 } }
    }

    fun scalarMult(k: ByteArray, u: ByteArray): ByteArray {
        require(k.size == 32 && u.size == 32)
        val kk = k.copyOf()
        kk[0] = (kk[0].toInt() and 248).toByte()
        kk[31] = ((kk[31].toInt() and 127) or 64).toByte()
        val scalar = BigInteger(1, kk.reversedArray())
        val uu = u.copyOf()
        uu[31] = (uu[31].toInt() and 127).toByte()
        val x1 = BigInteger(1, uu.reversedArray()).mod(P)
        var x2 = BigInteger.ONE; var z2 = BigInteger.ZERO
        var x3 = x1; var z3 = BigInteger.ONE
        var swap = false
        for (t in 254 downTo 0) {
            val bit = scalar.testBit(t)
            if (swap != bit) { val a = x2; x2 = x3; x3 = a; val b = z2; z2 = z3; z3 = b }
            swap = bit
            val a = x2.add(z2).mod(P); val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P); val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P); val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P); val cb = c.multiply(b).mod(P)
            val s1 = da.add(cb).mod(P); x3 = s1.multiply(s1).mod(P)
            val s2 = da.subtract(cb).mod(P); z3 = x1.multiply(s2.multiply(s2)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e))).mod(P)
        }
        if (swap) { x2 = x3; z2 = z3 }
        val r = x2.multiply(z2.modPow(P.subtract(BigInteger.valueOf(2)), P)).mod(P)
        val be = r.toByteArray()
        val out = ByteArray(32)
        // Little-endian, 32 bytes (BigInteger gives big-endian, maybe with a leading zero byte).
        for (i in 0 until 32) { val j = be.size - 1 - i; out[i] = if (j >= 0) be[j] else 0 }
        return out
    }
}
