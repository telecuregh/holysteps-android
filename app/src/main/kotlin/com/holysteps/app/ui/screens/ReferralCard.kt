package com.holysteps.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Referral
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.QrCodeImage
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * "Give 30 days, get 30 days" (Profile): this account's referral link to share, with a QR code to show in person, how
 * many friends joined, and a box for a friend's code. The server (growth.ts) decides everything: who qualifies, the
 * number of days, the monthly cap, and that a reward waits until the friend has really used the app. Nothing shows when
 * the program is off, the account isn't signed in, or the server can't be reached.
 */
@Composable
internal fun ReferralCard(signedIn: Boolean, modifier: Modifier = Modifier, onOpenFamily: (() -> Unit)? = null) {
    if (!signedIn) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<Referral.Info?>(null) }
    LaunchedEffect(Unit) { info = Referral.info() }
    val i = info?.takeIf { it.enabled } ?: return
    var showQr by rememberSaveable { mutableStateOf(false) }
    var entering by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    SectionHeader("Invite a friend")
    GlassCard(modifier = modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = HarmonyGoldButton) {
        Text(tr("Give {0} days, get {0} days").replace("{0}", "${i.days}"), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("Share your link. A friend who joins with it gets {0} days of Complete, and you get {0} days too once they've used HolySteps for a few days.")
                .replace("{0}", "${i.days}"),
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Your code"), color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(i.code, color = GoldText, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
        if (i.friendsJoined > 0 || i.rewardsPending > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append(tr("Friends joined: {0}").replace("{0}", "${i.friendsJoined}"))
                    if (i.rewardsPending > 0) append(" · ").append(tr("Waiting: {0}").replace("{0}", "${i.rewardsPending}"))
                    if (i.cap > 0) append(" · ").append(tr("Rewards this month: {0} of {1}").replace("{0}", "${i.rewardsThisMonth}").replace("{1}", "${i.cap}"))
                },
                color = TextMuted, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                runCatching {
                    // With My Faith Family on, the shared link is the family link carrying the same referral ref, so the
                    // reward works exactly as before (TREE-CONTRACT §8.1); a fresh family token for each share.
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Referral.familyShareText(i, com.holysteps.app.data.FaithFamily.mint("family")))
                    ctx.startActivity(Intent.createChooser(send, tr("Share my link")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text("Share my link", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        Row {
            TextButton(onClick = { showQr = !showQr }, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text(if (showQr) "Hide QR code" else "Show QR code", color = GoldText, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { entering = !entering; result = null }, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text("Have a friend's code?", color = GoldText, fontSize = 13.sp)
            }
        }
        if (showQr) {
            val qrLink = remember { Referral.familyLink(i, com.holysteps.app.data.FaithFamily.mint("family")) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrCodeImage(qrLink, sizeDp = 180.dp) }
            Spacer(Modifier.height(4.dp))
            Text(qrLink.removePrefix("https://").substringBefore("&").substringBefore("#"), color = TextMuted, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        if (entering) {
            Spacer(Modifier.height(4.dp))
            Text("For a new account: enter the code a friend gave you.", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = typed, onValueChange = { typed = Referral.cleanCode(it) }, singleLine = true,
                    placeholder = { Text("Code", color = TextMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    enabled = !busy && typed.length >= 4,
                    onClick = {
                        busy = true
                        scope.launch {
                            val r = Referral.redeem(typed)
                            result = if (r.ok) tr("Done! {0} days of Complete are on your account.").replace("{0}", "${r.days}") else r.message
                            if (r.ok) typed = ""
                            busy = false
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) { Text(if (busy) "Checking…" else "Apply", color = GoldText, fontWeight = FontWeight.Bold) }
            }
            result?.let { Text(it, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        }
        if (onOpenFamily != null && com.holysteps.app.data.FaithFamily.active()) {
            TextButton(onClick = onOpenFamily, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text("See your faith family", color = GoldText, fontSize = 13.sp)
            }
        }
    }
}
