package com.holysteps.app.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text

/**
 * Today's moment on the watch: a prayer with "Amen" when the phone's Faith in Fitness is Full, otherwise a short move
 * with "Done". Marking it done refreshes the complication and tile.
 */
class PrayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        var faith by mutableStateOf(WearFaith.faith(this))
        var lang by mutableStateOf(WearFaith.lang(this))
        NudgeReceiver.sync(this)
        // The phone may have changed the setting while the watch was off: ask the Data Layer for the latest.
        WearFaith.refresh(this) { faith = WearFaith.faith(this); lang = WearFaith.lang(this); Surfaces.refresh(this) }
        setContent {
            MaterialTheme {
                var slot by remember { mutableStateOf(Prayers.current(this)) }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val s = slot
                    if (s == null) {
                        Text(Prayers.Words.allDone(faith, lang), textAlign = TextAlign.Center, fontSize = 15.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(Prayers.lineOfDay(faith, lang), textAlign = TextAlign.Center, fontSize = 12.sp, color = Color(0xFFFDE68A))
                    } else {
                        Text(Prayers.name(s, faith, lang), color = Color(0xFFFBBF24), fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(Prayers.text(s, faith, lang), textAlign = TextAlign.Center, fontSize = 15.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            Prayers.markDone(this@PrayActivity, s.key)
                            Surfaces.refresh(this@PrayActivity)
                            slot = Prayers.current(this@PrayActivity)
                        }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFFBBF24))) { Text(Prayers.Words.button(faith, lang), color = Color.Black) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { startActivity(android.content.Intent(this@PrayActivity, BreatheActivity::class.java)) },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(WearExtras.BREATHE.of(lang), fontSize = 13.sp) }
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { startActivity(android.content.Intent(this@PrayActivity, WorkoutActivity::class.java)) },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(WearExtras.WORKOUT.of(lang), fontSize = 13.sp) }
                    Spacer(Modifier.height(10.dp))
                    Text(Prayers.Words.today(Prayers.done(this@PrayActivity).size, lang), fontSize = 11.sp, color = Color.LightGray)
                }
            }
        }
    }
}
