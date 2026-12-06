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
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.tiles.TileService
import android.content.ComponentName

/** Pray on the watch: the current prayer, then "Amen" marks it done (and refreshes the complication and tile). */
class PrayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NudgeReceiver.schedule(this)
        setContent {
            MaterialTheme {
                var slot by remember { mutableStateOf(Prayers.current(this)) }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val s = slot
                    if (s == null) {
                        Text("🙏 All four prayers done today", textAlign = TextAlign.Center, fontSize = 15.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(Prayers.verseOfDay(), textAlign = TextAlign.Center, fontSize = 12.sp, color = Color(0xFFFDE68A))
                    } else {
                        Text("${s.name} prayer", color = Color(0xFFFBBF24), fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(s.text, textAlign = TextAlign.Center, fontSize = 15.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            Prayers.markDone(this@PrayActivity, s.name)
                            refreshSurfaces()
                            slot = Prayers.current(this@PrayActivity)
                        }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFFBBF24))) { Text("Amen", color = Color.Black) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { startActivity(android.content.Intent(this@PrayActivity, BreatheActivity::class.java)) }) { Text("Breathe", fontSize = 13.sp) }
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { startActivity(android.content.Intent(this@PrayActivity, WorkoutActivity::class.java)) }) { Text("Workout", fontSize = 13.sp) }
                    Spacer(Modifier.height(10.dp))
                    Text("${Prayers.done(this@PrayActivity).size} of 4 today", fontSize = 11.sp, color = Color.LightGray)
                }
            }
        }
    }

    private fun refreshSurfaces() {
        runCatching { ComplicationDataSourceUpdateRequester.create(this, ComponentName(this, PrayerComplicationService::class.java)).requestUpdateAll() }
        runCatching { TileService.getUpdater(this).requestUpdate(HolyTileService::class.java) }
    }
}
