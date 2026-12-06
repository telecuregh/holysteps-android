package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.blocker.*
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*
import java.text.DateFormat
import java.util.Date

// ═══════════════════════════════════════════════════════════════════════════════
// Site blocking: a private, on-phone filter for the names of sites (see DnsVpnService). The screen is plain about what
// it can and cannot do, and about the wait on turning protection down, which is there for the hard night.
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun FreedomSiteBlockScreen(onBack: () -> Unit) {
    FreedomGate(onBack = onBack) { fs -> SiteBlockContent(fs, onBack) }
}

@Composable
private fun SBTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SBBullet(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("•", color = PurpleText, fontSize = 14.sp, modifier = Modifier.width(14.dp))
        Text(text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun SBAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(PurplePrimary.copy(alpha = if (enabled) 0.14f else 0.05f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(label, color = if (enabled) PurpleText else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun SBSwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = accentTrack(PurplePrimary)))
    }
}

private fun BlockEdit.describe(): String = when (this) {
    is BlockEdit.Master -> if (on) "Turn site blocking on" else "Turn site blocking off"
    is BlockEdit.Flag -> "Turn ${flag.label.lowercase()} ${if (on) "on" else "off"}"
    is BlockEdit.AddCustom -> "Block $name"
    is BlockEdit.RemoveCustom -> "Stop blocking $name"
    is BlockEdit.AddAllowed -> "Always allow $name"
    is BlockEdit.RemoveAllowed -> "Stop allowing $name"
    is BlockEdit.Delay -> "Change the waiting time to ${waitLabel(minutes)}"
    is BlockEdit.Resolver -> "Use ${choice.label} to look up sites"
}

private fun waitLabel(min: Int) = if (min < 60) "$min min" else "${min / 60} h"

private fun BlockReason.label() = when (this) {
    BlockReason.ADULT -> "Adult site"
    BlockReason.GAMBLING -> "Gambling site"
    BlockReason.CUSTOM -> "Your list"
    BlockReason.LOOPHOLE -> "Loophole"
}

@Composable
private fun SiteBlockContent(fs: FreedomState, onBack: () -> Unit) {
    val context = LocalContext.current
    val s = fs.block
    val running by DnsVpnService.running.collectAsState()
    val now = rememberNow()
    // A clock that also moves each second while a change is counting down would be noisy; once a minute is enough.
    var message by remember { mutableStateOf("") }
    var customInput by rememberSaveable { mutableStateOf("") }
    var allowInput by rememberSaveable { mutableStateOf("") }
    var consentFailed by remember { mutableStateOf(false) }
    val status = SiteBlocker.status(s, running)

    /** Runs an edit through the waiting-period rules and saves the outcome. */
    fun edit(e: BlockEdit) {
        val at = System.currentTimeMillis()
        val r = FreedomStore.updateReturning { st ->
            val result = st.block.request(e, at)
            st.copy(block = result.settings) to result
        }
        message = when (r) {
            is EditResult.Applied -> ""
            is EditResult.Waiting -> "Started. You can confirm this in ${minutesLeft(r.change.readyMs - at)}, and you'll then have $CONFIRM_WINDOW_MIN minutes to do it."
            is EditResult.Refused -> r.why
            null -> "Still loading. Try again in a moment."
        }
        if (r is EditResult.Applied && e is BlockEdit.Master && !e.on) SiteBlocker.turnedOff(context)
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) { consentFailed = false; SiteBlocker.turnOn(context) } else consentFailed = true
    }
    fun turnOn() {
        val intent = SiteBlocker.consentIntent(context)
        if (intent == null) SiteBlocker.turnOn(context) else consent.launch(intent)
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        FreedomTopBar("Site blocking", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SaveFailedNotice()

            if (status == FilterStatus.UNAVAILABLE) {
                FCard {
                    SBTitle("Not in this version")
                    Text(
                        "Google Play only allows the VPN permission for apps whose main job is a VPN, so site blocking isn't part of the Google Play version of HolySteps. The version you download directly from HolySteps includes it.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
                return@Column
            }

            Text(
                "Make the sites that pull you under harder to reach, on this phone. It's a safety net for a hard moment, not a lock.",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )

            // ── Status ──
            FCard {
                SBTitle(
                    when (status) {
                        FilterStatus.RUNNING -> "On and protecting"
                        FilterStatus.STOPPED -> "Turned on, but not running"
                        else -> "Off"
                    }
                )
                when (status) {
                    FilterStatus.RUNNING -> Text(
                        if (s.blockedTotal > 0) "${s.blockedTotal} attempts stopped so far." else "Nothing has needed stopping yet.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    FilterStatus.STOPPED -> Text(
                        if (s.revoked) "Android stopped it${if (s.revokedMs > 0) " on ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.revokedMs))}" else ""}, for example because another VPN app took over or the permission was removed. Turn it back on to protect this phone again."
                        else "The filter has stopped and hasn't been brought back yet. Turn it back on to protect this phone again.",
                        color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    else -> Text("Nothing is being blocked. Choose what to block below, then turn it on.", color = TextMuted, fontSize = 13.sp)
                }
                if (consentFailed) {
                    Spacer(Modifier.height(6.dp))
                    Text("Android needs your OK for the filter to work. Nothing was turned on.", color = SlipAmber, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (status) {
                        FilterStatus.OFF, FilterStatus.STOPPED -> SBAction(if (status == FilterStatus.OFF) "Turn on" else "Turn back on") { turnOn() }
                        else -> Unit
                    }
                    if (status == FilterStatus.RUNNING || status == FilterStatus.STOPPED) {
                        val waiting = s.pending?.edit == BlockEdit.Master(false)
                        if (!waiting) SBAction("Turn off") { edit(BlockEdit.Master(false)) }
                    }
                }
            }

            // ── A change that is waiting ──
            s.expire(now).pending?.let { p ->
                FCard {
                    SBTitle("A change is waiting")
                    Text(p.edit.describe(), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    val ready = p.isReady(now)
                    Text(
                        if (ready) "Ready. Confirm within ${minutesLeft(p.expiresMs - now)} or it will be dropped."
                        else "You asked for this on purpose, and the wait is there for the hard night. You can confirm in ${minutesLeft(p.readyMs - now)}.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SBAction("Confirm", enabled = ready) {
                            val at = System.currentTimeMillis()
                            val before = FreedomStore.state.value.block
                            val r = FreedomStore.updateReturning { st ->
                                val result = st.block.confirmPending(at)
                                st.copy(block = result.settings) to result
                            }
                            message = (r as? EditResult.Refused)?.why ?: ""
                            if (r is EditResult.Applied && before.pending?.edit == BlockEdit.Master(false)) SiteBlocker.turnedOff(context)
                        }
                        SBAction("Cancel it") { FreedomStore.update { it.copy(block = it.block.cancelPending()) }; message = "" }
                    }
                }
            }
            if (message.isNotBlank()) Text(message, color = PurpleText, fontSize = 13.sp, lineHeight = 19.sp)

            // ── What to block ──
            FCard {
                SBTitle("What to block")
                SBSwitchRow("Adult sites", "A built-in list of well-known sites, plus names that are clearly adult. The resolver below catches many more.", s.adult) { edit(BlockEdit.Flag(BlockFlag.ADULT, it)) }
                SBSwitchRow("Gambling sites", "Sportsbooks, casinos, poker and slots.", s.gambling) { edit(BlockEdit.Flag(BlockFlag.GAMBLING, it)) }
                SBSwitchRow("Safe search", "Google, Bing and DuckDuckGo return only filtered results.", s.safeSearch) { edit(BlockEdit.Flag(BlockFlag.SAFE_SEARCH, it)) }
                SBSwitchRow("Restricted YouTube", "Uses YouTube's own restricted mode.", s.youtubeRestricted) { edit(BlockEdit.Flag(BlockFlag.YOUTUBE, it)) }
                SBSwitchRow("Close loopholes", "Blocks the private-DNS addresses a browser could use to skip the filter.", s.closeLoopholes) { edit(BlockEdit.Flag(BlockFlag.LOOPHOLES, it)) }
                Text(
                    "Turning something on happens at once. Turning something off waits ${waitLabel(s.delayMin)}.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }

            // ── Your own list ──
            FCard {
                SBTitle("Your own list")
                Text("Add any site you want gone, such as a forum, a video site or an app's web address. Blocking a site blocks everything under it.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                FreedomField(customInput, { customInput = it.take(120) }, "Site to block", "example.com")
                Spacer(Modifier.height(8.dp))
                SBAction("Add") {
                    val n = normalizeDomain(customInput)
                    if (n == null) message = "That doesn't look like a site name. Try something like example.com."
                    else { edit(BlockEdit.AddCustom(n)); if (n in FreedomStore.state.value.block.custom) customInput = "" }
                }
                s.custom.sorted().forEach { name ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        SBAction("Remove") { edit(BlockEdit.RemoveCustom(name)) }
                    }
                }
            }

            // ── Blocked by mistake ──
            FCard {
                SBTitle("Blocked by mistake?")
                Text("Lists are never perfect. Allow a site here and it always works, even if it's on a list. Because that weakens the filter, it waits like turning something off.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                FreedomField(allowInput, { allowInput = it.take(120) }, "Site to allow", "example.com")
                Spacer(Modifier.height(8.dp))
                SBAction("Allow") {
                    val n = normalizeDomain(allowInput)
                    if (n == null) message = "That doesn't look like a site name. Try something like example.com."
                    else { edit(BlockEdit.AddAllowed(n)); allowInput = "" }
                }
                s.allowed.sorted().forEach { name ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        SBAction("Remove") { edit(BlockEdit.RemoveAllowed(name)) }
                    }
                }
            }

            // ── Resolver ──
            FCard {
                SBTitle("Who looks up sites for you")
                Text("Your phone asks a resolver for a site's address. Whichever you choose sees the names your phone looks up, and nothing else.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResolverChoice.entries.forEach { r -> ChoiceChip(r.label, s.resolver == r) { if (s.resolver != r) edit(BlockEdit.Resolver(r)) } }
                }
                Text(s.resolver.detail, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
            }

            // ── Waiting time ──
            FCard {
                SBTitle("Waiting time")
                Text("How long you wait before turning protection down. A longer wait gives a hard moment time to pass. You can make it longer at any time, but shortening it waits too.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DELAY_OPTIONS_MIN.forEach { m -> ChoiceChip(waitLabel(m), s.delayMin == m) { if (s.delayMin != m) edit(BlockEdit.Delay(m)) } }
                }
            }

            // ── Recent ──
            if (s.log.isNotEmpty()) {
                FCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { SBTitle("Recently stopped") }
                        SBAction("Clear") { FreedomStore.update { it.copy(block = it.block.clearLog()) } }
                    }
                    s.log.forEach { h ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(h.name, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${h.reason.label()} · ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(h.atMs))}", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                    Text("Only on this phone, and only the last ${MAX_LOG}.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }

            // ── Honest limits ──
            if (SiteBlocker.privateDnsStrict(context)) {
                FCard {
                    SBTitle("Private DNS can skip this")
                    Text("Your phone's Private DNS is set to a specific provider, which sends lookups around the filter. Set it to Off or Automatic.", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(8.dp))
                    SBAction("Open network settings") {
                        runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }
            FCard {
                SBTitle("What this can and can't do")
                SBBullet("It works by name. When an app looks up a blocked site, it's told there's no such site. It never reads or stores what you browse, and nothing leaves your phone except the lookups, which go to the resolver you chose.")
                SBBullet("It can be bypassed. Anyone who really wants to can turn off the VPN in Android settings, use another VPN, turn on Private DNS for one provider, or use an app that does its own lookups. The wait only slows you down inside HolySteps.")
                SBBullet(
                    if (fs.partner?.alertProtection == true) "If Android stops the filter, your accountability partner is told that protection went off."
                    else "If you have an accountability partner, you can have them told when protection goes off. Switch it on in their settings."
                )
                SBBullet("Don't turn on Android's \"Block connections without VPN\" for this one. The filter only handles lookups, and that setting would cut off your internet.")
                SBBullet("It's only as good as its lists. A new site can slip through. Add it to your own list, and keep your reasons close.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
