package com.holysteps.app.logic

import com.holysteps.app.blocker.*
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteBlockDnsTest {
    private fun query(name: String, type: Int = TYPE_A, id: Int = 0x1234, flags: Int = 0x0100): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(id shr 8); out.write(id and 0xFF); out.write(flags shr 8); out.write(flags and 0xFF)
        out.write(0); out.write(1); repeat(6) { out.write(0) }
        for (l in name.split('.')) { out.write(l.length); out.write(l.toByteArray()) }
        out.write(0); out.write(type shr 8); out.write(type and 0xFF); out.write(0); out.write(1)
        return out.toByteArray()
    }

    @Test fun parsesAQuestionAndLowercasesTheName() {
        val q = parseDnsQuestion(query("WWW.Example.COM"))
        assertNotNull(q)
        assertEquals("www.example.com", q!!.name)
        assertEquals(TYPE_A, q.type)
        assertEquals(0x1234, q.id)
    }

    @Test fun refusesMalformedQuestions() {
        val good = query("example.com")
        assertNull(parseDnsQuestion(good, 11))                                   // shorter than a header
        assertNull(parseDnsQuestion(good, good.size - 3))                        // cut off in the type/class
        val response = good.copyOf().also { it[2] = (it[2].toInt() or 0x80).toByte() }
        assertNull(parseDnsQuestion(response))                                    // a response, not a query
        val pointer = good.copyOf().also { it[12] = 0xC0.toByte() }
        assertNull(parseDnsQuestion(pointer))                                     // compression in a question
        val twoQuestions = good.copyOf().also { it[5] = 2 }
        assertNull(parseDnsQuestion(twoQuestions))
        val update = good.copyOf().also { it[2] = (it[2].toInt() or (5 shl 3)).toByte() }
        assertNull(parseDnsQuestion(update))                                      // not a standard query opcode
        val spaces = query("exa mple.com")
        assertNull(parseDnsQuestion(spaces))                                      // characters a hostname can't hold
    }

    @Test fun anNxdomainAnswerKeepsTheIdAndQuestion() {
        val raw = query("blocked.example", TYPE_AAAA, id = 0xBEEF)
        val q = parseDnsQuestion(raw)!!
        val r = buildDnsResponse(raw, q, RCODE_NXDOMAIN)
        val a = parseDnsAnswers(r)!!
        assertEquals(RCODE_NXDOMAIN, a.rcode)
        assertTrue(a.addresses.isEmpty())
        assertEquals(0xBE, r[0].toInt() and 0xFF); assertEquals(0xEF, r[1].toInt() and 0xFF)
        assertTrue(r[2].toInt() and 0x80 != 0)                                    // marked as a response
        assertEquals(raw.size, r.size)                                            // question echoed, no answers
    }

    @Test fun anAddressAnswerRoundTrips() {
        val raw = query("example.com")
        val q = parseDnsQuestion(raw)!!
        val ip = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)
        val a = parseDnsAnswers(buildDnsResponse(raw, q, RCODE_OK, TYPE_A, listOf(ip)))!!
        assertEquals(RCODE_OK, a.rcode)
        assertEquals(1, a.addresses.size)
        assertEquals(TYPE_A, a.addresses[0].first)
        assertArrayEquals(ip, a.addresses[0].second)
    }

    @Test fun garbageIsNotAnAnswer() {
        assertNull(parseDnsAnswers(ByteArray(5)))
        val raw = query("example.com")
        val q = parseDnsQuestion(raw)!!
        val r = buildDnsResponse(raw, q, RCODE_OK, TYPE_A, listOf(byteArrayOf(1, 2, 3, 4)))
        // Claim two answers when only one is there: must not read past the end.
        r[7] = 2
        val parsed = parseDnsAnswers(r)
        assertTrue(parsed == null || parsed.addresses.size <= 1)
    }

    @Test fun ipv4UdpPacketsRoundTripWithValidChecksums() {
        val src = byteArrayOf(10, 111, 222.toByte(), 1); val dst = byteArrayOf(10, 111, 222.toByte(), 2)
        val payload = query("example.com")
        val p = buildIpv4Udp(src, dst, 53000, 53, payload)
        assertEquals(0, checksum16(p, 0, 20))                                     // the header sums to zero
        val d = parseIpv4Udp(p, p.size)!!
        assertEquals(53000, d.srcPort); assertEquals(53, d.dstPort)
        assertArrayEquals(src, d.src); assertArrayEquals(dst, d.dst)
        assertArrayEquals(payload, d.payload)
    }

    @Test fun nonUdpAndFragmentedPacketsAreIgnored() {
        val src = byteArrayOf(10, 0, 0, 1); val dst = byteArrayOf(10, 0, 0, 2)
        val p = buildIpv4Udp(src, dst, 1000, 53, ByteArray(20))
        assertNull(parseIpv4Udp(p.copyOf().also { it[9] = 6 }, p.size))           // TCP
        assertNull(parseIpv4Udp(p.copyOf().also { it[6] = 0x20 }, p.size))        // more-fragments flag
        assertNull(parseIpv4Udp(p, 10))
        assertNull(parseIpv4Udp(p.copyOf().also { it[0] = 0x60 }, p.size))        // IPv6
    }

    private fun tcpSegment(flags: Int, seq: Long, ack: Long, payload: Int): ByteArray {
        val len = 40 + payload
        val p = ByteArray(len)
        p[0] = 0x45; p[2] = (len shr 8).toByte(); p[3] = len.toByte(); p[8] = 64; p[9] = 6
        byteArrayOf(10, 111, 222.toByte(), 1).copyInto(p, 12); byteArrayOf(10, 111, 222.toByte(), 2).copyInto(p, 16)
        p[20] = 0xC3.toByte(); p[21] = 0x50; p[22] = 0; p[23] = 53                // 50000 -> 53
        for (k in 0..3) { p[24 + k] = (seq shr (24 - 8 * k)).toByte(); p[28 + k] = (ack shr (24 - 8 * k)).toByte() }
        p[32] = 0x50; p[33] = flags.toByte()
        return p
    }

    @Test fun aTcpSynGetsAResetThatAcknowledgesIt() {
        val syn = tcpSegment(0x02, seq = 1000, ack = 0, payload = 0)
        val rst = buildTcpReset(syn, syn.size)!!
        assertEquals(40, rst.size)
        assertEquals(0, checksum16(rst, 0, 20))
        assertEquals(0x14, rst[33].toInt() and 0xFF)                              // RST + ACK
        assertEquals(1001L, ((rst[28].toLong() and 0xFF) shl 24) or ((rst[29].toLong() and 0xFF) shl 16) or ((rst[30].toLong() and 0xFF) shl 8) or (rst[31].toLong() and 0xFF))
        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 2), rst.copyOfRange(12, 16))   // addresses swapped
        assertEquals(53, ((rst[20].toInt() and 0xFF) shl 8) or (rst[21].toInt() and 0xFF)) // ports swapped
    }

    @Test fun buildsALookupQueryThatParsesBack() {
        val q = buildDnsQuery(0xABCD, "forcesafesearch.google.com", TYPE_AAAA)!!
        val parsed = parseDnsQuestion(q)!!
        assertEquals("forcesafesearch.google.com", parsed.name)
        assertEquals(TYPE_AAAA, parsed.type)
        assertEquals(0xABCD, parsed.id)
        assertNull(buildDnsQuery(1, "a..b.com", TYPE_A))
        assertNull(buildDnsQuery(1, "a".repeat(64) + ".com", TYPE_A))
    }

    @Test fun neverResetsAReset() {
        val rst = tcpSegment(0x04, 5, 5, 0)
        assertNull(buildTcpReset(rst, rst.size))
        assertNull(buildTcpReset(ByteArray(20), 20))
    }
}
