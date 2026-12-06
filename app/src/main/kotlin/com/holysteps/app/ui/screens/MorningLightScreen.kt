package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale

private val Sun = Color(0xFFFCD34D)

/** Morning light: the light sensor shows how bright it is and how long to stay out; the ring or watch shows if it helps sleep. */
@Composable
fun MorningLightScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val today = todayString()
    val done = today in state.morningLightDays
    val sm = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val light = remember { sm?.getDefaultSensor(Sensor.TYPE_LIGHT) }
    var lux by remember { mutableFloatStateOf(-1f) }
    DisposableEffect(light) {
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { lux = e.values[0] }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (light != null) sm?.registerListener(l, light, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm?.unregisterListener(l) }
    }
    val level = if (lux >= 0) MorningLight.levelFor(lux) else null
    var timerLeft by remember { mutableIntStateOf(-1) }
    LaunchedEffect(timerLeft > 0) {
        while (timerLeft > 0) { delay(1000); timerLeft-- }
        if (timerLeft == 0) { viewModel.noteMorningLight(); timerLeft = -1 }
    }
    val streak = MorningLight.streak(state.morningLightDays, today)
    val wear = state.wearForInsights()
    val insight = remember(wear, state.morningLightDays) {
        wear?.let { SleepLibrary.insight(it.sleepByDay, MorningLight.wakeDaysAfter(state.morningLightDays), today) }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Box(Modifier.fillMaxWidth().background(headerBrush(Brush.verticalGradient(listOf(Color(0xFF3B2A06), BgDark)))).padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Column {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(6.dp))
                Text("☀️ MORNING LIGHT", color = Sun, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(if (faith) "Greet the morning" else "Get your morning light", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text(
                    "Daylight soon after you wake sets your body clock, so you feel more awake now and sleep comes easier tonight." +
                        (if (faith) " \"This is the day the Lord has made\" (Psalm 118:24)." else ""),
                    color = Color(0xFFFEF3C7), fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }

        GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Sun.copy(alpha = 0.08f)) {
            if (light == null) {
                Text("This phone can't measure light, so go by eye: about 10 minutes in sun, 30 on a cloudy day.", color = TextSecondary, fontSize = 13.sp)
            } else {
                Text("Point the top of your phone at the sky (not at the sun).", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (level == null) "Reading the light…" else "${level.emoji} ${level.label} · ${"%,.0f".format(Locale.US, lux)} lux",
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                level?.let { Text(it.advice, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp)) }
            }
            Spacer(Modifier.height(12.dp))
            when {
                done -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✓ Morning light done today" + (if (streak > 1) " · $streak mornings in a row" else ""), color = Sun, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("Undo", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.unnoteMorningLight() }.padding(10.dp))
                }
                timerLeft > 0 -> {
                    Text("Stay out: ${timerLeft / 60}:${"%02d".format(Locale.US, timerLeft % 60)}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Walking counts too. Stop anytime", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { timerLeft = -1 }.padding(vertical = 4.dp))
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val mins = (level?.minutes?.takeIf { it > 0 }) ?: 20
                    LightPill("Start $mins minutes outside") { timerLeft = mins * 60 }
                    Text("I already did", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.noteMorningLight() }.padding(10.dp))
                }
            }
        }

        GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
            Text("⌚ Does it help you sleep?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    insight != null && insight.diffMin >= 10 -> "After mornings with light you slept ${hoursMinutes(insight.withMin)}, about ${insight.diffMin} minutes more than other nights."
                    insight != null -> "After mornings with light you slept ${hoursMinutes(insight.withMin)}, compared with ${hoursMinutes(insight.withoutMin)} on other nights."
                    wear != null -> "Get morning light on a few days and your ring or watch will show whether you sleep better after them."
                    else -> "Connect a ring or watch to see whether you sleep better after mornings with light."
                },
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            if (wear == null) Text("Connect a ring or watch ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).clickable { onNavigate("health_connect") }.padding(vertical = 4.dp))
        }
    }
}

@Composable
private fun LightPill(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(22.dp)).background(Sun).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(label, color = Color(0xFF422006), fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
