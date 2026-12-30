package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.net.*
import java.security.SecureRandom

internal object PhoneMove {
    const val LIMIT = 8 * 1024 * 1024
    fun owner(c: Context): String {
        val user = requireNotNull(FirebaseGate.auth(c)?.currentUser)
        val code = requireNotNull(Backup.recoveryCode(c))
        require(!user.isAnonymous && Account.status.value.signedIn && Account.ownsCode(c,code) && !TeenMode.isTeen)
        return "move1|${user.uid}|${AccountRules.codeFingerprint(code)}"
    }
    fun address(ip:String):InetAddress {
        val octets=ip.split('.')
        require(octets.size==4 && octets.all { it.toIntOrNull() in 0..255 && it.toInt().toString()==it })
        return InetAddress.getByAddress(octets.map { it.toInt().toByte() }.toByteArray()).also { require(it.isSiteLocalAddress) }
    }
    fun parse(q:String):Triple<InetAddress,Int,ByteArray> {
        require(q.length<128)
        val f=q.split('|')
        require(f.size==4 && f[0]=="HS-MOVE1" && f[2].toInt() in 1024..65535)
        val k=requireNotNull(LinkBase64.decodeUrl(f[3]))
        require(k.size==32 && LinkBase64.encodeUrl(k)==f[3])
        return Triple(address(f[1]),f[2].toInt(),k)
    }
    fun wifi()=NetworkInterface.getNetworkInterfaces().toList().filter { it.name.startsWith("wlan") }
        .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().first { it.isSiteLocalAddress }
    private fun Socket.readBox(limit:Int):String {
        soTimeout=30000
        val input=DataInputStream(getInputStream())
        val size=input.readInt()
        require(size in 40..limit)
        return String(ByteArray(size).also { input.readFully(it) },Charsets.US_ASCII)
    }
    private fun Socket.writeBox(value:String) {
        require(value.length<=LIMIT)
        DataOutputStream(getOutputStream()).apply { writeInt(value.length);write(value.toByteArray(Charsets.US_ASCII));flush() }
    }
    class Session:Closeable {
        private val sockets=mutableListOf<Closeable>()
        private var closed=false
        @Synchronized private fun <T:Closeable> track(s:T):T {
            if(closed){s.close();error("Closed")}
            sockets.add(s)
            return s
        }
        @Synchronized override fun close(){closed=true;sockets.forEach { runCatching { it.close() } }}
        suspend fun send(c:Context,id:String,display:(String)->Unit) {
            val ip=wifi()
            val server=track(ServerSocket(0,1,ip))
            val key=ByteArray(32).also { SecureRandom().nextBytes(it) }
            display("HS-MOVE1|${ip.hostAddress}|${server.localPort}|${LinkBase64.encodeUrl(key)}")
            val socket=track(server.accept())
            server.close()
            require(socket.inetAddress.isSiteLocalAddress)
            deliver(socket,key,id) {
                require(owner(c)==id)
                export(c).also { require(owner(c)==id) }
            }
        }
        internal suspend fun deliver(socket:Socket,key:ByteArray,id:String,records:suspend ()->JSONObject) {
            require(LinkBox.open(key,id,"web",socket.readBox(512))?.optString("t")=="receive")
            val model=records()
            socket.writeBox(LinkBox.seal(key,id,"phone",model))
            require(LinkBox.open(key,id,"web",socket.readBox(512))?.optString("t")=="received")
        }
        fun receive(q:String,id:String):JSONObject {
            val (ip,port,key)=parse(q)
            val s=track(Socket())
            s.bind(InetSocketAddress(wifi(),0))
            s.connect(InetSocketAddress(ip,port),10000)
            val records=fetch(s,key,id)
            // A fast close can reset the connection before the old phone reads "received".
            // Finish the write half and let the sender close first. Older peers may not close
            // promptly, so never discard already verified records on an EOF timeout/reset.
            runCatching {
                s.shutdownOutput()
                s.soTimeout=2500
                s.getInputStream().read()
            }
            return records
        }
        internal fun fetch(s:Socket,key:ByteArray,id:String):JSONObject {
            s.writeBox(LinkBox.seal(key,id,"web",JSONObject().put("t","receive")))
            val model=requireNotNull(LinkBox.open(key,id,"phone",s.readBox(LIMIT)))
            require(model.getString("t")=="records")
            model.getJSONArray("journal")
            model.getJSONArray("prayers")
            model.getJSONArray("readDays")
            VisionBook.decode(model.getJSONObject("vision").toString())
            s.writeBox(LinkBox.seal(key,id,"web",JSONObject().put("t","received")))
            return model
        }
    }
    private fun rows(raw:String?,map:(JSONObject)->JSONObject):JSONArray {
        val src=JSONArray(raw.orEmpty().ifBlank { "[]" })
        return JSONArray().apply { for(i in 0 until src.length()) put(map(src.getJSONObject(i))) }
    }
    suspend fun export(c:Context):JSONObject {
        val p=c.applicationContext.holyDataStore.data.first()
        val book=c.sealedPrefs(VisionBook.FILE).getString("board",null)?.let { VisionBook.decode(it) } ?: VisionBook()
        return JSONObject().put("vision",JSONObject(book.encode())).put("t","records").put("name",p[PrefKeys.USER_NAME].orEmpty())
            .put("gender",p[PrefKeys.USER_GENDER]?.lowercase().orEmpty())
            .put("stepGoal",p[PrefKeys.STEP_GOAL]?:0).put("readDays",JSONArray(p[PrefKeys.VISION_READ_DAYS].orEmpty().toList()))
            .put("prayers",rows(p[PrefKeys.PRAYER_REQUESTS]) { r ->
                JSONObject().put("id",r.optString("id")).put("text",r.getString("t")).put("forWhom",r.optString("w"))
                    .put("created",r.optLong("c")).put("answered",r.optLong("a")>0).put("answeredAt",r.optLong("a"))
                    .put("testimony",r.optString("ty")).put("lastPrayedDay",r.optString("ld")).put("bed",r.optInt("b"))
                    .put("timesPrayed",r.optInt("n")).put("daysPrayed",r.optInt("d"))
            }).put("journal",rows(p[PrefKeys.JOURNAL_ENTRIES]) { r ->
                JSONObject().put("id",r.optString("id")).put("text",r.getString("text")).put("reflection",r.optString("ai")).put("at",r.getLong("ts"))
            })
    }
    // Match by record, never by text alone. A daily journal can legitimately repeat.
    fun append(raw:String?, incoming:JSONArray, prayer:Boolean):String {
        val result=JSONArray(raw.orEmpty().ifBlank { "[]" })
        val ids=mutableSetOf<String>()
        val seen=mutableSetOf<Pair<Long,String>>()
        fun remember(row:JSONObject):Boolean {
            val id=row.getString("id").lowercase()
            val pair=if(prayer) row.getLong("c") to row.getString("t") else row.getLong("ts") to row.getString("text")
            return ids.add(id) && seen.add(pair)
        }
        for(i in 0 until result.length()) remember(result.getJSONObject(i))
        for(i in 0 until incoming.length()) {
            val r=incoming.getJSONObject(i)
            val item=JSONObject().put("id",r.getString("id"))
            if(prayer) {
                item.put("t",r.getString("text")).put("c",r.getLong("created")).put("w",r.optString("forWhom"))
                    .put("a",if(r.optBoolean("answered")) r.getLong("answeredAt") else 0L)
                    .put("n",r.optInt("timesPrayed")).put("d",r.optInt("daysPrayed"))
                    .put("ty",r.optString("testimony")).put("ld",r.optString("lastPrayedDay")).put("b",r.optInt("bed"))
            } else {
                val at=r.getLong("at")
                val day=java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                item.put("text",r.getString("text")).put("ts",at).put("ai",r.optString("reflection")).put("dk",day.toString())
            }
            if(remember(item)) result.put(item)
        }
        return result.toString()
    }
    fun combine(local:VisionBook, incoming:VisionBook):VisionBook {
        val ids=local.goals.map { it.id.lowercase() }.toMutableSet()
        return VisionBook(local.goals+incoming.goals.filter { ids.add(it.id.lowercase()) },incoming.reflections+local.reflections)
    }
    suspend fun merge(c:Context,id:String,m:JSONObject) {
        require(owner(c)==id)
        val prefs=c.sealedPrefs(VisionBook.FILE)
        val before=prefs.getString("board",null)
        val current=before?.let { VisionBook.decode(it) } ?: VisionBook()
        val combined=combine(current,VisionBook.decode(m.getJSONObject("vision").toString()))
        val encoded=combined.encode()
        require(encoded.toByteArray().size<=6000000)
        c.applicationContext.holyDataStore.edit { p ->
            require(owner(c)==id)
            if(p[PrefKeys.USER_NAME].isNullOrBlank()) p[PrefKeys.USER_NAME]=m.optString("name").take(80)
            if(p[PrefKeys.USER_GENDER] !in listOf("MALE","FEMALE") && m.optString("gender") in listOf("male","female"))
                p[PrefKeys.USER_GENDER]=m.getString("gender").uppercase()
            if(p[PrefKeys.STEP_GOAL]==null && m.optInt("stepGoal") in 1000..30000) p[PrefKeys.STEP_GOAL]=m.getInt("stepGoal")
            p[PrefKeys.PRAYER_REQUESTS]=append(p[PrefKeys.PRAYER_REQUESTS],m.getJSONArray("prayers"),true)
            require(JSONArray(p[PrefKeys.PRAYER_REQUESTS]).length()<=200)
            p[PrefKeys.JOURNAL_ENTRIES]=append(p[PrefKeys.JOURNAL_ENTRIES],m.getJSONArray("journal"),false)
            val days=m.getJSONArray("readDays")
            p[PrefKeys.VISION_READ_DAYS]=p[PrefKeys.VISION_READ_DAYS].orEmpty()+(0 until days.length()).map { java.time.LocalDate.parse(days.getString(it)).toString() }
            require(owner(c)==id)
        }
        if(current!=combined) {
            require(owner(c)==id && prefs.getString("board",null)==before)
            check(prefs.edit().putString("board",encoded).commit())
        }
    }
}
