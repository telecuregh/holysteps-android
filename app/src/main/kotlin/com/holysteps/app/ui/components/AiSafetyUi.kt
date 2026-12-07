package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.AiHealthContext
import com.holysteps.app.data.CrisisLine
import com.holysteps.app.data.CrisisWords
import com.holysteps.app.ui.theme.*

private val CrisisRed = Color(0xFFEF4444)

/** "AI, not a person. Not therapy or medical advice." Shown on every AI chat surface. */
@Composable
fun AiNotAPersonLabel(modifier: Modifier = Modifier) {
    Text(
        AiHealthContext.AI_LABEL, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(NeutralOverlay(0.08f)).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * The local crisis card: shown on the phone (no AI) when a chat message, journal entry or community post/comment has
 * crisis words, and for any screening answer about self-harm. Reviewed countries get their official emergency number
 * offline; unknown countries get an empty dialer and the international country directory.
 * [onSafetyPlan] opens the safety plan (null hides that button).
 */
@Composable
fun CrisisCard(modifier: Modifier = Modifier, onSafetyPlan: (() -> Unit)?) {
    val ctx = LocalContext.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CrisisRed.copy(alpha = 0.12f))
            .border(1.dp, CrisisRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(14.dp)
    ) {
        Text(CrisisWords.TITLE, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(CrisisWords.ACT_NOW, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(CrisisWords.TRUSTED, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        CrisisButton("📞 ${CrisisLine.callLabel(ctx)}", filled = true) { CrisisLine.openDialer(ctx) }
        Text(CrisisLine.supportText(ctx), color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(8.dp))
        // A directory of crisis lines by country: the app itself never names a hotline or a number.
        CrisisButton(CrisisWords.FIND_HELPLINE, filled = false) { openHelplineDirectory(ctx) }
        Text(CrisisWords.FIND_HELPLINE_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
        if (onSafetyPlan != null) {
            Spacer(Modifier.height(8.dp))
            CrisisButton(CrisisWords.SAFETY_PLAN, filled = false, onClick = onSafetyPlan)
        }
    }
}

private fun openHelplineDirectory(ctx: android.content.Context) {
    runCatching {
        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(CrisisLine.DIRECTORY))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * The private crisis card for a community post or comment with crisis words (Testimony Wall, Cycle Circles). It shows
 * before anything is posted and before any plan check, for free and paid users alike. Nothing is shared unless the
 * person taps [onShare]; [onSafetyPlan] and [onDismiss] post nothing.
 */
@Composable
fun CommunityCrisisDialog(onShare: () -> Unit, onSafetyPlan: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface)
                .verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            CrisisCard(onSafetyPlan = onSafetyPlan)
            Spacer(Modifier.height(12.dp))
            Text(CrisisWords.COMMUNITY_HELD, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(CrisisWords.COMMUNITY_NOT_NOW) }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text(CrisisWords.COMMUNITY_SHARE, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun CrisisButton(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp).clip(RoundedCornerShape(10.dp))
            .background(if (filled) CrisisRed else CrisisRed.copy(alpha = 0.10f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (filled) Color.White else TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

/** The "Use my health info in coaching" switch for Settings. Turning it on opens [AiHealthConsentDialog] first. */
@Composable
fun AiHealthContextSwitch(on: Boolean, aiOn: Boolean, onChange: (Boolean) -> Unit) {
    var asking by remember { mutableStateOf(false) }
    if (asking) AiHealthConsentDialog(onAllow = { asking = false; onChange(true) }, onDismiss = { asking = false })
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .clickable(enabled = aiOn) { if (on) onChange(false) else asking = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(AiHealthContext.CONSENT_TITLE, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    !aiOn -> "Smart features are off, so nothing is sent."
                    on -> "On: your cycle, mood check-ins, stressors, journal and prayer text and ring numbers go with AI requests. Tap to turn off."
                    else -> "Off: no health details go to the AI service."
                }, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        Switch(checked = on && aiOn, enabled = aiOn, onCheckedChange = { if (it) asking = true else onChange(false) })
    }
}

/** The separate consent screen: says exactly what would be sent, and that it can be turned off any time. */
@Composable
fun AiHealthConsentDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface)
                .verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Text(AiHealthContext.CONSENT_TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(10.dp))
            Text(AiHealthContext.CONSENT_INTRO, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            AiHealthContext.SENT_ITEMS.forEach {
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.width(16.dp))
                    Text(it, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(AiHealthContext.CONSENT_PROVIDER_NOTE, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(AiHealthContext.CONSENT_OFF_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Not now") }
                Button(onClick = onAllow, modifier = Modifier.weight(1f)) { Text("Turn on") }
            }
        }
    }
}
