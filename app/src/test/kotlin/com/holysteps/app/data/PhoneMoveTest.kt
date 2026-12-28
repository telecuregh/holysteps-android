package com.holysteps.app.data

import org.junit.Assert.*
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.net.InetAddress
import kotlinx.coroutines.*
import org.json.JSONObject

class PhoneMoveTest {
    @Test fun profileArt(){
        val base=AppState()
        fun image(g:UserGender)=com.holysteps.app.ui.screens.fitnessArt(base.copy(user=base.user.copy(gender=g)))
        assertEquals(com.holysteps.app.R.drawable.prem_strength,image(UserGender.MALE))
        assertEquals(com.holysteps.app.R.drawable.prem_bloom,image(UserGender.FEMALE))
        assertEquals(com.holysteps.app.R.drawable.profile_bg_meadow,image(UserGender.UNSET))
    }
    @Test fun localTransfer() = runBlocking {
        val session=PhoneMove.Session()
        val key=ByteArray(32)
        val id="move1|a|fp"
        val local=InetAddress.getLoopbackAddress()
        for(mode in listOf("success","wrongAccount","interrupted","oversize")) {
            var exported=false
            ServerSocket(0,1,local).use { server ->
                server.soTimeout=5000
                val sender=async(Dispatchers.IO) {
                    runCatching {
                        server.accept().use { s ->
                            session.deliver(s,key,id) {
                                exported=true
                                JSONObject().put("t","records").put("vision",JSONObject(VisionBook().encode()))
                                    .put("prayers",org.json.JSONArray()).put("journal",org.json.JSONArray())
                                    .put("readDays",org.json.JSONArray()).put("name","Sam".repeat(30000))
                            }
                        }
                    }
                }
                Socket(local,server.localPort).use { s ->
                    when(mode) {
                        "wrongAccount" -> assertTrue(runCatching { session.fetch(s,key,"move1|b|fp") }.isFailure)
                        "interrupted" -> s.getOutputStream().write(byteArrayOf(0,0,1))
                        "oversize" -> java.io.DataOutputStream(s.getOutputStream()).writeInt(Int.MAX_VALUE)
                        else -> assertEquals(90000,session.fetch(s,key,id).getString("name").length)
                    }
                }
                assertEquals(mode=="success",sender.await().isSuccess)
                assertEquals(mode=="success",exported)
            }
        }
    }
    @Test fun boardKeepsLocalAndAddsOnce(){
        val goal=VisionGoal(2027,title="Learn",photo="AQID",guideChecks=setOf("Read"))
        val remote=VisionBook.decode(VisionBook(listOf(goal),mapOf(2027 to "Progress")).encode())
        val local=VisionBook(reflections=mapOf(2027 to "Keep"))
        val result=PhoneMove.combine(local,remote)
        assertEquals("Keep",result.reflections[2027])
        assertEquals(listOf(goal),result.goals)
        assertEquals(result,PhoneMove.combine(result,remote))
    }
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
