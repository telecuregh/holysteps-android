package com.holysteps.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.audio.SleepSoundStore
import com.holysteps.app.audio.SleepSoundsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * What happens around a sleep story at night:
 *  - Continue the story: fall asleep part-way and the next night offers "Continue …" from where it stopped.
 *  - Automatic sleep sounds ("autoListen"): when the person has turned it on and allowed the microphone, overnight
 *    listening ([SleepSoundsService]) starts with the story, so snoring, talking and loud noises are logged for the
 *    morning summary (the app's own narration is never counted). Opt-in: off until turned on in Profile or on the
 *    Sleep sounds card, which ask for the microphone with an explanation first.
 *  - Do Not Disturb at bedtime ([BedtimeDnd]).
 */
object NightSession {
    private const val PREFS = "night_session"
    /** A story stopped this close to its end counts as heard. */
    private const val NEAR_END_LINES = 2
    /** How long a part-heard story is offered to continue. */
    private const val KEEP_DAYS = 3L

    data class Resume(val journeyId: String, val title: String, val line: Int, val lines: Int, val day: String)

    private var ctx: Context? = null
    private val _resume = MutableStateFlow<Resume?>(null)
    /** A story to pick up tonight, if any. */
    val resume: StateFlow<Resume?> = _resume.asStateFlow()
    private val _autoListen = MutableStateFlow(false)
    val autoListen: StateFlow<Boolean> = _autoListen.asStateFlow()
    /** Set when "Continue" is tapped; the player starts from that line once. */
    @Volatile private var armed: Resume? = null

    fun init(context: Context) {
        if (ctx != null) return
        ctx = context.applicationContext
        val p = prefs() ?: return
        // Older installs started listening automatically for anyone who had used sleep sounds before; keep that for
        // them (they chose to listen overnight once), and make it an explicit choice for everyone else.
        _autoListen.value = if (p.contains("auto_listen")) p.getBoolean("auto_listen", false)
            else SleepSoundStore.load(context.applicationContext).isNotEmpty()
        _resume.value = p.getString("resume", null)?.let(::parse)?.takeIf { fresh(it, LocalDate.now()) }
        SanctuaryEngine.onStopped = { id, line, lines, finished -> onStopped(id, line, lines, finished) }
    }

    private fun prefs() = ctx?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun setAutoListen(on: Boolean) {
        _autoListen.value = on
        prefs()?.edit()?.putBoolean("auto_listen", on)?.apply()
    }

    // ---- pure logic (unit tested) ----

    /** Whether a sleep story starting now should start overnight listening too. */
    fun shouldAutoListen(enabled: Boolean, micAllowed: Boolean, alreadyListening: Boolean, isNight: Boolean): Boolean =
        enabled && micAllowed && !alreadyListening && isNight

    /** A sleep story stopped at [line] of [lines] at [at]: worth offering to continue? */
    fun resumeFor(journeyId: String, title: String, line: Int, lines: Int, finished: Boolean, at: LocalDateTime): Resume? {
        if (finished || lines <= 0 || line < 1 || line >= lines - NEAR_END_LINES) return null
        if (!BedtimeDnd.isNight(at.toLocalTime())) return null
        // A story started after midnight belongs to the night before.
        val day = (if (at.hour < 5) at.toLocalDate().minusDays(1) else at.toLocalDate()).toString()
        return Resume(journeyId, title, line, lines, day)
    }

    fun fresh(r: Resume, today: LocalDate): Boolean = !LocalDate.parse(r.day).isBefore(today.minusDays(KEEP_DAYS))

    fun serialize(r: Resume) = listOf(r.journeyId, r.line, r.lines, r.day, r.title).joinToString("|")
    fun parse(s: String): Resume? = s.split("|", limit = 5).takeIf { it.size == 5 }?.let {
        val line = it[1].toIntOrNull() ?: return null
        val lines = it[2].toIntOrNull() ?: return null
        runCatching { LocalDate.parse(it[3]) }.getOrNull() ?: return null
        Resume(it[0], it[4], line, lines, it[3])
    }

    // ---- wiring ----

    private fun onStopped(journeyId: String, line: Int, lines: Int, finished: Boolean) {
        val j = sanctuaryJourneyById(journeyId) ?: return
        if (j.moment != SanctuaryMoment.SLEEP && j.moment != SanctuaryMoment.KIDS) return
        val r = resumeFor(journeyId, j.title, line, lines, finished, LocalDateTime.now())
        val current = _resume.value
        when {
            r != null -> { _resume.value = r; prefs()?.edit()?.putString("resume", serialize(r))?.apply() }
            current?.journeyId == journeyId -> clearResume()      // heard to the end this time
        }
    }

    fun clearResume() {
        _resume.value = null
        prefs()?.edit()?.remove("resume")?.apply()
    }

    /** "Continue" was tapped on the night screen. */
    fun arm(r: Resume) { armed = r }

    /** The player asks where to start [journeyId]: the armed line once, else the beginning. */
    fun takeStart(journeyId: String): Int {
        val a = armed ?: return 0
        armed = null
        return if (a.journeyId == journeyId) a.line else 0
    }

    /** A sleep story just started (in the app, so starting the microphone service is allowed). */
    fun onSleepStoryBegan(context: Context) {
        init(context)
        BedtimeDnd.onSleepStarted(context)
        val micAllowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (shouldAutoListen(_autoListen.value, micAllowed, SleepSoundStore.live.value.running, BedtimeDnd.isNight(java.time.LocalTime.now())))
            SleepSoundsService.start(context)
    }
}
