package com.holysteps.app.blocker

// ═══════════════════════════════════════════════════════════════════════════════
// The few bytes of DNS and IP the site filter needs, as plain functions on byte arrays so they can be tested
// without a phone. Everything is bounds-checked: anything malformed is ignored, never trusted or crashed on.
// ═══════════════════════════════════════════════════════════════════════════════

const val TYPE_A = 1
const val TYPE_AAAA = 28
const val TYPE_HTTPS = 65
private const val CLASS_IN = 1

const val RCODE_OK = 0
const val RCODE_SERVFAIL = 2
const val RCODE_NXDOMAIN = 3

class DnsQuestion(val id: Int, val flags: Int, val name: String, val type: Int, val klass: Int, val questionEnd: Int)

private fun u16(b: ByteArray, i: Int): Int = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)
private fun u32(b: ByteArray, i: Int): Long = (u16(b, i).toLong() shl 16) or u16(b, i + 2).toLong()
private fun put16(b: ByteArray, i: Int, v: Int) { b[i] = (v shr 8).toByte(); b[i + 1] = v.toByte() }
private fun put32(b: ByteArray, i: Int, v: Long) { put16(b, i, (v shr 16).toInt() and 0xFFFF); put16(b, i + 2, v.toInt() and 0xFFFF) }

/** A standard query with exactly one question and a plain (uncompressed) name, or null. [len] is the number of valid bytes. */
fun parseDnsQuestion(b: ByteArray, len: Int = b.size): DnsQuestion? {
    if (len < 12 || len > b.size) return null
    val flags = u16(b, 2)
    if (flags and 0x8000 != 0) return null                // a response, not a query
    if ((flags shr 11) and 0xF != 0) return null          // not a standard query
    if (u16(b, 4) != 1) return null
    var i = 12
    val name = StringBuilder()
    while (true) {
        if (i >= len) return null
        val l = b[i].toInt() and 0xFF
        if (l == 0) { i++; break }
        if (l and 0xC0 != 0 || l > 63) return null        // compression never appears in a real question
        if (i + 1 + l > len) return null
        if (name.isNotEmpty()) name.append('.')
        for (k in 1..l) {
            val c = b[i + k].toInt() and 0xFF
            if (c < 0x21 || c > 0x7E) return null
            name.append(if (c in 'A'.code..'Z'.code) (c + 32).toChar() else c.toChar())
        }
        if (name.length > 253) return null
        i += 1 + l
    }
    if (i + 4 > len) return null
    return DnsQuestion(u16(b, 0), flags, name.toString(), u16(b, i), u16(b, i + 2), i + 4)
}

/** A plain recursive query for [name] (labels already valid), used to look up a safe-search host. */
fun buildDnsQuery(id: Int, name: String, type: Int): ByteArray? {
    val labels = name.trim('.').split('.')
    if (labels.any { it.isEmpty() || it.length > 63 } || name.length > 253) return null
    val out = ByteArray(12 + labels.sumOf { 1 + it.length } + 1 + 4)
    put16(out, 0, id); put16(out, 2, 0x0100); put16(out, 4, 1)
    var o = 12
    for (l in labels) { out[o++] = l.length.toByte(); for (c in l) out[o++] = c.code.toByte() }
    out[o++] = 0
    put16(out, o, type); put16(out, o + 2, CLASS_IN)
    return out
}

/** A response to [query] with [rcode] and the given address records (A or AAAA rdata) under the asked-for name. */
fun buildDnsResponse(query: ByteArray, q: DnsQuestion, rcode: Int, addressType: Int = 0, addresses: List<ByteArray> = emptyList(), ttl: Long = 60): ByteArray {
    val qLen = q.questionEnd - 12
    val answerBytes = addresses.sumOf { 12 + it.size }
    val out = ByteArray(12 + qLen + answerBytes)
    put16(out, 0, q.id)
    put16(out, 2, 0x8000 or (q.flags and 0x0100) or 0x0080 or (rcode and 0xF))   // QR, copy RD, RA
    put16(out, 4, 1)
    put16(out, 6, addresses.size)
    System.arraycopy(query, 12, out, 12, qLen)
    var o = 12 + qLen
    for (a in addresses) {
        put16(out, o, 0xC00C); put16(out, o + 2, addressType); put16(out, o + 4, CLASS_IN); put32(out, o + 6, ttl)
        put16(out, o + 10, a.size); System.arraycopy(a, 0, out, o + 12, a.size)
        o += 12 + a.size
    }
    return out
}

class DnsAnswers(val rcode: Int, val truncated: Boolean, val addresses: List<Pair<Int, ByteArray>>)

private fun skipName(b: ByteArray, start: Int, len: Int): Int {
    var i = start
    while (true) {
        if (i >= len) return -1
        val l = b[i].toInt() and 0xFF
        when {
            l == 0 -> return i + 1
            l and 0xC0 == 0xC0 -> return if (i + 2 <= len) i + 2 else -1
            l and 0xC0 != 0 -> return -1
            else -> i += 1 + l
        }
    }
}

/** The rcode and every A/AAAA record in an upstream response (other record types are skipped). Null if malformed. */
fun parseDnsAnswers(b: ByteArray, len: Int = b.size): DnsAnswers? {
    if (len < 12 || len > b.size) return null
    val flags = u16(b, 2)
    if (flags and 0x8000 == 0) return null
    val qd = u16(b, 4)
    val an = u16(b, 6)
    var i = 12
    repeat(qd) {
        i = skipName(b, i, len)
        if (i < 0 || i + 4 > len) return null
        i += 4
    }
    val found = mutableListOf<Pair<Int, ByteArray>>()
    repeat(an) {
        i = skipName(b, i, len)
        if (i < 0 || i + 10 > len) return null
        val type = u16(b, i)
        val rdLen = u16(b, i + 8)
        i += 10
        if (i + rdLen > len) return null
        if ((type == TYPE_A && rdLen == 4) || (type == TYPE_AAAA && rdLen == 16)) found += type to b.copyOfRange(i, i + rdLen)
        i += rdLen
    }
    return DnsAnswers(flags and 0xF, flags and 0x0200 != 0, found)
}

// ── IP packets (the VPN interface carries raw IP) ────────────────────────────

fun checksum16(data: ByteArray, off: Int, len: Int, initial: Long = 0): Int {
    var sum = initial
    var i = off
    val end = off + len
    while (i + 1 < end) { sum += u16(data, i); i += 2 }
    if (i < end) sum += (data[i].toInt() and 0xFF) shl 8
    while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
    return sum.inv().toInt() and 0xFFFF
}

private fun pseudoHeaderSum(src: ByteArray, dst: ByteArray, protocol: Int, length: Int): Long {
    var sum = 0L
    for (i in 0 until 4 step 2) { sum += u16(src, i); sum += u16(dst, i) }
    return sum + protocol + length
}

class UdpDatagram(val src: ByteArray, val dst: ByteArray, val srcPort: Int, val dstPort: Int, val payload: ByteArray)

/** An unfragmented IPv4 UDP packet, or null (anything else is simply not ours to answer). */
fun parseIpv4Udp(p: ByteArray, len: Int): UdpDatagram? {
    if (len < 28 || len > p.size) return null
    if ((p[0].toInt() and 0xF0) != 0x40) return null
    val ihl = (p[0].toInt() and 0x0F) * 4
    if (ihl < 20 || ihl + 8 > len) return null
    if (u16(p, 6) and 0x3FFF != 0) return null            // a fragment
    if ((p[9].toInt() and 0xFF) != 17) return null
    val total = u16(p, 2)
    if (total < ihl + 8 || total > len) return null
    val udpLen = u16(p, ihl + 4)
    if (udpLen < 8 || ihl + udpLen > total) return null
    return UdpDatagram(
        p.copyOfRange(12, 16), p.copyOfRange(16, 20), u16(p, ihl), u16(p, ihl + 2),
        p.copyOfRange(ihl + 8, ihl + udpLen)
    )
}

/** An IPv4 UDP packet from [src]:[srcPort] to [dst]:[dstPort]. */
fun buildIpv4Udp(src: ByteArray, dst: ByteArray, srcPort: Int, dstPort: Int, payload: ByteArray): ByteArray {
    val udpLen = 8 + payload.size
    val total = 20 + udpLen
    val p = ByteArray(total)
    p[0] = 0x45; put16(p, 2, total); put16(p, 6, 0x4000); p[8] = 64; p[9] = 17
    System.arraycopy(src, 0, p, 12, 4); System.arraycopy(dst, 0, p, 16, 4)
    put16(p, 10, checksum16(p, 0, 20))
    put16(p, 20, srcPort); put16(p, 22, dstPort); put16(p, 24, udpLen)
    System.arraycopy(payload, 0, p, 28, payload.size)
    var c = checksum16(p, 20, udpLen, pseudoHeaderSum(src, dst, 17, udpLen))
    if (c == 0) c = 0xFFFF
    put16(p, 26, c)
    return p
}

/** A TCP reset for an incoming IPv4 TCP segment, so a client that tries TCP (or DNS over TLS) to the filter fails at once. */
fun buildTcpReset(p: ByteArray, len: Int): ByteArray? {
    if (len < 40 || len > p.size) return null
    if ((p[0].toInt() and 0xF0) != 0x40) return null
    val ihl = (p[0].toInt() and 0x0F) * 4
    if (ihl < 20 || ihl + 20 > len || (p[9].toInt() and 0xFF) != 6) return null
    val total = u16(p, 2)
    if (total > len || total < ihl + 20) return null
    val tcpOff = ihl
    val dataOffset = ((p[tcpOff + 12].toInt() and 0xF0) shr 4) * 4
    if (dataOffset < 20 || tcpOff + dataOffset > total) return null
    val flags = p[tcpOff + 13].toInt() and 0xFF
    if (flags and 0x04 != 0) return null                   // never answer a reset with a reset
    val seq = u32(p, tcpOff + 4)
    val ack = u32(p, tcpOff + 8)
    val payload = total - tcpOff - dataOffset
    val out = ByteArray(40)
    out[0] = 0x45; put16(out, 2, 40); put16(out, 6, 0x4000); out[8] = 64; out[9] = 6
    System.arraycopy(p, 16, out, 12, 4); System.arraycopy(p, 12, out, 16, 4)       // swap addresses
    put16(out, 10, checksum16(out, 0, 20))
    put16(out, 20, u16(p, tcpOff + 2)); put16(out, 22, u16(p, tcpOff))             // swap ports
    if (flags and 0x10 != 0) {
        put32(out, 24, ack); put32(out, 28, 0); out[33] = 0x04                      // RST, seq = their ack
    } else {
        val advance = payload + (if (flags and 0x02 != 0) 1 else 0) + (if (flags and 0x01 != 0) 1 else 0)
        put32(out, 24, 0); put32(out, 28, (seq + advance) and 0xFFFFFFFFL); out[33] = 0x14   // RST + ACK
    }
    out[32] = 0x50
    val c = checksum16(out, 20, 20, pseudoHeaderSum(out.copyOfRange(12, 16), out.copyOfRange(16, 20), 6, 20))
    put16(out, 36, c)
    return out
}
