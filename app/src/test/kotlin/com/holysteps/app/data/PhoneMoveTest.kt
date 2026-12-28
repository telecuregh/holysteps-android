package com.holysteps.app.data

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class PhoneMoveTest {
    @Test fun repeatedJournalAndRescan(){
        val incoming=org.json.JSONArray()
        for(day in 1..2) incoming.put(JSONObject().put("id","day-$day").put("at",day*86400000L).put("text","Same words"))
        val first=PhoneMove.append(null,incoming,false)
        assertEquals(2,org.json.JSONArray(first).length())
        assertEquals(first,PhoneMove.append(first,incoming,false))
    }
    @Test fun privateQrOnly(){
        val suffix="|54545|"+LinkBase64.encodeUrl(ByteArray(32))
        assertEquals(54545,PhoneMove.parse("HS-MOVE1|192.168.2.4"+suffix).second)
        for(ip in listOf("localhost","127.0.0.1","8.8.8.8","169.254.1.1","10.2.999.1","10.1.1"))
            assertTrue(runCatching { PhoneMove.parse("HS-MOVE1|"+ip+suffix) }.isFailure)
    }
    @Test fun accountBound(){
        val k=ByteArray(32)
        val box=LinkBox.seal(k,"move1|a|fp","web",JSONObject().put("t","receive"),ByteArray(12))
        assertEquals("AAAAAAAAAAAAAAAAtYU0H3dCGQtkK6yl39HgCJvoet5xT4NMHnLQtm3ueA",box)
        assertNull(LinkBox.open(k,"move1|b|fp","web",box))
        assertNull(LinkBox.open(k,"move1|a|fp","phone",box))
        assertEquals("receive",LinkBox.open(k,"move1|a|fp","web",box)?.getString("t"))
    }
}
