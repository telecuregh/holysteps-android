package com.holysteps.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.data.SleepSounds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The nights kept on this phone (counts, plus a few saved clips if the person turned saving on), and what the listener is doing right now. All of it stays on the phone. */
object SleepSoundStore {
    private const val PREFS = "sleep_sounds"
    private const val KEY = "nights"
    private const val K_COUGH = "count_coughs"
    private const val K_SNORE = "count_snoring"
    private const val K_WHEEZE = "count_wheeze"
    private const val K_TALK = "count_talking"
    private const val K_SAVE = "save_clips"
    private const val CLIP_DIR = "sleep_clips"

    private val _tracking = MutableStateFlow<SleepSounds.Tracking?>(null)
    val trackingFlow: StateFlow<SleepSounds.Tracking?> = _tracking.asStateFlow()

    /** What to count. Coughs and snoring on by default; changed on the card, used from the next time listening starts. */
    fun tracking(ctx: Context): SleepSounds.Tracking = _tracking.value ?: ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).let {
        SleepSounds.Tracking(it.getBoolean(K_COUGH, true), it.getBoolean(K_SNORE, true), it.getBoolean(K_WHEEZE, false), it.getBoolean(K_TALK, true))
    }.also { _tracking.value = it }

    fun setTracking(ctx: Context, t: SleepSounds.Tracking) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(K_COUGH, t.coughs).putBoolean(K_SNORE, t.snoring).putBoolean(K_WHEEZE, t.wheezing).putBoolean(K_TALK, t.talking).apply()
        _tracking.value = t
    }

    /**
     * Whether a few seconds of each cough/snore are saved on the phone so the person can play them back. Off by
     * default: unless the person turns it on, audio is only ever processed in memory and never written anywhere.
     */
    fun saveClips(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_SAVE, false)
    fun setSaveClips(ctx: Context, on: Boolean) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_SAVE, on).apply() }

    /** Folder on the phone where the short clips live. Never leaves the device. */
    fun clipsDir(ctx: Context): java.io.File = java.io.File(ctx.applicationContext.filesDir, CLIP_DIR).apply { mkdirs() }

    /** Delete one saved clip file and drop it from every kept night. */
    @Synchronized fun deleteClip(ctx: Context, path: String) {
        runCatching { java.io.File(path).delete() }
        val list = load(ctx).map { n -> if (n.clips.any { it.path == path }) n.copy(clips = n.clips.filterNot { it.path == path }) else n }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, SleepSounds.serialize(list)).apply()
        _nights.value = list
    }

    /** Delete every saved clip file, keeping the nights' counts. */
    @Synchronized fun clearClips(ctx: Context) {
        runCatching { clipsDir(ctx).listFiles()?.forEach { it.delete() } }
        val list = load(ctx).map { it.copy(clips = emptyList()) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, SleepSounds.serialize(list)).apply()
        _nights.value = list
    }

    data class Live(val running: Boolean = false, val startMs: Long = 0L, val coughs: Int = 0, val snoreMinutes: Int = 0, val noises: Int = 0, val error: String? = null,
                    val tracking: SleepSounds.Tracking = SleepSounds.Tracking(), val snores: Int = 0, val wheezes: Int = 0, val savedClips: Int = 0,
                    val talks: Int = 0, val loudNoises: Int = 0, val saving: Boolean = false)

    private val _live = MutableStateFlow(Live())
    val live: StateFlow<Live> = _live.asStateFlow()
    private val _nights = MutableStateFlow<List<SleepSounds.Night>?>(null)
    val nights: StateFlow<List<SleepSounds.Night>?> = _nights.asStateFlow()

    fun load(ctx: Context): List<SleepSounds.Night> =
        _nights.value ?: SleepSounds.parse(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)).also { _nights.value = it }

    @Synchronized fun add(ctx: Context, n: SleepSounds.Night) {
        if (n.minutes < SleepSounds.MIN_MINUTES) return
        val list = (load(ctx) + n).takeLast(SleepSounds.MAX_NIGHTS)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, SleepSounds.serialize(list)).apply()
        _nights.value = list
    }

    fun clear(ctx: Context) {
        runCatching { clipsDir(ctx).listFiles()?.forEach { it.delete() } }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        _nights.value = emptyList()
    }

    internal fun setLive(l: Live) { _live.value = l }
}

/**
 * Listens overnight with the microphone (a foreground service of type microphone, so it keeps going with the screen
 * off; Android 14+ needs FOREGROUND_SERVICE_MICROPHONE and the RECORD_AUDIO grant, and only lets it start while the app
 * is on screen) and keeps only counts, a loudness line per minute and an event log of times, durations and levels.
 * Audio is read in 100 ms buffers, reduced to three numbers and dropped; nothing leaves the phone. Off the charger on a
 * quiet night it listens in 30-second windows to save battery. Stops by itself after 12 hours.
 */
class SleepSoundsService : Service() {
    companion object {
        private const val TAG = "SleepSounds"
        private const val CHANNEL_ID = "sleep_sounds"
        private const val NOTIFICATION_ID = 4901
        private const val ACTION_STOP = "com.holysteps.app.sleepsounds.STOP"
        /** How many 100 ms frames of recent audio to hold for a saved clip (~6 seconds around each sound). */
        private const val CLIP_FRAMES = 60

        fun start(ctx: Context) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
            com.holysteps.app.data.BedtimeDnd.onSleepStarted(ctx)
            try { ContextCompat.startForegroundService(ctx, Intent(ctx, SleepSoundsService::class.java)) } catch (e: Exception) {
                Log.w(TAG, "start", e)
                SleepSoundStore.setLive(SleepSoundStore.Live(error = "Couldn't start listening. Open the app and try again."))
            }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, SleepSoundsService::class.java).setAction(ACTION_STOP)) }
        }
    }

    @Volatile private var running = false
    private var thread: Thread? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Stopping needs no foreground start (it may come from the notification with the app closed).
        if (intent?.action == ACTION_STOP) { finishNight(); return START_NOT_STICKY }
        if (running) return START_NOT_STICKY
        if (!goForeground()) { stopSelf(); return START_NOT_STICKY }
        begin()
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")   // checked in start() and again here
    private fun begin() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { finishNight(); return }
        val minBuf = AudioRecord.getMinBufferSize(SleepSounds.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            // VOICE_RECOGNITION: no automatic gain, so a quiet room stays quiet and a cough stands out.
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SleepSounds.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, SleepSounds.FRAME_SAMPLES * 2 * 4))
        } catch (e: Exception) { null }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            rec?.release()
            SleepSoundStore.setLive(SleepSoundStore.Live(error = "The microphone is busy. Close other apps using it and try again."))
            finishNight(); return
        }
        running = true
        wake = (getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:SleepSounds")?.apply { setReferenceCounted(false); acquire(SleepSounds.MAX_HOURS * 3_600_000L) }
        val startMs = System.currentTimeMillis()
        val tracking = SleepSoundStore.tracking(applicationContext)
        val saveClips = SleepSoundStore.saveClips(applicationContext)
        val clipDir = SleepSoundStore.clipsDir(applicationContext)
        SleepSoundStore.setLive(SleepSoundStore.Live(running = true, startMs = startMs, tracking = tracking, saving = saveClips))
        thread = Thread({
            val det = SleepSounds.Detector(startMs, tracking)
            val buf = ShortArray(SleepSounds.FRAME_SAMPLES)
            var lastPublish = 0L
            // A rolling few seconds of the most recent audio, kept only in memory. When a sound is detected we copy
            // this window out to a file; it's never written to disk otherwise, so nothing is kept unless saving is on.
            val ring = ArrayDeque<ShortArray>()
            var lastEv = 0
            val savedClips = ArrayList<SleepSounds.Clip>()
            var recording = false
            var charging = isCharging()
            var lastChargeCheck = startMs
            try {
                rec.startRecording(); recording = true
                while (running) {
                    val tNow = System.currentTimeMillis()
                    if (tNow - lastChargeCheck > 60_000) { lastChargeCheck = tNow; charging = isCharging() }
                    // Battery saver: on a quiet night off the charger, the microphone rests half of each minute.
                    if (!SleepSounds.listenNow(tNow, startMs, det.lastEventEndMs, charging)) {
                        if (recording) { runCatching { rec.stop() }; recording = false; det.pause(tNow); ring.clear() }
                        Thread.sleep(1_000)
                        if (tNow - startMs >= SleepSounds.MAX_HOURS * 3_600_000L) running = false
                        continue
                    }
                    if (!recording) { rec.startRecording(); recording = true }
                    var got = 0
                    while (got < buf.size && running) {
                        val r = rec.read(buf, got, buf.size - got)
                        if (r <= 0) { if (r < 0) throw IllegalStateException("read $r"); break }
                        got += r
                    }
                    if (got < buf.size) continue
                    val now = System.currentTimeMillis()
                    val p = SanctuaryEngine.state.value
                    // The app's own narration isn't a cough or a snore; ambience alone is steady and sinks into the floor.
                    val own = p.active && p.playing && !p.ambientOnly
                    if (saveClips && !own) {
                        ring.addLast(buf.copyOf(got))
                        while (ring.size > CLIP_FRAMES) ring.removeFirst()
                    }
                    det.feed(now, SleepSounds.frameOf(buf, got), own)
                    // A new event just landed: if it's a kind the person saves, write the rolling window to a clip.
                    if (saveClips && det.events.size > lastEv) {
                        for (i in lastEv until det.events.size) {
                            val e = det.events[i]
                            if ((e.kind == SleepSounds.Kind.COUGH || e.kind == SleepSounds.Kind.SNORE) &&
                                tracking.keeps(e.kind) && savedClips.none { it.atMs == e.atMs && it.kind == e.kind }) {
                                captureClip(clipDir, ring, e.kind, e.atMs)?.let { savedClips += it }
                            }
                        }
                        lastEv = det.events.size
                    }
                    if (now - lastPublish > 5_000) {
                        lastPublish = now
                        val ev = det.events.filter { tracking.keeps(it.kind) }
                        SleepSoundStore.setLive(SleepSoundStore.Live(true, startMs,
                            ev.count { it.kind == SleepSounds.Kind.COUGH },
                            ev.filter { it.kind == SleepSounds.Kind.SNORE }.map { (it.atMs - startMs) / 60_000L }.toSet().size,
                            ev.count { it.kind == SleepSounds.Kind.NOISE || it.kind == SleepSounds.Kind.LOUD }, tracking = tracking,
                            snores = ev.count { it.kind == SleepSounds.Kind.SNORE },
                            wheezes = ev.count { it.kind == SleepSounds.Kind.WHEEZE },
                            savedClips = savedClips.size,
                            talks = ev.count { it.kind == SleepSounds.Kind.TALK },
                            loudNoises = ev.count { it.kind == SleepSounds.Kind.LOUD },
                            saving = saveClips))
                    }
                    if (now - startMs >= SleepSounds.MAX_HOURS * 3_600_000L) running = false
                }
            } catch (e: Exception) {
                Log.w(TAG, "listen", e)
            } finally {
                runCatching { rec.stop() }
                rec.release()
                SleepSoundStore.add(applicationContext, det.finish(System.currentTimeMillis(), savedClips))
                SleepSoundStore.setLive(SleepSoundStore.Live())
                runCatching { wake?.release() }
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }, "sleep-sounds").apply { isDaemon = true; start() }
    }

    private fun isCharging(): Boolean = runCatching {
        (getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager)?.isCharging == true
    }.getOrDefault(true)

    /** Copy the rolling in-memory window out to a WAV on the phone, and keep only the newest MAX_CLIPS files. */
    private fun captureClip(dir: java.io.File, ring: List<ShortArray>, kind: SleepSounds.Kind, atMs: Long): SleepSounds.Clip? = runCatching {
        val total = ring.sumOf { it.size }
        if (total < SleepSounds.SAMPLE_RATE) return null     // less than ~1 second isn't worth saving
        val data = ShortArray(total); var off = 0
        for (f in ring) { System.arraycopy(f, 0, data, off, f.size); off += f.size }
        val file = java.io.File(dir, "${kind.name}_$atMs.wav")
        writeWavFile(file, data, SleepSounds.SAMPLE_RATE)
        // Keep the folder small: drop the oldest files past the cap.
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(SleepSounds.MAX_CLIPS)?.forEach { it.delete() }
        SleepSounds.Clip(kind, atMs, file.absolutePath)
    }.getOrNull()

    /** Minimal 16-bit PCM mono WAV writer, so a saved clip plays in any media player. */
    private fun writeWavFile(file: java.io.File, data: ShortArray, sampleRate: Int) {
        val byteLen = data.size * 2
        java.io.FileOutputStream(file).use { fos ->
            val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()); h.putInt(36 + byteLen); h.put("WAVE".toByteArray())
            h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1.toShort()); h.putShort(1.toShort())
            h.putInt(sampleRate); h.putInt(sampleRate * 2); h.putShort(2.toShort()); h.putShort(16.toShort())
            h.put("data".toByteArray()); h.putInt(byteLen)
            fos.write(h.array())
            val bb = java.nio.ByteBuffer.allocate(byteLen).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            for (s in data) bb.putShort(s)
            fos.write(bb.array())
        }
    }

    private fun finishNight() {
        if (running) { running = false; return }     // the listening thread saves the night and stops the service
        SleepSoundStore.setLive(SleepSoundStore.Live(error = SleepSoundStore.live.value.error))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        runCatching { thread?.join(1500) }
        runCatching { wake?.release() }
        super.onDestroy()
    }

    private fun goForeground(): Boolean {
        createChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, build(), type); true
        } catch (e: Exception) {
            // Android allows the microphone only when listening starts from the app on screen.
            Log.w(TAG, "startForeground", e)
            SleepSoundStore.setLive(SleepSoundStore.Live(error = "Start sleep sounds from the app while it's open."))
            false
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Sleep sounds"), NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while HolySteps listens for coughing and snoring overnight"
                setShowBadge(false); setSound(null, null)
            }
        )
    }

    private fun build(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 4902,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "sleep"), flags)
        val stop = PendingIntent.getService(this, 4903, Intent(this, SleepSoundsService::class.java).setAction(ACTION_STOP), flags)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Listening for sleep sounds"))
            .setContentText(com.holysteps.app.i18n.tr(SleepSoundStore.tracking(applicationContext).let { t ->
                val kinds = listOfNotNull(if (t.coughs) "coughs" else null, if (t.snoring) "snoring" else null, if (t.talking) "talking" else null)
                val what = when (kinds.size) {
                    0 -> "Noting how quiet the night is and any loud noises."
                    1 -> "Counting ${kinds[0]} and loud noises."
                    else -> "Counting ${kinds.joinToString(", ")} and loud noises."
                }
                val saving = if (SleepSoundStore.saveClips(applicationContext))
                    " Saving a few seconds of each on your phone so you can play it back. Nothing leaves your phone."
                else " Sound is processed on your phone and never recorded or saved."
                what + saving
            }))
            .setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, com.holysteps.app.i18n.tr("I'm awake"), stop)
            .build()
    }
}
