package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.LegalDoc
import com.holysteps.app.data.LegalText
import com.holysteps.app.ui.theme.*

/**
 * Shown before anything else until the current Terms of Service and Privacy Policy have been accepted, and again whenever
 * either is updated ([LegalText.VERSION] changes). Both documents can be read in full from here.
 */
@Composable
fun ConsentGate(onAccept: () -> Unit, onClose: () -> Unit) {
    var reading by remember { mutableStateOf<LegalDoc?>(null) }
    reading?.let { LegalScreen(doc = it, onBack = { reading = null }); return }

    Column(
        Modifier.fillMaxSize().background(BgDark).padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(72.dp))
        Text("👣", fontSize = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text("Before you begin", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Please read and accept the HolySteps Terms of Service and Privacy Policy. Updated ${LegalText.LAST_UPDATED}.",
            color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        listOf(
            "Your health, cycle, journal and Freedom information stays on your phone unless you choose to share it.",
            "You can delete your account and its data from Profile at any time.",
            "HolySteps is a wellness companion with optional faith content, not medical care or a crisis service."
        ).forEach {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text("•", color = PurpleText, fontSize = 15.sp, modifier = Modifier.padding(end = 10.dp))
                Text(it, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = { reading = LegalDoc.TERMS }, modifier = Modifier.fillMaxWidth()) { Text("Read the Terms of Service") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { reading = LegalDoc.PRIVACY }, modifier = Modifier.fillMaxWidth()) { Text("Read the Privacy Policy") }
        Spacer(Modifier.height(22.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("I agree", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        Text(
            "By tapping “I agree” you confirm you are at least 18 years old, accept both documents, and agree that HolySteps may collect the health information you choose to log (such as cycle, pregnancy, mood and activity) to run the features you use, as described in the Consumer Health Data section of the Privacy Policy. You can withdraw this at any time by deleting the data or your account.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center
        )
        TextButton(onClick = onClose) { Text("Close app", color = TextMuted) }
        Spacer(Modifier.height(40.dp))
    }
}
