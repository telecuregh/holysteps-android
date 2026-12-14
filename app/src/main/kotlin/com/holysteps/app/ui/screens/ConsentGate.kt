package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
 * What the consent screen says about age (QA2 Dec 10). A teen comes here after the age gate put them in Teen Mode, and
 * Android still told them "HolySteps is for adults 18 and older" and made "I agree" confirm they were at least 18. The
 * teen wording is iOS's (Legal.teenAgreeLine, legal drafts §3.1), word for word.
 */
object ConsentWords {
    const val ADULT_AGE = "HolySteps is for adults 18 and older."
    const val TEEN_MODE = "Teen Mode has no community features, AI chat, location sharing or website purchases, and you don't need an account."
    const val AGREE = "By tapping “I agree” you confirm you are at least 18 years old and accept the Terms of Service and Privacy Policy."
    const val TEEN_AGREE = "By tapping “I agree” you confirm you are 13 to 17, will use HolySteps in Teen Mode, and accept the Terms of Service and Privacy Policy. If a parent or guardian lets you use HolySteps, they agree to these Terms for you."

    fun bullets(teen: Boolean): List<String> = listOf(
        if (teen) TEEN_MODE else ADULT_AGE,
        "You can delete your account and its data from Profile at any time.",
        "HolySteps is a wellness companion with optional faith content, not medical care or a crisis service."
    )

    fun agreeLine(teen: Boolean): String = if (teen) TEEN_AGREE else AGREE
}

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
        // A teen (13–17) reaches this after the age gate: never ask them to confirm they are 18 (legal drafts §3.1, as iOS).
        val teen = com.holysteps.app.data.TeenMode.isTeen
        ConsentWords.bullets(teen).forEach {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text("•", color = PurpleText, fontSize = 15.sp, modifier = Modifier.padding(end = 10.dp))
                Text(it, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        // Health information is its own notice, apart from accepting the Terms: agreeing to the Terms is not consent to
        // share health data (Washington's My Health My Data Act and similar laws). Each feature that would send health
        // information off the phone asks for its own consent when it is first used.
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(14.dp)
        ) {
            Text("Your health information", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Health information you log, such as cycle, pregnancy, mood, sleep and activity, is used on this phone to run the features you ask for. " +
                    "Agreeing to the Terms doesn't let us share it: anything that would send it off your phone asks you separately first, and you can say no.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = { reading = LegalDoc.TERMS }, modifier = Modifier.fillMaxWidth()) { Text("Read the Terms of Service") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { reading = LegalDoc.PRIVACY }, modifier = Modifier.fillMaxWidth()) { Text("Read the Privacy Policy") }
        Spacer(Modifier.height(22.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("I agree", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        Text(
            ConsentWords.agreeLine(teen),
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center
        )
        TextButton(onClick = onClose) { Text("Close app", color = TextMuted) }
        Spacer(Modifier.height(40.dp))
    }
}
