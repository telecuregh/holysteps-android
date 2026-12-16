package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
import com.holysteps.app.data.lockLabel
import com.holysteps.app.ui.premium.Text
import android.content.Context
import kotlinx.coroutines.launch
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FilterDrama
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.Feature
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.canUse
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// ═════════════════════════════════════════════════════════════════════════════
// The iPhone's Breath prayer, Spatial Sanctuary and Spirit & stress (BreathPrayer.swift, SpatialSanctuary.swift,
// SpiritStress.swift), on Android, in the same places: Faith → Pray (Spirit & stress) and Faith → Mind → Calm.
// ═════════════════════════════════════════════════════════════════════════════

// ─── Breath prayer ───────────────────────────────────────────────────────────

data class PrayerBreathPattern(val id: String, val name: String, val inhale: Double, val hold: Double, val exhale: Double, val rest: Double) {
    val cycle: Double get() = inhale + hold + exhale + rest
    companion object {
        val ALL = listOf(
            PrayerBreathPattern("calm", "Calm (4 · 6)", 4.0, 0.0, 6.0, 0.0),
            PrayerBreathPattern("box", "Box (4 · 4 · 4 · 4)", 4.0, 4.0, 4.0, 4.0),
            PrayerBreathPattern("sleep", "Sleep (4 · 7 · 8)", 4.0, 7.0, 8.0, 0.0),
        )
    }
}

private data class PrayerBreathLine(val inn: String, val out: String, val ref: String)

private val BREATH_LINES = listOf(
    PrayerBreathLine("Be still", "and know that I am God", "Psalm 46:10"),
    PrayerBreathLine("The Lord is my shepherd", "I shall not want", "Psalm 23:1"),
    PrayerBreathLine("Come unto me", "and I will give you rest", "Matthew 11:28"),
    PrayerBreathLine("My peace I give", "let not your heart be troubled", "John 14:27"),
    PrayerBreathLine("In quietness", "shall be your strength", "Isaiah 30:15"),
)

/**
 * Grace guides the breath prayer, from her recorded "breath" pack: she opens with the pattern, counts the first two
 * rounds ("Breathe in", "Hold", "Breathe out"), and closes. After two rounds the buzz and the circle carry it. In
 * Spanish her Spanish recordings play. A line with no recording is just skipped (the circle and buzz still guide).
 */
private object BreathVoice {
    const val PACK = "breath"
    fun intro(patternId: String): List<String> = when (patternId) {
        "calm" -> listOf("Let's breathe together. Calming breath: In 4 · out 6.", "A longer exhale slows your heart rate.")
        "box" -> listOf("Let's breathe together. Box breathing: In 4 · hold 4 · out 4 · hold 4.", "Steadies a racing mind.")
        "sleep" -> listOf("Let's breathe together. 4-7-8 breath: In 4 · hold 7 · out 8.", "Helps your body settle for sleep.")
        else -> emptyList()
    } + listOf("Get comfortable and let your shoulders drop.", "Follow the circle, or just my voice.")
    val CLOSING = listOf("Let your breathing return to its own easy rhythm.", "\"Be still, and know that I am God.\"", "Well done.")
    fun cues(p: PrayerBreathPattern): List<Pair<String, Double>> =
        listOf("Breathe in" to p.inhale, "Hold" to p.hold, "Breathe out" to p.exhale, "Hold" to p.rest).filter { it.second > 0 }
    suspend fun pack(ctx: Context): com.holysteps.app.audio.VoicePacks.Pack? = com.holysteps.app.audio.VoicePacks.ensure(
        ctx, if (com.holysteps.app.i18n.I18n.spanish) com.holysteps.app.audio.VoicePacks.SPANISH_NARRATOR else "af_heart", PACK)
    suspend fun say(pack: com.holysteps.app.audio.VoicePacks.Pack?, text: String) {
        if (pack == null) return
        if (!(com.holysteps.app.i18n.I18n.spanish && com.holysteps.app.audio.VoicePacks.play(pack, com.holysteps.app.i18n.tr(text))))
            com.holysteps.app.audio.VoicePacks.play(pack, text)
    }
}

/** The phone breathes with you: a rising buzz while you breathe in, soft taps while you hold, a fading buzz out. */
private class PrayerBreathHaptics(ctx: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
    // Amplitude waveforms need Android 8 (API 26); older phones breathe with the circle only.
    val supported: Boolean get() = Build.VERSION.SDK_INT >= 26 && vibrator?.hasVibrator() == true && vibrator.hasAmplitudeControl()

    fun start(p: PrayerBreathPattern) {
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT < 26 || !supported) return
        val step = 100L
        val timings = ArrayList<Long>(); val amps = ArrayList<Int>()
        fun ramp(seconds: Double, from: Double, to: Double) {
            val n = (seconds * 1000 / step).toInt().coerceAtLeast(1)
            for (i in 0 until n) { timings += step; amps += (255 * (from + (to - from) * i / n)).toInt().coerceIn(1, 255) }
        }
        ramp(p.inhale, 0.08, 0.6)
        var held = 0.0
        while (held < p.hold - 0.01) { timings += 500L; amps += 0; timings += 40L; amps += 90; timings += 460L; amps += 0; held += 1.0 }
        ramp(p.exhale, 0.5, 0.02)
        if (p.rest > 0) { timings += (p.rest * 1000).toLong(); amps += 0 }
        runCatching { v.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), 0)) }
    }

    fun stop() { runCatching { vibrator?.cancel() } }
}

@Composable
fun BreathPrayerScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull() }
    val haptics = remember { PrayerBreathHaptics(ctx) }
    // Outlives a session, so Grace's closing words still play after the timer ends (cancelled when the screen closes).
    val voiceScope = rememberCoroutineScope()
    var pattern by remember { mutableStateOf(PrayerBreathPattern.ALL[0]) }
    var minutes by remember { mutableIntStateOf(3) }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val firstLine = remember { (BREATH_LINES.indices).random() }
    fun keepAwake(on: Boolean) {
        activity?.window?.let { if (on) it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    fun finish() { haptics.stop(); keepAwake(false); running = false; done = true }
    DisposableEffect(Unit) { onDispose { haptics.stop(); keepAwake(false) } }

    DetailScreen("🕊️ FAITH", "Breath prayer", null, PurplePrimary, onBack) {
        if (!running) {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(if (haptics.supported) "Hold your phone, close your eyes, and breathe with the gentle buzz. It rises as you breathe in and fades as you breathe out."
                     else "Breathe with the circle: in as it grows, out as it shrinks.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                if (done) Text("Well done. Carry this peace into your day.", color = GoldText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                GlassCard(Modifier.fillMaxWidth()) {
                    PrayerBreathPattern.ALL.forEach { p ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.RadioButton) { pattern = p }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (pattern == p) Text("✓", color = GoldText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5, 10).forEach { m ->
                            val on = minutes == m
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) HarmonyGoldButton else NeutralOverlay(0.06f))
                                .clickable { minutes = m }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Text("$m min", color = if (on) HarmonyOnGold else TextPrimary, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
                Button(onClick = { done = false; running = true; keepAwake(true) },   // the buzz starts once Grace has opened
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                    Text("Begin", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        } else {
            var elapsed by remember { mutableDoubleStateOf(0.0) }
            var introDone by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                val pack = BreathVoice.pack(ctx)
                for (l in BreathVoice.intro(pattern.id)) { BreathVoice.say(pack, l); kotlinx.coroutines.delay(400) }
                introDone = true
                haptics.start(pattern)
                val start = System.nanoTime()
                // Grace counts the first two rounds, each cue at the start of its phase; then the buzz carries it.
                launch {
                    var t = 0.0
                    repeat(2) {
                        for ((cue, secs) in BreathVoice.cues(pattern)) {
                            val wait = (t * 1000 - (System.nanoTime() - start) / 1e6).toLong()
                            if (wait > 0) kotlinx.coroutines.delay(wait)
                            launch { BreathVoice.say(pack, cue) }
                            t += secs
                        }
                    }
                }
                while (true) {
                    withInfiniteAnimationFrameMillis { }
                    elapsed = (System.nanoTime() - start) / 1e9
                    if (elapsed >= minutes * 60) {
                        voiceScope.launch { for (l in BreathVoice.CLOSING) { BreathVoice.say(pack, l); kotlinx.coroutines.delay(500) } }
                        finish(); break
                    }
                }
            }
            val phase = elapsed % pattern.cycle
            val line = BREATH_LINES[(firstLine + (elapsed / pattern.cycle).toInt()) % BREATH_LINES.size]
            val (label, scale) = when {
                !introDone -> "Get comfortable" to 0.55
                phase < pattern.inhale -> "Breathe in" to (0.55 + 0.45 * phase / pattern.inhale)
                phase < pattern.inhale + pattern.hold -> "Hold" to 1.0
                phase < pattern.inhale + pattern.hold + pattern.exhale -> "Breathe out" to (1 - 0.45 * (phase - pattern.inhale - pattern.hold) / pattern.exhale)
                else -> "Rest" to 0.55
            }
            val left = max(0.0, minutes * 60 - elapsed)
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(280.dp).scale(scale.toFloat()).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(HarmonyGoldButton.copy(alpha = 0.55f), PurplePrimary.copy(alpha = 0.12f)))))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(30.dp)) {
                        Text(label, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (label == "Breathe out" || label == "Rest") line.out else line.inn, color = TextSecondary, fontSize = 20.sp,
                            fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                    }
                }
                Text(line.ref, color = TextMuted, fontSize = 12.sp)
                Text("%d:%02d".format(left.toInt() / 60, left.toInt() % 60), color = TextMuted, fontSize = 15.sp)
                TextButton(onClick = { finish() }) { Text("End", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
            }
        }
    }
}

// ─── Spatial Sanctuary ───────────────────────────────────────────────────────

enum class SoundLayer(val title: String, val emoji: String, val pan: Float, val distance: Float) {
    RAIN("Rain", "🌧️", 0f, 1f), CREEK("Creek", "🌊", -0.7f, 1.3f), WIND("Wind", "🍃", 0.8f, 1.2f),
    CRICKETS("Crickets", "🦗", 0.45f, 1.6f), BELLS("Chapel bell", "🔔", 0f, 3f), CHOIR("Soft choir", "🎶", 0f, 1.8f)
}

/** One synthesized sound (the iPhone's SoundVoice): the same recipes, rendered into a buffer on the audio thread. */
private class SoundVoice(val layer: SoundLayer, private val sr: Double) {
    @Volatile var gain = 0f
    private var level = 0f
    private var seed = layer.name.length * 7919 + 13
    private var lp = 0f; private var lp2 = 0f; private var brown = 0f; private var drop = 0f
    private var t = 0.0; private var bellAge = 99.0; private var nextBell = 6.0

    private fun noise(): Float { seed = seed * 1_664_525 + 1_013_904_223; return seed.toFloat() / Int.MAX_VALUE }

    fun next(): Float {
        val dt = 1 / sr
        level += (gain - level) * 0.0005f
        var s = 0f
        when (layer) {
            SoundLayer.RAIN -> { val w = noise(); lp += (w - lp) * 0.35f; if (noise() > 0.9993f) drop = 0.9f; drop *= 0.994f; s = lp * 0.28f + w * drop * 0.25f }
            SoundLayer.CREEK -> {
                brown = (brown + noise() * 0.04f) * 0.995f; lp += (noise() - lp) * 0.12f
                val wobble = (0.6 + 0.4 * sin(t * 2 * PI * 0.31) * sin(t * 2 * PI * 0.07)).toFloat()
                s = (brown * 1.6f + lp * 0.18f) * wobble
            }
            SoundLayer.WIND -> { lp += (noise() - lp) * 0.02f; lp2 += (lp - lp2) * 0.05f; s = lp2 * 3.2f * (0.45f + 0.55f * max(0.0, sin(t * 2 * PI * 0.06)).toFloat()) }
            SoundLayer.CRICKETS -> {
                val cycle = t % 1.3; val pulse = cycle % 0.11
                s = if (cycle < 0.33 && pulse < 0.05) (sin(t * 2 * PI * 4700) * 0.12 * sin(PI * pulse / 0.05)).toFloat() else 0f
            }
            SoundLayer.BELLS -> {
                bellAge += dt; nextBell -= dt
                if (nextBell <= 0) { bellAge = 0.0; nextBell = 22 + abs(noise()) * 18.0 }
                if (bellAge < 9) {
                    val w = bellAge * 2 * PI * 392.0
                    s = ((sin(w) * exp(-bellAge / 2.6) * 0.5 + sin(w * 2) * exp(-bellAge / 1.8) * 0.25 +
                        sin(w * 2.76) * exp(-bellAge / 1.2) * 0.18 + sin(w * 5.4) * exp(-bellAge / 0.6) * 0.1) * 0.5).toFloat()
                }
            }
            SoundLayer.CHOIR -> {
                val breath = 0.75 + 0.25 * sin(t * 2 * PI * 0.09)
                val chord = sin(t * 2 * PI * 110) * 0.4 + sin(t * 2 * PI * 164.81) * 0.3 + sin(t * 2 * PI * 220.5) * 0.22 + sin(t * 2 * PI * 277.18) * 0.12
                lp += (chord.toFloat() - lp) * 0.2f; s = lp * breath.toFloat() * 0.32f
            }
        }
        t += dt
        return s * level
    }
}

/**
 * Places each sound left or right and near or far (equal-power stereo), with the wind slowly circling. Plays only
 * while its screen is open and the app is in front (it stops when the screen is left or the app goes to the
 * background), takes audio focus, ducks under a voice prompt and stops when other audio starts.
 */
object SpatialSanctuaryEngine {
    private const val SR = 44_100
    private val voices = SoundLayer.entries.associateWith { SoundVoice(it, SR.toDouble()) }
    val mix = mutableStateMapOf(SoundLayer.RAIN to 0.7f, SoundLayer.CREEK to 0.5f, SoundLayer.WIND to 0.3f,
        SoundLayer.CRICKETS to 0f, SoundLayer.BELLS to 0.4f, SoundLayer.CHOIR to 0.3f)
    var playing by mutableStateOf(false)
        private set
    /** Each start gets its own number; an older audio thread still winding down sees it isn't current and ends. */
    @Volatile private var generation = 0
    @Volatile private var master = 1f
    @Volatile private var pausedByFocus = false
    private var app: Context? = null
    private var focus: android.media.AudioFocusRequest? = null

    fun setLevel(l: SoundLayer, v: Float) { mix[l] = v; voices[l]?.gain = v * 0.9f }

    fun toggle(ctx: Context) = if (playing) stop() else start(ctx)

    private val focusListener = android.media.AudioManager.OnAudioFocusChangeListener { change ->
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        main.post {
            when (com.holysteps.app.audio.AmbiencePolicy.onFocusChange(change, playing && !pausedByFocus, pausedByFocus)) {
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.STOP -> stop()
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.PAUSE_FOR_NOW -> { pausedByFocus = true; master = 0f }
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.DUCK -> master = com.holysteps.app.audio.AmbiencePolicy.DUCK_LEVEL
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.RESTORE -> master = 1f
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.RESUME -> { pausedByFocus = false; master = 1f }
                com.holysteps.app.audio.AmbiencePolicy.FocusAction.NONE -> {}
            }
        }
    }

    private fun requestFocus(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val req = focus ?: android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setOnAudioFocusChangeListener(focusListener).setWillPauseWhenDucked(false).build().also { focus = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION") am.requestAudioFocus(focusListener, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun abandonFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) focus?.let { am.abandonAudioFocusRequest(it) }
            else @Suppress("DEPRECATION") am.abandonAudioFocus(focusListener)
        }
    }

    fun start(ctx: Context) {
        if (playing) return
        app = ctx.applicationContext
        // One player at a time: music, a Sanctuary session and sleep sounds stop first.
        com.holysteps.app.audio.MusicPlayer.stop()
        if (com.holysteps.app.audio.SanctuaryEngine.state.value.active) com.holysteps.app.audio.SanctuaryEngine.stop()
        requestFocus(ctx.applicationContext)
        SoundLayer.entries.forEach { voices[it]?.gain = (mix[it] ?: 0f) * 0.9f }
        master = 1f; pausedByFocus = false
        playing = true
        val gen = ++generation
        Thread({
            val min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(max(min, 8192) * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
            track.play()
            val frames = 1024
            val buf = ShortArray(frames * 2)
            val layers = SoundLayer.entries.toTypedArray()
            val vs = Array(layers.size) { voices.getValue(layers[it]) }
            val gl = FloatArray(layers.size); val gr = FloatArray(layers.size)
            var t = 0.0
            var level = 0f
            while (generation == gen) {
                // Equal-power pan per sound, worked out once a buffer; the wind slowly circles the listener.
                for (k in layers.indices) {
                    val pan = if (layers[k] == SoundLayer.WIND) cos(t * 2 * PI * 0.006).toFloat() else layers[k].pan
                    val ang = (pan + 1) * (PI / 4)
                    gl[k] = cos(ang).toFloat() / layers[k].distance; gr[k] = sin(ang).toFloat() / layers[k].distance
                }
                for (i in 0 until frames) {
                    level += (master - level) * 0.0008f     // ducks and restores glide instead of clicking
                    var l = 0f; var r = 0f
                    for (k in vs.indices) { val x = vs[k].next(); l += x * gl[k]; r += x * gr[k] }
                    buf[2 * i] = (l * level).coerceIn(-1f, 1f).times(32767).toInt().toShort()
                    buf[2 * i + 1] = (r * level).coerceIn(-1f, 1f).times(32767).toInt().toShort()
                }
                t += frames.toDouble() / SR
                track.write(buf, 0, buf.size)
            }
            runCatching { track.pause(); track.flush(); track.stop(); track.release() }
        }, "spatial-sanctuary").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    fun stop() {
        generation++
        playing = false
        pausedByFocus = false
        abandonFocus()
    }
}

@Composable
fun SpatialSanctuaryScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val paid = state.user.canUse(Feature.SANCTUARY_FULL)
    val ctx = LocalContext.current
    // Stops when the screen is left, and when the app goes to the background (nothing on screen would show it).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) SpatialSanctuaryEngine.stop() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); SpatialSanctuaryEngine.stop() }
    }
    DetailScreen("🕊️ FAITH", "Spatial Sanctuary",
        "A quiet place to pray, all around you. Best with headphones: rain above, a creek to one side, wind that moves and a far-off chapel bell.",
        PurplePrimary, onBack) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Button(onClick = { SpatialSanctuaryEngine.toggle(ctx) }, enabled = paid || SpatialSanctuaryEngine.playing,
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                Text(if (SpatialSanctuaryEngine.playing) "⏸ Pause" else if (paid) "▶ Enter the sanctuary" else "▶ Enter the sanctuary  " + Feature.SANCTUARY_FULL.lockLabel(), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            GlassCard(Modifier.fillMaxWidth()) {
                SoundLayer.entries.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                        Text(l.title, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.width(100.dp))
                        Slider(value = SpatialSanctuaryEngine.mix[l] ?: 0f, onValueChange = { SpatialSanctuaryEngine.setLevel(l, it) },
                            modifier = Modifier.weight(1f).semantics { contentDescription = "${l.title} volume" },
                            colors = SliderDefaults.colors(thumbColor = HarmonyGoldButton, activeTrackColor = HarmonyGoldButton))
                    }
                }
            }
            Text("Every sound is made live on this phone. Nothing is downloaded.", color = TextSubtle, fontSize = 12.sp)
        }
    }
}

// ─── Spirit & stress ─────────────────────────────────────────────────────────

private data class SpiritMood(val id: Int, val title: String, val valence: Double)

private val SPIRIT_MOODS = listOf(
    SpiritMood(0, "Heavy", -0.8), SpiritMood(1, "Unsettled", -0.35), SpiritMood(2, "Okay", 0.05),
    SpiritMood(3, "At peace", 0.55), SpiritMood(4, "Full of joy", 0.9),
)

/** The five-step scale as line icons: rain cloud, cloud, partly sunny, sun, sunrise (no sparkles). */
@Composable
private fun SpiritIcon(id: Int, tint: Color, size: androidx.compose.ui.unit.Dp) {
    val m = Modifier.size(size)
    when (id) {
        0 -> com.holysteps.app.ui.components.RainCloudIcon(tint, size)
        1 -> Icon(Icons.Outlined.Cloud, contentDescription = null, tint = tint, modifier = m)
        2 -> Icon(Icons.Outlined.FilterDrama, contentDescription = null, tint = tint, modifier = m)
        3 -> Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = tint, modifier = m)
        else -> Icon(Icons.Outlined.WbTwilight, contentDescription = null, tint = tint, modifier = m)
    }
}

/** How you feel after you pray, kept on this phone, and how mood and heart rate variability compare on prayer days. */
private object SpiritLog {
    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs("spirit_stress")
    fun log(ctx: Context, m: SpiritMood) {
        val day = java.time.LocalDate.now().toString()
        val p = prefs(ctx)
        val all = p.getString("log", "").orEmpty().split(';').filter { it.isNotBlank() && !it.startsWith("$day=") && it.substringBefore('=') >= java.time.LocalDate.now().minusDays(60).toString() }
        p.edit().putString("log", (all + "$day=${m.valence}").joinToString(";")).apply()
    }
    fun byDay(ctx: Context): Map<String, Double> = prefs(ctx).getString("log", "").orEmpty().split(';').mapNotNull {
        val k = it.substringBefore('=', ""); val v = it.substringAfter('=', "").toDoubleOrNull(); if (k.isBlank() || v == null) null else k to v
    }.toMap()
}

private data class Compare(val prayed: Double, val other: Double)

private fun compare(days: Map<String, Double>, faith: Set<String>): Compare? {
    val p = days.filterKeys { it in faith }.values; val o = days.filterKeys { it !in faith }.values
    return if (p.size >= 3 && o.size >= 3) Compare(p.average(), o.average()) else null
}

@Composable
fun SpiritStressCard(viewModel: AppViewModel, state: AppState) {
    val ctx = LocalContext.current
    var saved by remember { mutableStateOf<SpiritMood?>(null) }
    var moods by remember { mutableStateOf(SpiritLog.byDay(ctx)) }
    var hrv by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var hrvTick by remember { mutableStateOf(0) }
    var hrvAllowed by remember { mutableStateOf(true) }
    LaunchedEffect(hrvTick) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            hrvAllowed = runCatching { com.holysteps.app.health.HealthSync.hrvPermission().all { it in com.holysteps.app.health.HealthConnectReader.allGranted(ctx) } }.getOrDefault(true)
            hrv = runCatching { com.holysteps.app.health.HealthConnectReader.dailyHrv(ctx, 30) }.getOrNull().orEmpty()
        }
    }
    val faithDays = state.activeDays
    val start = java.time.LocalDate.now().minusDays(30).toString()
    val mood = compare(moods.filterKeys { it >= start }, faithDays)
    val heart = compare(hrv, faithDays)
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("Spirit & Stress", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        val s = saved
        if (s != null) Row(verticalAlignment = Alignment.CenterVertically) {
            SpiritIcon(s.id, GoldText, 20.dp)
            Spacer(Modifier.width(8.dp))
            Text("Saved: ${s.title}", color = GoldText, fontSize = 13.sp)
        }
        else {
            Text("How do you feel right now?", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                SPIRIT_MOODS.forEach { m ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) {
                        SpiritLog.log(ctx, m); saved = m; moods = SpiritLog.byDay(ctx)
                    }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        SpiritIcon(m.id, GoldText, 28.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(m.title, color = TextMuted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
        // Heart rate variability is asked for here, on its own, only when the person taps it.
        HrvFromHealthConnect(granted = hrvAllowed, onResult = { hrvTick++ })
        if (mood != null || heart != null) {
            Spacer(Modifier.height(10.dp))
            if (state.user.canUse(Feature.SANCTUARY_FULL)) {
                heart?.let { CompareRow("Heart rate variability", "%.0f ms".format(it.prayed), "%.0f ms".format(it.other), it.prayed > it.other) }
                mood?.let { m -> CompareRow("Mood", nearest(m.prayed), nearest(m.other), m.prayed > m.other) }
                Text("Days you prayed or read the Bible, against the other days, over the last 30 days. Higher HRV usually means less stress.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            } else {
                Text("See how prayer days compare with the Faith plan", color = GoldText, fontSize = 12.sp,
                    modifier = Modifier.clickable { viewModel.showPaywall(PaywallReason.SANCTUARY) }.padding(vertical = 6.dp))
            }
        }
    }
}

private fun nearest(v: Double) = SPIRIT_MOODS.minBy { abs(it.valence - v) }.title

@Composable
private fun CompareRow(title: String, prayed: String, other: String, better: Boolean) {
    Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) { Text("Prayer days", color = TextMuted, fontSize = 11.sp); Text(prayed, color = if (better) GoldText else TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        Column(horizontalAlignment = Alignment.End) { Text("Other days", color = TextMuted, fontSize = 11.sp); Text(other, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}
