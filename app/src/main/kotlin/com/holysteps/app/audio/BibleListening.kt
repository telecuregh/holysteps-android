package com.holysteps.app.audio

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.data.AncientWritings
import com.holysteps.app.data.Bible
import com.holysteps.app.data.BibleAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Plays the Bible aloud, verse by verse, from any chapter on: the narrator's recording where one exists (the
 * best-loved KJV chapters), otherwise the phone's own voice in the translation's language. Keeps going into the next
 * chapter, follows a sleep timer, and pauses for calls, other audio and unplugged headphones. Listening comes with the
 * Faith plan; without it the first [PREVIEW_VERSES] verses play as a preview.
 */
object BibleListening {

    const val PREVIEW_VERSES = 2
    /** Preview verses a day without the plan, across every chapter, so a preview can't be stretched into a chapter. */
    const val PREVIEW_VERSES_PER_DAY = 6

    data class State(
        val active: Boolean = false,
        val playing: Boolean = false,
        val loading: Boolean = false,
        val translation: String = "",
        val book: String = "",
        /** The book's name in the translation's language. */
        val bookTitle: String = "",
        val ch: Int = 0,
        /** Added to [ch] for the printed chapter number (the Additions to Esther start at chapter 10). */
        val chShift: Int = 0,
        /** The verse being read (1-based); 0 before the first. */
        val verse: Int = 0,
        val verseCount: Int = 0,
        val speed: Float = 1f,
        /** Minutes chosen for the sleep timer (0 off, -1 end of chapter) and when it ends. */
        val sleepMinutes: Int = 0,
        val sleepEndsAt: Long = 0L,
        /** Repeat for memorizing: 0 off, 1 this verse, 2 this chapter. The sleep timer still ends it. */
        val repeat: Int = 0,
        /** Who is reading: "Grace", "Michael" or "your phone's voice". */
        val reader: String = "",
        val preview: Boolean = false,
        /** The free preview finished: the screen offers the Faith plan. */
        val previewEnded: Boolean = false,
        val error: String? = null,
    ) {
        val title: String get() = if (book.isBlank()) "" else "${bookTitle.ifBlank { book }} ${ch + chShift}"
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var app: Context? = null
    private var voice: String = VoicePacks.DEVICE_VOICE
    private var lang: String = "en"
    private var tts: TextToSpeech? = null
    private var ttsLang: String = ""
    private var focus: AudioFocusRequest? = null
    /** Verses heard in the current preview (kept across pause and resume). */
    private var previewHeard = 0

    private fun previewPrefs(ctx: Context) = ctx.getSharedPreferences("bible_listening", Context.MODE_PRIVATE)
    private fun today() = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())

    /** Preview verses left today. */
    fun previewLeftToday(ctx: Context): Int {
        val p = previewPrefs(ctx)
        val used = if (p.getString("day", "") == today()) p.getInt("used", 0) else 0
        return (PREVIEW_VERSES_PER_DAY - used).coerceAtLeast(0)
    }

    private fun usePreviewVerse(ctx: Context) {
        val p = previewPrefs(ctx)
        val used = if (p.getString("day", "") == today()) p.getInt("used", 0) else 0
        p.edit().putString("day", today()).putInt("used", used + 1).apply()
    }

    /**
     * Starts reading [book] [ch] of translation [translation] from [fromVerse]. [narrator] is the person's narrator
     * choice (see narratorVoice); [allowed] is false without the Faith plan (a preview plays).
     */
    fun play(ctx: Context, translation: String, language: String, book: String, ch: Int, fromVerse: Int, narrator: String, allowed: Boolean) {
        app = ctx.applicationContext
        com.holysteps.app.data.FeatureUse.use("listen_bible")
        voice = narrator
        lang = language.ifBlank { "en" }
        job?.cancel()
        previewHeard = 0
        if (!allowed && previewLeftToday(ctx) <= 0) {
            // Today's preview is used up: show the offer without playing.
            _state.update { State(active = false, translation = translation, book = book, ch = ch, speed = it.speed, preview = true, previewEnded = true) }
            return
        }
        _state.update {
            State(active = true, playing = true, loading = true, translation = translation, book = book, ch = ch, verse = fromVerse.coerceAtLeast(1),
                speed = it.speed, sleepMinutes = it.sleepMinutes, sleepEndsAt = it.sleepEndsAt, preview = !allowed)
        }
        BibleListeningService.start(ctx)
        job = scope.launch { run(fromVerse.coerceAtLeast(1)) }
    }

    fun pause() {
        job?.cancel(); job = null
        runCatching { tts?.stop() }
        _state.update { it.copy(playing = false, loading = false) }
        releaseFocus()
    }

    fun resume() {
        val s = _state.value
        if (!s.active || s.playing || s.previewEnded) return
        _state.update { it.copy(playing = true, error = null) }
        job = scope.launch { run(s.verse.coerceAtLeast(1)) }
    }

    fun toggle() { if (_state.value.playing) pause() else resume() }

    fun stop() {
        job?.cancel(); job = null
        runCatching { tts?.stop() }
        releaseFocus()
        _state.value = State(speed = _state.value.speed, repeat = _state.value.repeat)
    }

    /** Jumps by [delta] verses within the chapter (and keeps playing if it was). */
    fun skip(delta: Int) {
        val s = _state.value
        if (!s.active) return
        val target = (s.verse + delta).coerceIn(1, s.verseCount.coerceAtLeast(1))
        val wasPlaying = s.playing
        job?.cancel(); job = null
        runCatching { tts?.stop() }
        _state.update { it.copy(verse = target) }
        if (wasPlaying && !s.previewEnded) { _state.update { it.copy(playing = true) }; job = scope.launch { run(target) } }
    }

    fun setSpeed(speed: Float) {
        _state.update { it.copy(speed = speed.coerceIn(0.5f, 2f)) }
        // Takes effect from the next verse.
    }

    fun setRepeat(mode: Int) { _state.update { it.copy(repeat = mode.coerceIn(0, 2)) } }

    fun setSleep(minutes: Int) {
        _state.update {
            it.copy(sleepMinutes = minutes, sleepEndsAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L)
        }
    }

    private fun sleepDue(): Boolean { val e = _state.value.sleepEndsAt; return e > 0 && System.currentTimeMillis() >= e }

    private suspend fun run(startVerse: Int) {
        val ctx = app ?: return
        if (!requestFocus(ctx)) { _state.update { it.copy(playing = false, error = "Another app is using audio. Try again in a moment.") }; return }
        var verse = startVerse
        while (true) {
            val s = _state.value
            val ancient = s.translation == AncientWritings.ID
            val text = try { if (ancient) AncientWritings.asText(ctx) else Bible.load(ctx, s.translation) } catch (e: Exception) {
                _state.update { it.copy(playing = false, loading = false, error = e.message ?: "Couldn't open the Bible.") }
                return
            }
            val verses = text.chapter(s.book, s.ch)
            if (verses.isEmpty()) { stop(); return }
            // Grace's packs use the printed chapter number.
            val shift = if (ancient) AncientWritings.firstChapter(s.book) - 1 else 0
            val packId = BibleAudio.packFor(s.translation, s.book, s.ch + shift)
            // Grace reads every chapter of the King James Bible, whatever voice is chosen for prayers and sleep; the phone's
            // own voice is never used for it.
            val narrator = if (s.translation == "RVES") VoicePacks.SPANISH_NARRATOR else "af_heart"   // Grace, in Spanish for the Spanish Bible
            val narrated = packId != null
            // Recordings download on first play of a chapter (about 1-2 MB) and are kept for offline listening.
            val pack = if (narrated) runCatching { VoicePacks.ensure(ctx, narrator, packId!!) }.getOrNull() else null
            val reader = "Grace"
            _state.update { it.copy(loading = false, verseCount = verses.size, bookTitle = text.display(s.book), chShift = shift, reader = reader) }

            // No phone voice for the King James Bible: if the narrator's recording can't be had, say so and stop.
            if (pack == null && packId != null) {
                // Grace has recorded the whole King James Bible; other translations say so plainly.
                val why = when {
                    s.translation == BibleAudio.RECORDED_TRANSLATION -> "Grace's recording couldn't be loaded. Check your connection and try again."
                    ancient -> "Grace hasn't recorded this chapter yet, or it couldn't be loaded. Check your connection and try again."
                    else -> "No audio yet for this translation. The King James Version has audio."
                }
                _state.update { it.copy(playing = false, error = why) }
                releaseFocus(); return
            }
            if (pack == null) {   // Grace hasn't recorded this translation: the phone's voice never reads it
                _state.update { it.copy(playing = false, error = "No audio yet for this translation. The King James Version has audio.") }
                releaseFocus(); return
            }
            while (verse <= verses.size) {
                if (sleepDue()) { stop(); return }
                if (_state.value.preview && (previewHeard >= PREVIEW_VERSES || previewLeftToday(ctx) <= 0)) {
                    _state.update { it.copy(playing = false, previewEnded = true) }
                    releaseFocus(); return
                }
                _state.update { it.copy(verse = verse) }
                val line = verses[verse - 1]
                // A verse missing from an old manuscript (a few in the ancient books) is passed over without a pause.
                if (line.isBlank()) { verse++; continue }
                val speed = _state.value.speed
                // Grace's recording only: the verse as printed, else as spoken. A verse with no recording is passed
                // over in silence; the phone's own voice never reads the Bible.
                if (!VoicePacks.play(pack, line, 1f, AudioAttributes.USAGE_MEDIA, speed))
                    VoicePacks.play(pack, BibleAudio.spoken(line), 1f, AudioAttributes.USAGE_MEDIA, speed)
                if (_state.value.preview) { previewHeard++; usePreviewVerse(ctx) }
                delay((1200 / speed).toLong())   // the breath between verses, as in the chosen sample
                if (_state.value.repeat != 1) verse++
            }
            // End of the chapter: stop if the timer said so, else go on to the next chapter (and the next book).
            if (_state.value.sleepMinutes == -1 || sleepDue()) { stop(); return }
            if (_state.value.repeat == 2) { verse = 1; _state.update { it.copy(verse = 1) }; continue }
            val idx = text.books.indexOfFirst { it.first == s.book }
            val next = when {
                s.ch < text.chapters(s.book) -> s.book to s.ch + 1
                idx in 0 until text.books.size - 1 -> text.books[idx + 1].first to 1
                else -> null
            } ?: run { stop(); return }
            _state.update { it.copy(book = next.first, ch = next.second, verse = 1, loading = true) }
            verse = 1
        }
    }

    // ─── The phone's voice ───────────────────────────────────────────────────────────────────────

    private suspend fun ensureTts(ctx: Context): Boolean {
        val engine = tts ?: initTts(ctx) ?: return false
        if (ttsLang != lang) {
            val loc = Locale.forLanguageTag(lang)
            val r = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
            ttsLang = lang
        }
        voice.removePrefix(VoicePacks.DEVICE_VOICE).removePrefix(":").takeIf { it.isNotBlank() }?.let { wanted ->
            runCatching { engine.voices?.firstOrNull { it.name == wanted && it.locale.language == Locale.forLanguageTag(lang).language }?.let { engine.voice = it } }
        }
        return true
    }

    private suspend fun initTts(ctx: Context): TextToSpeech? = withTimeoutOrNull(6_000) {
        suspendCancellableCoroutine<TextToSpeech?> { cont ->
            var engine: TextToSpeech? = null
            engine = TextToSpeech(ctx) { status ->
                val e = engine
                if (status == TextToSpeech.SUCCESS && e != null) {
                    e.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    tts = e
                    if (cont.isActive) cont.resume(e)
                } else if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun speak(text: String, speed: Float) {
        val engine = tts ?: return
        engine.setSpeechRate((0.95f * speed).coerceIn(0.4f, 2.2f))
        withTimeoutOrNull(60_000) {
            suspendCancellableCoroutine<Unit> { cont ->
                val id = "bible_${System.nanoTime()}"
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                    override fun onStop(utteranceId: String?, interrupted: Boolean) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                })
                cont.invokeOnCancellation { runCatching { engine.stop() } }
                if (cont.isActive) cont.resume(Unit)   // the phone's own voice is never used
            }
        }
    }

    // ─── Audio focus ─────────────────────────────────────────────────────────────────────────────

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            scope.launch { if (_state.value.playing) pause() }
        }
    }

    private fun requestFocus(ctx: Context): Boolean {
        val am = ctx.getSystemService(AudioManager::class.java) ?: return true
        // Android 7 has no AudioFocusRequest: use the older call there.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            return runCatching { am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }.getOrDefault(true)
        }
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener(focusListener)
            .setWillPauseWhenDucked(true)
            .build()
        focus = req
        return runCatching { am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }.getOrDefault(true)
    }

    private fun releaseFocus() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            runCatching { app?.getSystemService(AudioManager::class.java)?.abandonAudioFocus(focusListener) }
            return
        }
        val f = focus ?: return
        focus = null
        runCatching { app?.getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(f) }
    }
}

/** Keeps Bible listening going with the screen off, with a media notification (pause/play, next verse, stop). */
class BibleListeningService : Service() {

    companion object {
        private const val CHANNEL_ID = "bible_listening"
        private const val NOTIFICATION_ID = 4121
        private const val ACTION_TOGGLE = "com.holysteps.app.bible.TOGGLE"
        private const val ACTION_NEXT = "com.holysteps.app.bible.NEXT"
        private const val ACTION_STOP = "com.holysteps.app.bible.STOP"
        private const val WAKE_LOCK_TIMEOUT_MS = 3L * 60 * 60 * 1000

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, BibleListeningService::class.java)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var receiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) BibleListening.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        goForeground(BibleListening.state.value)
        ContextCompat.registerReceiver(this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        scope.launch {
            BibleListening.state.map { Triple(it.active, it.playing, "${it.title}|${it.verse}|${it.reader}|${it.previewEnded}") }
                .distinctUntilChanged()
                .collect {
                    val s = BibleListening.state.value
                    if (!s.active) stopSelfCleanly()
                    else {
                        runCatching { notificationManager().notify(NOTIFICATION_ID, buildNotification(s)) }
                        holdWakeLock(s.playing)
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground(BibleListening.state.value)
        when (intent?.action) {
            ACTION_TOGGLE -> BibleListening.toggle()
            ACTION_NEXT -> BibleListening.skip(1)
            ACTION_STOP -> BibleListening.stop()
        }
        if (!BibleListening.state.value.active) stopSelfCleanly()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        if (receiverRegistered) runCatching { unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
        holdWakeLock(false)
        super.onDestroy()
    }

    private fun stopSelfCleanly() {
        holdWakeLock(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(s: BibleListening.State) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(s), type) }
    }

    @SuppressLint("WakelockTimeout")
    private fun holdWakeLock(hold: Boolean) {
        if (hold) {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:BibleListening").apply {
                setReferenceCounted(false); acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        } else {
            wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
            wakeLock = null
        }
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = notificationManager()
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Bible listening"), NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the chapter being read so it keeps playing with the screen off"
                setShowBadge(false); setSound(null, null)
            })
        }
    }

    private fun buildNotification(s: BibleListening.State): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val route = when {
            s.translation == AncientWritings.ID -> "ancient"   // the ancient books have their own reader
            s.book.isNotBlank() -> "bible?book=${android.net.Uri.encode(s.book)}&ch=${s.ch}"
            else -> "bible"
        }
        // Its own request code: notifications sharing one would overwrite each other's open_route.
        val open = PendingIntent.getActivity(this, 4201,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", route), flags)
        val toggle = PendingIntent.getService(this, 1, Intent(this, BibleListeningService::class.java).setAction(ACTION_TOGGLE), flags)
        val next = PendingIntent.getService(this, 2, Intent(this, BibleListeningService::class.java).setAction(ACTION_NEXT), flags)
        val stop = PendingIntent.getService(this, 3, Intent(this, BibleListeningService::class.java).setAction(ACTION_STOP), flags)
        val status = when {
            s.previewEnded -> "Preview finished · listen to it all with the Faith plan"
            s.loading -> "Getting the chapter ready…"
            s.playing -> "Verse ${s.verse} of ${s.verseCount} · read by ${s.reader}"
            else -> "Paused at verse ${s.verse}"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(s.title.ifBlank { "Listening to the Bible" }))
            .setContentText(com.holysteps.app.i18n.tr(status))
            .setContentIntent(open)
            .setOngoing(s.playing)
            .setSilent(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(if (s.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, com.holysteps.app.i18n.tr(if (s.playing) "Pause" else "Play"), toggle)
            .addAction(android.R.drawable.ic_media_next, com.holysteps.app.i18n.tr("Next verse"), next)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.holysteps.app.i18n.tr("Stop"), stop)
            .build()
    }
}
