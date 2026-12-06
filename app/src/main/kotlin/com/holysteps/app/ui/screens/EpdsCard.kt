package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Epds
import com.holysteps.app.ui.theme.*

private val EpdsRose = Color(0xFFF472B6)

/** The real EPDS (10 items, with credit), private on the phone. Item 10 above "Never" always shows the crisis card. */
@Composable
fun EpdsCard(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    Epds.version.collectAsState().value
    val checks = Epds.checks(ctx)
    var open by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf<Epds.Check?>(null) }
    val last = justSaved ?: checks.lastOrNull()
    if (open) EpdsDialog(onDone = { c -> Epds.save(ctx, c); justSaved = c; open = false }, onDismiss = { open = false })

    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)) {
        Text("Edinburgh check-in (EPDS)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text("10 questions about the past 7 days, the scale many doctors and midwives use after a birth. Private, on your phone.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        last?.let { c ->
            val b = Epds.band(c.total)
            Spacer(Modifier.height(10.dp))
            Text("${c.date} · ${c.total} of 30 · ${b.headline}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(b.advice, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            Text("A screening, not a diagnosis.", color = TextMuted, fontSize = 11.sp)
            if (c.selfHarm) {
                Spacer(Modifier.height(8.dp))
                com.holysteps.app.ui.components.CrisisCard(onSafetyPlan = { onNavigate(com.holysteps.app.data.CrisisWords.SAFETY_PLAN_ROUTE) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { open = true }, colors = ButtonDefaults.buttonColors(containerColor = EpdsRose)) {
                Text(if (last == null) "Start EPDS" else "Take it again", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            if (checks.isNotEmpty()) TextButton(onClick = { Epds.clear(ctx); justSaved = null }) { Text("Delete", color = TextMuted, fontSize = 12.sp) }
        }
        Text(Epds.CREDIT, color = TextMuted, fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun EpdsDialog(onDone: (Epds.Check) -> Unit, onDismiss: () -> Unit) {
    val choices = remember { mutableStateListOf<Int>().apply { repeat(Epds.ITEMS.size) { add(-1) } } }
    var index by remember { mutableIntStateOf(0) }
    val item = Epds.ITEMS[index]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Question ${index + 1} of ${Epds.ITEMS.size}", color = TextMuted, fontSize = 12.sp)
                if (index == 0) Text(Epds.INTRO, fontSize = 13.sp, lineHeight = 18.sp)
                else Text("In the past 7 days:", fontSize = 14.sp)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(item.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
                Spacer(Modifier.height(8.dp))
                item.answers.forEachIndexed { i, a ->
                    val on = choices[index] == i
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (on) EpdsRose.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { choices[index] = i }.padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = on, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(a, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = choices[index] >= 0, onClick = {
                if (index < Epds.ITEMS.lastIndex) index++
                else onDone(Epds.Check(java.time.LocalDate.now().toString(), choices.toList()))
            }) { Text(if (index < Epds.ITEMS.lastIndex) "Next" else "See result") }
        },
        dismissButton = { TextButton(onClick = { if (index > 0) index-- else onDismiss() }) { Text(if (index > 0) "Back" else "Cancel") } },
    )
}
