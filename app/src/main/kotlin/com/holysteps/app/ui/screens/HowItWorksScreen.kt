package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Explainers
import com.holysteps.app.data.LocalContentMode
import com.holysteps.app.ui.components.ExplainerBody
import com.holysteps.app.ui.theme.*

/** Every feature explained in one place (Profile → How HolySteps works). */
@Composable
fun HowItWorksScreen(onBack: () -> Unit) {
    val mode = LocalContentMode.current
    var open by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
                Column {
                    Text("How HolySteps works", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Tap any feature to see what it's for and who can see what.", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        items(Explainers.allFor(mode), key = { it.id }) { e ->
            val expanded = open == e.id
            Column(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgCard)
                    .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp))
                    .clickable { open = if (expanded) null else e.id }.padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(e.emoji, fontSize = 22.sp)
                    Column(Modifier.weight(1f)) {
                        Text(e.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (!expanded) Text(e.what, color = TextMuted, fontSize = 12.sp, maxLines = 2)
                    }
                    Text(if (expanded) "⌃" else "⌄", color = TextMuted, fontSize = 18.sp)
                }
                if (expanded) { Spacer(Modifier.height(12.dp)); ExplainerBody(e) }
            }
        }
    }
}
