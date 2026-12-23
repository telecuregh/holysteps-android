package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Send only allowlisted usage counters after an adult opts in. No free text or wellness entries. */
object AccountActivityCounts {
    private val worker=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private fun prefs(c:Context)=c.sealedPrefs("aggregate_choice_v2")
    private fun random()=ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    // The only value outside the account store is an installation nonce. Never copied to another phone.
    @Synchronized private fun installation(c:Context):String {
        val file=java.io.File(c.noBackupFilesDir,"coverage-install.v2")
        return runCatching {
            if(file.isFile)SealedFiles.read(file).decodeToString().takeIf { it.matches(Regex("[0-9a-f]{32}")) }?.let{return it}
            random().also { SealedFiles.write(file,it.encodeToByteArray()) }
        }.getOrElse { random() }
    }
    private fun eligible()=TeenMode.band.value==AgeBand.ADULT && !KidsMode.active
    fun answered(c:Context)=prefs(c).contains("yes")
    fun active(c:Context)=eligible() && prefs(c).getBoolean("yes",false)
    const val notice="May HolySteps count which features you use, including Bible reading, and approximate country? We link a random installation code to your signed-in account for 30 days to avoid counting you twice. Reports show totals only. No journal text, prayers, cycle or pregnancy details. Optional. Change this in Privacy."
    fun end() {}
    fun choose(c:Context,on:Boolean){
        if(!eligible())return
        LinkedUsage.forget(c)
        val app=c.applicationContext
        val p=prefs(app)
        p.edit().putBoolean("yes",on).putString("device",installation(app)).remove("sent").apply()
        foreground(app)
    }
    private suspend fun send(c:Context,b:JSONObject,uid:String?):Boolean {
        val user=FirebaseGate.currentUser(c)
        val token=if(uid!=null){
            if(user==null||user.uid!=uid||user.isAnonymous)return false
            user.getIdToken(false).await()?.token?:return false
        }else null
        if(!eligible() || (uid!=null && (!active(c)||uid!=FirebaseGate.currentUser(c)?.uid)))return false
        val conn=URL("https://holysteps.org/holysteps/api/account/coverage").openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects=false;conn.connectTimeout=8000;conn.readTimeout=8000
            conn.requestMethod="POST";conn.doOutput=true
            if(token!=null)conn.setRequestProperty("Authorization","Bearer $token")
            conn.setRequestProperty("Content-Type","application/json")
            conn.outputStream.use{it.write(b.toString().toByteArray())}
            return conn.responseCode==200
        }finally{conn.disconnect()}
    }
    private val mutex=kotlinx.coroutines.sync.Mutex()
    fun foreground(c:Context){if(eligible()&&answered(c))submit(c,"")}
    private fun submit(c:Context,f:String){
        val app=c.applicationContext
        val uid=FirebaseGate.currentUser(app)?.takeUnless { it.isAnonymous }?.uid
        worker.launch {
            mutex.lock()
            try{runCatching{
                val p=prefs(app)
                val id=p.getString("device",null)?:return@runCatching
                val yes=active(app)
                if(!yes && p.contains("sent"))return@runCatching
                val b=JSONObject().put("device",id).put("notice","aggregate-v2").put("adult",true)
                if(p.getString("sent",null)!=todayString()){
                    if(!send(app,b.put("action",if(yes)"yes" else "no"),null))return@runCatching
                    if(active(app)!=yes)return@runCatching
                    p.edit().putString("sent",todayString()).apply()
                }
                if(yes&&uid!=null)send(app,b.put("action","count").put("feature",f).put("receipt",random()),uid)
            }}finally{mutex.unlock()}
        }
    }
    fun report(c:Context,f:String){
        if(active(c) && !UsageEvents.isFlag("open",f) && !Regex("journal|pregnan|cycle|baby|partner|period|kids|teen|prayer|fasting|chat|safety|mind|sleep|freedom|wellness|headache|skin|men_|blood|family|wtools|^bp$|^men$|checkin|mood").containsMatchIn(f))submit(c,f)
    }
}
