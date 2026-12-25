package com.holysteps.app.data

import android.content.Context
import android.graphics.*
import android.text.*
import android.widget.RemoteViews
import android.util.Base64
import com.holysteps.app.R
import java.util.Calendar
import androidx.work.*
import kotlinx.coroutines.flow.first

data class FaithArt(val topic:String="All", val kind:String="Verse", val style:String="Dusk",
    val clock:Boolean=false, val active:Boolean=false, val often:Boolean=true, val photo:String="",
    val saved:Set<String> = emptySet(), val times:Set<String> = emptySet()) {
    companion object {
        val styles = listOf("Dusk","Forest","Ocean","Plum","Daylight","Glow")
        val kinds = listOf("Verse","Prayer","Affirmation","Meaning","Devotion")
        val topics = listOf("All","Peace","Trust","Hope","Courage","Gratitude","Self-worth","Grief","Wisdom","Rest","Strength","Favorites")
        fun owner(c:Context) = FirebaseGate.currentUser(c)?.uid
        fun read(c:Context) = with(c.sealedPrefs("hs_faith_art")) {
            if (owner(c)==null || getString("owner",null)!=owner(c)) FaithArt()
            else FaithArt(getString("topic",null)?:"All",getString("kind",null)?:"Verse",
                getString("style",null)?:"Dusk",getBoolean("clock",false),getBoolean("active",false),
                getBoolean("often",true), getString("photo",null)?:"",
                getStringSet("saved",null).orEmpty(),getStringSet("times",null).orEmpty())
        }
        fun allowed(c:Context) = !KidsMode.active && !TeenMode.isTeen && !EntitlementGate.closed &&
            LocalAccount.read(c).end(Plan.FAITH)>PlanClock.now()
    }
    fun write(c:Context) {
        val user = owner(c) ?: return
        c.sealedPrefs("hs_faith_art").edit().putString("owner",user).putString("topic",topic)
            .putString("kind",kind).putString("style",style).putBoolean("clock",clock)
            .putBoolean("active",active).putBoolean("often",often).putString("photo",photo)
            .putStringSet("saved",saved).putStringSet("times",times).apply()
    }
    fun pool() = FaithLibrary.cards.filter { topic=="All" || it[3]==topic || (topic=="Favorites" && it[0] in saved) }
    fun current(slot:DaySlot,day:Int):List<String> {
        val options = pool().ifEmpty { FaithLibrary.cards }
        return options[((if(often) day*3+slot.ordinal else day)%options.size+options.size)%options.size]
    }
    fun message(card:List<String>, spanish:Boolean=false) = card[when(kind){
        "Meaning"->4; "Devotion"->5; "Prayer"->6; "Affirmation"->7; else->if(spanish) 2 else 1
    }]
    fun art(card:List<String>, side:Int, spanish:Boolean=false, backgroundOnly:Boolean=false):Bitmap {
        val b=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(b)
        canvas.scale(side/1000f,side/1000f)
        val palette=when(if(style=="Daylight") styles[DaySlot.at(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)).ordinal] else style){
            "Ocean"->0xff174868 to 0xff062037
            "Forest"->0xff276658 to 0xff102828
            "Plum"->0xff743876 to 0xff241631
            else->0xff99513d to 0xff251936
        }
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader=LinearGradient(0f,0f,350f,1000f,palette.first.toInt(),palette.second.toInt(),Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader=null
        if(photo.isNotEmpty()){
            val bytes=Base64.decode(photo,Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.let {
                val n=minOf(it.width,it.height)/2
                canvas.drawBitmap(it,Rect(it.width/2-n,it.height/2-n,it.width/2+n,it.height/2+n),Rect(0,0,1000,1000),paint)
                canvas.drawColor(0x99000000.toInt())
            }
        } else {
            paint.color=if(style=="Glow") 0x77ffdc99 else 0x40ffdc99
            canvas.drawCircle(790f,125f,84f,paint)
            paint.color=0x30000000
            canvas.drawPath(Path().apply { moveTo(0f,950f);lineTo(350f,760f);lineTo(670f,910f);lineTo(1000f,700f);lineTo(1000f,1000f);lineTo(0f,1000f);close() },paint)
        }
        if(backgroundOnly) return b
        paint.textAlign=Paint.Align.CENTER
        paint.textSize=42f
        paint.color=0xffffdfac.toInt()
        canvas.drawText(kind.uppercase(),500f,210f,paint)
        canvas.drawText(card[0],500f,844f,paint)
        val t=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.WHITE;typeface=Typeface.SERIF;textSize=84f }
        val msg=message(card,spanish)
        fun layout()=StaticLayout.Builder.obtain(msg,0,msg.length,t,860).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        var lines=layout()
        while(lines.height>535 && t.textSize>36){ t.textSize-=3;lines=layout() }
        canvas.translate(70f,500f-lines.height/2f)
        lines.draw(canvas)
        return b
    }
    fun views(c:Context,card:List<String>)=RemoteViews(c.packageName,R.layout.widget_faith_art).apply {
        setImageViewBitmap(R.id.faith_art,art(card,420,backgroundOnly=true))
        setTextViewText(R.id.faith_message,message(card,com.holysteps.app.i18n.I18n.language.startsWith("es")))
        setTextViewText(R.id.faith_reference,if(kind=="Verse") card[0] else kind+" · "+card[0])
        setViewVisibility(R.id.faith_glow,if(style=="Glow" && photo.isEmpty()) 0 else 8)
        setViewVisibility(R.id.faith_clock,if(clock) 0 else 8)
    }
    fun reminders(c:Context){
        val wm=WorkManager.getInstance(c)
        wm.cancelAllWorkByTag("faith-art")
        times.forEach { time ->
            val now=System.currentTimeMillis()
            val date=Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY,time.substringBefore(":").toInt());set(Calendar.MINUTE,time.substringAfter(":").toInt())
                set(Calendar.SECOND,0)
                if(timeInMillis<=now) add(Calendar.DATE,1)
            }
            val units=java.util.concurrent.TimeUnit.MILLISECONDS
            wm.enqueue(PeriodicWorkRequestBuilder<FaithArtReminder>(24,java.util.concurrent.TimeUnit.HOURS)
                .setInitialDelay(date.timeInMillis-now,units).addTag("faith-art")
                .setInputData(workDataOf("time" to time,"owner" to owner(c))).build())
        }
    }
}

class FaithArtReminder(c:Context,p:WorkerParameters):CoroutineWorker(c,p){
    override suspend fun doWork():Result {
        val c=applicationContext
        TeenMode.init(c)
        val art=FaithArt.read(c)
        val time=inputData.getString("time") ?: return Result.success()
        if(time !in art.times || inputData.getString("owner")!=FaithArt.owner(c) || !FaithArt.allowed(c) ||
            !c.holyDataStore.data.first().contentMode().isFaith) return Result.success()
        val (slot,day)=ScriptureWidget.slotNow(System.currentTimeMillis())
        val card=art.current(slot,day)
        val manager=c.getSystemService(android.app.NotificationManager::class.java) ?: return Result.success()
        if(android.os.Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(android.app.NotificationChannel("faith-art","Faith widgets",3))
        val note=androidx.core.app.NotificationCompat.Builder(c,"faith-art").setSmallIcon(c.applicationInfo.icon)
            .setContentTitle(card[0]).setContentText(art.message(card,com.holysteps.app.i18n.I18n.language.startsWith("es"))).setAutoCancel(true)
        c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            note.setContentIntent(android.app.PendingIntent.getActivity(c,412,it,android.app.PendingIntent.FLAG_IMMUTABLE))
        }
        if(manager.areNotificationsEnabled()) manager.notify(time.hashCode(),note.build())
        return Result.success()
    }
}
