package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.media.MediaPlayer
import com.holysteps.app.audio.SleepSoundStore
import com.holysteps.app.audio.SleepSoundsService
import com.holysteps.app.data.SleepSounds
import java.io.File
import com.holysteps.app.data.hoursMinutes
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF818CF8)

/**
 * Sleep sounds overnight: start before bed, phone on the nightstand. Last night's counts are free; how it compares
 * with your usual nights comes with sleep and heart insights. The doctor note always shows when it applies.
 */
@Composable
internal fun SleepSoundsCard(insightsUnlocked: Boolean, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val live by SleepSoundStore.live.collectAsState()
    val stored by SleepSoundStore.nights.collectAsState()
    val nights = stored ?: remember { SleepSoundStore.load(context) }
    // Always say what happened: a denied microphone used to leave the button doing nothing visible.
    var feedback by remember { mutableStateOf<String?>(null) }
    var askedAt by remember { mutableStateOf(0L) }
    fun startNow() {
        SleepSoundsService.start(context)
        askedAt = System.currentTimeMillis()
        android.widget.Toast.makeText(context, com.holysteps.app.i18n.tr("Listening. Put your phone on the nightstand, plugged in."), android.widget.Toast.LENGTH_SHORT).show()
    }
    val denied = "HolySteps needs the microphone to listen for sounds overnight. Allow it in Settings → Apps → HolySteps → Permissions."
    // Explains why before Android's prompt (see MicPermission.kt).
    val requestToStart = rememberSleepMicRequest { ok -> if (ok) { feedback = null; startNow() } else feedback = denied }
    val autoListen by com.holysteps.app.data.NightSession.autoListen.collectAsState()
    val requestForAuto = rememberSleepMicRequest { ok -> com.holysteps.app.data.NightSession.setAutoListen(ok); if (!ok) feedback = denied }
    // If listening hasn't begun a few seconds after the tap, say so instead of leaving the button looking dead.
    LaunchedEffect(askedAt) {
        if (askedAt == 0L) return@LaunchedEffect
        kotlinx.coroutines.delay(4_000)
        if (!SleepSoundStore.live.value.running && SleepSoundStore.live.value.error == null)
            feedback = "Listening didn't start. Check that the microphone is allowed for HolySteps, then try again."
    }
    val trackingSaved by SleepSoundStore.trackingFlow.collectAsState()
    val tracking = trackingSaved ?: remember { SleepSoundStore.tracking(context) }
    var saveClips by remember { mutableStateOf(SleepSoundStore.saveClips(context)) }
    val time = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val day = remember { SimpleDateFormat("EEE MMM d", Locale.US) }

    // Plays a saved clip. Tapping the one that's playing stops it; only one plays at a time.
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingPath by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { runCatching { player?.release() }; player = null } }
    fun playClip(path: String) {
        runCatching { player?.release() }
        if (playingPath == path) { player = null; playingPath = null; return }
        val mp = MediaPlayer()
        runCatching {
            // Clips are encrypted on the phone: opened in memory and played from there, never written out plain.
            mp.setDataSource(com.holysteps.app.data.BytesMediaSource(com.holysteps.app.data.SealedFiles.read(File(path)))); mp.setOnCompletionListener { playingPath = null }; mp.prepare(); mp.start()
            player = mp; playingPath = path
        }.onFailure { mp.release(); player = null; playingPath = null }
    }

    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Night.copy(alpha = 0.10f)) {
        Text("🎙️ Sleep sounds", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        if (live.running) {
            Text("Listening since ${time.format(Date(live.startMs))}. " +
                counts(live.tracking.coughs, live.coughs, live.tracking.snoring, live.snoreMinutes, live.snores, live.noises,
                    talkOn = live.tracking.talking, talks = live.talks, loud = live.loudNoises) +
                (if (live.saving && live.savedClips > 0) " · ${live.savedClips} saved" else ""),
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            Pill("I'm awake, stop listening") { SleepSoundsService.stop(context) }
        } else {
            Text(
                "Put your phone on the nightstand, plugged in, and HolySteps logs the sounds you choose through the night, plus any loud noises. " +
                    (if (saveClips) "A few seconds of each cough or snore are saved on your phone so you can play them back. They never leave your phone."
                     else "Nothing is recorded: sound is turned into times and loudness levels on your phone and never saved or sent."),
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            TrackRow("Count coughing", tracking.coughs) { SleepSoundStore.setTracking(context, tracking.copy(coughs = it)) }
            TrackRow("Count snoring", tracking.snoring) { SleepSoundStore.setTracking(context, tracking.copy(snoring = it)) }
            TrackRow("Count sleep talking", tracking.talking) { SleepSoundStore.setTracking(context, tracking.copy(talking = it)) }
            TrackRow("Start with a sleep story at night", autoListen) { on ->
                if (on) requestForAuto() else com.holysteps.app.data.NightSession.setAutoListen(false)
            }
            TrackRow("Save recordings I can play back", saveClips) { SleepSoundStore.setSaveClips(context, it); saveClips = it }
            // Wheezing: listened for, but not trustworthy to count yet, so we say so rather than show a shaky number.
            Text("Wheezing — being calibrated against real recordings, not counted yet.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            if (!tracking.coughs && !tracking.snoring && !tracking.talking)
                Text("With all three off, HolySteps only notes how loud the night was, loud noises, and when it went quiet.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            (live.error ?: feedback)?.let { Text(it, color = Color(0xFFFBBF24), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp)) }
            if (feedback != null && live.error == null) Text("Open settings", color = Night, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).clickable {
                    runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", context.packageName, null)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }.padding(vertical = 6.dp))
            Spacer(Modifier.height(10.dp))
            Pill("Start listening tonight") {
                feedback = null
                requestToStart()
            }
        }

        val last = nights.lastOrNull()
        if (last != null && !live.running) {
            Spacer(Modifier.height(14.dp))
            Text("${day.format(Date(last.startMs))} · ${time.format(Date(last.startMs))} to ${time.format(Date(last.endMs))} (${hoursMinutes(last.minutes)})",
                color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                counts(last.countedCoughs, last.coughs, last.countedSnoring, last.snoreMinutes, last.snores, last.noises, about = true,
                    talkOn = last.countedTalking, talks = last.talks, loud = last.loudNoises) +
                    (last.settledAtMs?.let { "\nQuiet and settled from about ${time.format(Date(it))}" } ?: ""),
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            if (last.minuteLevels.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LoudnessLine(last)
            }
            if (last.log.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                EventLog(last, time)
            }
            val clips = remember(last.clips) { last.clips.filter { File(it.path).exists() }.sortedBy { it.atMs } }
            if (clips.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("🎧 Recordings · ${clips.size} (on this phone only)", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Tap to hear exactly what was counted.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
                Spacer(Modifier.height(4.dp))
                clips.forEach { c ->
                    val label = when (c.kind) {
                        SleepSounds.Kind.COUGH -> "Cough"; SleepSounds.Kind.SNORE -> "Snore"
                        SleepSounds.Kind.WHEEZE -> "Wheeze"; else -> "Sound"
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Night.copy(alpha = 0.22f))
                            .clickable { playClip(c.path) }, contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Text(if (playingPath == c.path) "⏹" else "▶", color = TextPrimary, fontSize = 14.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("$label · ${time.format(Date(c.atMs))}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("🗑", fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            if (playingPath == c.path) { runCatching { player?.release() }; player = null; playingPath = null }
                            SleepSoundStore.deleteClip(context, c.path)
                        }.padding(6.dp))
                    }
                }
                var clipConfirm by remember { mutableStateOf(false) }
                Text(if (clipConfirm) "Tap again to delete all recordings" else "Delete all recordings",
                    color = if (clipConfirm) Color(0xFFFCA5A5) else TextMuted, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        if (clipConfirm) { SleepSoundStore.clearClips(context); clipConfirm = false } else clipConfirm = true
                    }.padding(vertical = 4.dp))
            }
            val notes = remember(nights) { SleepSounds.notes(nights) }
            if (insightsUnlocked) notes.lines.forEach { Text("• $it", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            else if (nights.size >= 2) {
                Spacer(Modifier.height(8.dp))
                Text("👑 See how each night compares with your usual", color = Color(0xFFFBBF24), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onUnlock).padding(vertical = 4.dp))
            }
            notes.seeDoctor?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp, lineHeight = 17.sp)
            }
            var confirm by remember { mutableStateOf(false) }
            Spacer(Modifier.height(6.dp))
            Text(if (confirm) "Tap again to delete all sleep-sound nights (this can't be undone)" else "Clear sleep-sound history",
                color = if (confirm) Color(0xFFFCA5A5) else TextMuted, fontSize = 11.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (confirm) { SleepSoundStore.clear(context); confirm = false } else confirm = true }.padding(vertical = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("For your own awareness, not a medical test. It can't tell whose cough it is if someone sleeps beside you.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

/** Only what was counted that night: a switched-off sound shows nothing rather than a misleading 0. */
private fun counts(coughsOn: Boolean, coughs: Int, snoreOn: Boolean, snoreMin: Int, snoreTimes: Int, noises: Int, about: Boolean = false,
                   talkOn: Boolean = false, talks: Int = 0, loud: Int = 0): String =
    listOfNotNull(
        if (coughsOn) "Coughs $coughs" else null,
        if (snoreOn) (if (about) "snoring about $snoreMin min" else "snoring $snoreMin min") + (if (snoreTimes > 0) " ($snoreTimes times)" else "") else null,
        if (talkOn) "talking $talks" else null,
        "other sounds $noises" + (if (loud > 0) " ($loud loud)" else ""),
    ).joinToString(" · ").replaceFirstChar { it.uppercase() }

/** The morning summary's list of what was heard: when, what, for how long, and how loud. Collapsed to 6 rows. */
@Composable
private fun EventLog(n: SleepSounds.Night, time: SimpleDateFormat) {
    var all by remember(n.startMs) { mutableStateOf(false) }
    val rows = if (all) n.log else n.log.take(6)
    Text("🕒 What was heard · ${n.log.size}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    Text("Times and loudness only. No sound was kept for this list.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
    Spacer(Modifier.height(4.dp))
    rows.forEach { e ->
        val (icon, label) = when (e.kind) {
            SleepSounds.Kind.COUGH -> "😮‍💨" to "Cough"
            SleepSounds.Kind.SNORE -> "😴" to "Snoring"
            SleepSounds.Kind.TALK -> "💬" to "Talking"
            SleepSounds.Kind.LOUD -> "🔊" to "Loud noise"
            SleepSounds.Kind.WHEEZE -> "🌬️" to "Wheeze"
            SleepSounds.Kind.NOISE -> "·" to "Sound"
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(icon, fontSize = 13.sp, modifier = Modifier.width(26.dp))
            Text("$label · ${time.format(Date(e.atMs))}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("${durationLabel(e.durationMs)} · ${loudnessLabel(e.peakOverFloorDb)}", color = TextMuted, fontSize = 12.sp)
        }
    }
    if (n.log.size > 6) Text(if (all) "Show less" else "Show all ${n.log.size}", color = Night, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { all = !all }.padding(vertical = 4.dp))
}

private fun durationLabel(ms: Int): String = when {
    ms < 60_000 -> "${((ms + 500) / 1000).coerceAtLeast(1)} s"
    else -> "${(ms + 30_000) / 60_000} min"
}

/** dB over the room's own level, in words: how much it stood out, not an absolute sound level. */
private fun loudnessLabel(overFloorDb: Double): String = when {
    overFloorDb >= SleepSounds.LOUD_DB -> "very loud"
    overFloorDb >= 18 -> "loud"
    else -> "soft"
}

@Composable
private fun TrackRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onChange(!on) }.padding(vertical = 2.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Night).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(label, color = Color(0xFF1E1B4B), fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/** The night as a line of loudness per minute, coughs marked in red. */
@Composable
private fun LoudnessLine(n: SleepSounds.Night) {
    val levels = n.minuteLevels
    val coughs = n.coughMinutes.toSet()
    Canvas(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)).background(NeutralOverlay(0.04f))
            .semantics { contentDescription = com.holysteps.app.i18n.tr(if (n.countedCoughs) "Loudness through the night, ${n.coughs} coughs marked" else "Loudness through the night") }
    ) {
        val w = size.width / levels.size.coerceAtLeast(1)
        levels.forEachIndexed { i, v ->
            val h = (v / 40f).coerceIn(0.02f, 1f) * size.height
            drawRect(if (i in coughs) Color(0xFFF87171) else Night.copy(alpha = 0.7f), Offset(i * w, size.height - h), Size(w.coerceAtLeast(1f), h))
        }
    }
}
