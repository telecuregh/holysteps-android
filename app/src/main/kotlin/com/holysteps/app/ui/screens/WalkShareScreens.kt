package com.holysteps.app.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.holysteps.app.data.*
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.CardFormat
import com.holysteps.app.ui.MomentShare
import com.holysteps.app.ui.MomentShareCard
import com.holysteps.app.ui.ShareStamp
import com.holysteps.app.ui.VerseImage
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Locale

// ═════════════════════════════════════════════════════════════════════════════
// Sharing a walk with its map, safely. The picture is drawn on the phone from the TRIMMED route only (WalkPrivacy):
// no raw coordinates, no GPX, no link with a place in it, and a PNG carries no location metadata. The owner sees the
// whole walk with the hidden parts in gray; "What others see" shows exactly the picture that will be sent.
// ═════════════════════════════════════════════════════════════════════════════

enum class WalkShareStyle(val label: String, val detail: String) {
    ROUTE("Route only", "The line of your walk, no streets or names"),
    MAP("Map", "Your route on the street map"),
    STICKER("Sticker", "See-through route and numbers for stories"),
    STATS("Stats only", "Just the numbers, no route");

    /** Offered in the share sheet. "Map" (a street map with street names) is hidden until a label-free map exists. */
    val offered: Boolean get() = this != MAP
    /** Draws the route itself (so a private zone matters). */
    val showsRoute: Boolean get() = this != STATS
}

/** This walk as others see it, worked out with the stored settings and this walk's secret. Null until the secret is loaded. */
@SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
fun rememberWalkTrim(walkId: String, route: List<RoutePoint>): TrimmedWalk? {
    val ctx = LocalContext.current
    val privacy by MapPrivacyStore.state.collectAsState()
    val hasRoute = route.size >= 2
    val secret by produceState<WalkShareSecret?>(null, walkId, hasRoute, privacy.walks[walkId]) {
        value = if (hasRoute) MapPrivacyStore.secretFor(ctx, walkId) else null
    }
    val s = secret ?: return null
    return remember(route, privacy.settings, s) { if (route.size < 2) null else WalkPrivacy.trim(route, privacy.settings, s) }
}

/** A zone kind's name on screen ("Home" here is a house, not the Home tab, so Spanish has its own key). */
private fun zoneLabel(k: ZoneKind): String = tr("Zone: " + k.label).takeIf { !it.startsWith("Zone: ") } ?: k.label

/** Lengths in the person's unit: "0.25 mi" or "400 m". */
private fun lengthText(m: Int, unit: DistanceUnit): String =
    if (unit == DistanceUnit.MILES) String.format(Locale.US, "%.2f mi", m / 1609.344) else "$m m"

/** The "Share this walk" button on a walk with a GPS route: opens the share sheet. */
@Composable
fun WalkShareButton(record: WalkRecord, route: List<RoutePoint>, prayerWalk: Boolean, faith: Boolean, unit: DistanceUnit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
        Text("↗ " + tr("Share this walk"), color = GoldText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
    if (open) WalkShareSheet(record, route, prayerWalk, faith, unit, onClose = { open = false })
}

@SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
fun WalkShareSheet(record: WalkRecord, route: List<RoutePoint>, prayerWalk: Boolean, faith: Boolean, unit: DistanceUnit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { MapPrivacyStore.load(ctx) }
    val privacy by MapPrivacyStore.state.collectAsState()
    val settings = privacy.settings
    val secret by produceState<WalkShareSecret?>(null, record.id) { value = MapPrivacyStore.secretFor(ctx, record.id) }
    // The first share ever: the explainer must be read, and the trim can't go under the default.
    val firstShare = remember { !MapPrivacyStore.state.value.settings.explained }
    val minTrim = if (firstShare) WalkPrivacy.DEFAULT_TRIM_M else WalkPrivacy.MIN_TRIM_M
    // The default at each end is the person's secret trim (400–1,000 m, drawn once on this phone) unless they set their own.
    val defaultTrim = WalkPrivacy.effectiveTrim(settings)
    var startTrim by remember(secret, defaultTrim) { mutableIntStateOf(((secret?.startTrimM ?: defaultTrim)).coerceIn(minTrim, WalkPrivacy.MAX_TRIM_M)) }
    var endTrim by remember(secret, defaultTrim) { mutableIntStateOf(((secret?.endTrimM ?: defaultTrim)).coerceIn(minTrim, WalkPrivacy.MAX_TRIM_M)) }
    var hidePace by remember { mutableStateOf(settings.hidePace) }
    var hideTime by remember { mutableStateOf(settings.hideStartTime) }
    var othersView by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmOnlyMe by remember { mutableStateOf(false) }
    var confirmNoZone by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // Home-safe sharing: where this person's walks usually start, worked out on the phone (never sent anywhere).
    val suggestion by produceState<WalkPrivacy.HomeSuggestion?>(null, settings.zones) { value = MapPrivacyStore.suggestHome(ctx) }
    val hasHomeZone = settings.zones.any { it.kind == ZoneKind.HOME }

    val effSecret = secret?.copy(startTrimM = startTrim, endTrimM = endTrim)
    val trimmed = remember(route, settings, effSecret) { effSecret?.let { WalkPrivacy.trim(route, settings, it) } }
    val mapAllowed = trimmed != null && !trimmed.tooShort && !settings.hideMap
    var style by remember { mutableStateOf(WalkShareStyle.ROUTE) }
    val effStyle = if (!mapAllowed) WalkShareStyle.STATS else style.takeIf { it.offered } ?: WalkShareStyle.ROUTE
    val stats = remember(trimmed, mapAllowed, hidePace, unit) {
        when {
            trimmed == null -> null
            mapAllowed -> WalkPrivacy.sharedStats(record, trimmed, unit, hidePace)
            else -> WalkPrivacy.coarseStats(record, unit)
        }
    }
    val picture = remember(record.id, effStyle, trimmed, stats, hideTime, faith, prayerWalk) {
        if (trimmed == null || stats == null) null
        else WalkSharePicture(effStyle, if (effStyle == WalkShareStyle.STATS) emptyList() else trimmed.pieces, stats, prayerWalk, faith,
            dateLine = SimpleDateFormat(if (hideTime) "EEE, MMM d" else "EEE, MMM d · h:mm a", Locale.US).format(java.util.Date(
                // The visible part starts after the hidden stretch, so a shown time is moved on by that much.
                record.startMs + if (hideTime || trimmed.fullM <= 0) 0L else (record.activeSec * 1000L * (trimmed.hiddenStartM / trimmed.fullM)).toLong()
            )))
    }
    val preview by produceState<Bitmap?>(null, picture) {
        value = picture?.let { p -> withContext(Dispatchers.Default) { runCatching { WalkShareCard.render(ctx, p, tileWaitMs = 4_000) }.getOrNull() } }
    }

    fun doShare() {
        val p = picture ?: return
        busy = true
        scope.launch {
            // This walk's own trims are kept with it, so sharing it again later looks exactly the same.
            MapPrivacyStore.setWalkTrims(ctx, record.id, startTrim.takeIf { it != defaultTrim }, endTrim.takeIf { it != defaultTrim })
            if (firstShare) MapPrivacyStore.update(ctx) { it.copy(explained = true) }
            val bmp = preview ?: withContext(Dispatchers.Default) { runCatching { WalkShareCard.render(ctx, p, tileWaitMs = 4_000) }.getOrNull() }
            val file = bmp?.let { withContext(Dispatchers.IO) { runCatching { VerseImage.writePng(ctx, it) }.getOrNull() } }
            if (file != null) MomentShareCard.share(ctx, p.moment(), file)
            busy = false
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onClose).padding(end = 10.dp))
                Text("Share this walk", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, modifier = Modifier.weight(1f))
                Text("Map privacy", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showSettings = true }.padding(8.dp))
            }
            Spacer(Modifier.height(10.dp))

            if (!settings.explained) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                    .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Text("Before you share", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Shared pictures never show where a walk starts or ends. HolySteps hides a stretch at each end, a length picked at random just for you (400 m to 1 km), a little more or less on each walk, and everything inside your private zones.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("The distance, time and steps on the picture count only the part people can see.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("I understand", color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(HarmonyGoldButton)
                            .clickable { scope.launch { MapPrivacyStore.update(ctx) { it.copy(explained = true) } } }.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
            }

            // Home-safe sharing: no home zone yet, and the picture shows the route.
            if (!hasHomeZone && effStyle.showsRoute) {
                HomeZonePrompt(suggestion, onAdd = { lat, lon -> scope.launch { MapPrivacyStore.addHomeZone(ctx, lat, lon) } },
                    onPick = { showSettings = true })
                Spacer(Modifier.height(12.dp))
            }

            // What others see / the owner's whole walk
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareChip("What others see", othersView) { othersView = true }
                ShareChip("Your full walk", !othersView) { othersView = false }
            }
            Spacer(Modifier.height(10.dp))
            if (othersView) {
                Box(Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(16.dp)).background(NeutralOverlay(0.06f)), contentAlignment = Alignment.Center) {
                    val b = preview
                    if (b != null) Image(b.asImageBitmap(), contentDescription = tr("Preview of the picture others will see"), modifier = Modifier.fillMaxSize().padding(8.dp))
                    else CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                }
                if (!mapAllowed) {
                    Spacer(Modifier.height(6.dp))
                    Text(if (settings.hideMap) "Your settings hide the map on every share, so this picture has the numbers only, rounded down."
                        else "Too little of this walk is left after the hidden parts, so the map stays off and the numbers are rounded down.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            } else {
                WalkMap(route, Modifier.fillMaxWidth().height(300.dp), shownToOthers = trimmed?.visible, zones = settings.zones)
                Spacer(Modifier.height(6.dp))
                Text("Only you see this. Gray parts and your private zones are left off the picture.", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(tr("Your full walk") + ": " + "${unit.valueText(record.distanceKm, 2)} ${unit.short} · ${formatMinutes(record.activeSec)} · ${"%,d".format(record.steps)} " + tr("steps"),
                    color = TextPrimary, fontSize = 13.sp)
                trimmed?.let { t ->
                    Text(tr("Others see") + ": " + (stats?.let { s -> "${s.distanceText} ${unit.short} · ${s.minutes} min · ${"%,d".format(s.steps)} " + tr("steps") } ?: ""),
                        color = TextMuted, fontSize = 12.sp)
                    if (t.tooShort) Text("Not enough is left to show a map.", color = TextMuted, fontSize = 12.sp)
                }
            }

            // Style
            Spacer(Modifier.height(14.dp))
            Text("Style", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            WalkShareStyle.entries.filter { it.offered }.forEach { st ->
                val enabled = mapAllowed || st == WalkShareStyle.STATS
                val sel = effStyle == st
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (sel) HarmonyGoldButton.copy(alpha = 0.16f) else BgSurface)
                    .border(1.dp, if (sel) HarmonyGoldEdge else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled) { style = st }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(st.label + if (st == WalkShareStyle.ROUTE) " · " + tr("recommended") else "", color = if (enabled) TextPrimary else TextSubtle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(st.detail, color = TextMuted, fontSize = 12.sp)
                    }
                    if (sel) Text("✓", color = GoldText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            // This walk's own trims
            Spacer(Modifier.height(10.dp))
            Text("Hide on this walk", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            TrimSlider("At the start: {0}", startTrim, minTrim, unit) { startTrim = it }
            TrimSlider("At the end: {0}", endTrim, minTrim, unit) { endTrim = it }
            Text("Give or take up to 100 m on this walk, plus your private zones.", color = TextSubtle, fontSize = 11.sp)

            Spacer(Modifier.height(8.dp))
            SwitchRow("Hide pace", "", hidePace) { hidePace = it }
            SwitchRow("Hide start time", "Shows the day only", hideTime) { hideTime = it }

            // Audience
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.05f)).padding(12.dp)) {
                Text("This share is a picture. HolySteps doesn't post it anywhere: you pick where it goes next.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                Text(tr("Your usual audience") + ": " + tr(settings.audience.label), color = TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    when {
                        // A route with no private zone at all: only after an explicit "Share anyway" (home-safe sharing).
                        WalkPrivacy.needsShareAnyway(settings, effStyle.showsRoute) -> confirmNoZone = true
                        settings.audience == ShareAudience.ONLY_ME -> confirmOnlyMe = true
                        else -> doShare()
                    }
                },
                enabled = !busy && settings.explained && picture != null,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) { Text(if (busy) "Getting the picture ready…" else "Share picture", fontWeight = FontWeight.Bold, color = HarmonyOnGold) }
            Spacer(Modifier.height(60.dp))
        }
    }

    if (showSettings) Dialog(onDismissRequest = { showSettings = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MapPrivacyScreen(onBack = { showSettings = false }, unit = unit, fallbackCenter = route.firstOrNull()?.let { it.lat to it.lon }, preview = route)
    }
    if (confirmOnlyMe) AlertDialog(
        onDismissRequest = { confirmOnlyMe = false },
        title = { Text("Share anyway?") },
        text = { Text("Your usual audience is Only me. The picture goes only where you send it next.") },
        confirmButton = { TextButton(onClick = { confirmOnlyMe = false; doShare() }) { Text("Share") } },
        dismissButton = { TextButton(onClick = { confirmOnlyMe = false }) { Text("Cancel") } }
    )
    if (confirmNoZone) AlertDialog(
        onDismissRequest = { confirmNoZone = false },
        title = { Text("Share without a home zone?") },
        text = { Text("Without a private zone, only a stretch at each end is hidden. Several pictures of walks from your door can still point to where you live. A home zone hides a whole area around it.") },
        confirmButton = { TextButton(onClick = {
            confirmNoZone = false
            if (settings.audience == ShareAudience.ONLY_ME) confirmOnlyMe = true else doShare()
        }) { Text("Share anyway") } },
        dismissButton = { TextButton(onClick = { confirmNoZone = false; showSettings = true }) { Text("Set a home zone") } }
    )
}

/**
 * Home-safe sharing (D1): shown on a share with a route while there is no home zone. With a place where walks usually
 * start (worked out on the phone), one tap hides a circle 1.2 mi (2 km) wide there; otherwise the person picks it in Map privacy.
 */
@Composable
private fun HomeZonePrompt(suggestion: WalkPrivacy.HomeSuggestion?, onAdd: (Double, Double) -> Unit, onPick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text("Hide your home first", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            if (suggestion != null) "Your walks often start or end in the same area. Hide a circle 1.2 mi (2 km) wide around it on every picture you share? The circle is kept only on this phone."
            else "Add a home zone and nothing near your home shows on any picture you share. It is kept only on this phone.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (suggestion != null) Text("Hide this area", color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(HarmonyGoldButton)
                    .clickable { onAdd(suggestion.lat, suggestion.lon) }.padding(horizontal = 16.dp, vertical = 8.dp))
            ShareChip(if (suggestion != null) "Choose another place" else "Choose my home zone", false, onClick = onPick)
        }
    }
}

@Composable
private fun ShareChip(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(label, color = if (selected) HarmonyOnGold else if (enabled) TextSecondary else TextSubtle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) HarmonyGoldButton else BgSurface)
            .border(1.dp, if (selected) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp))
}

@Composable
private fun TrimSlider(template: String, value: Int, min: Int, unit: DistanceUnit, onChange: (Int) -> Unit) {
    Text(template.replace("{0}", lengthText(value, unit)), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    val steps = ((WalkPrivacy.MAX_TRIM_M - min) / 100 - 1).coerceAtLeast(0)
    Slider(value = value.toFloat(), onValueChange = { onChange(((it / 100).toInt() * 100).coerceIn(min, WalkPrivacy.MAX_TRIM_M)) },
        valueRange = min.toFloat()..WalkPrivacy.MAX_TRIM_M.toFloat(), steps = steps)
}

@Composable
private fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            if (sub.isNotBlank()) Text(sub, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

// ── Map privacy settings ────────────────────────────────────────────────────────

/**
 * Map privacy: the start/end trim, private zones (added at the current location or by long-pressing a map; no
 * address is ever looked up on a server), the usual audience, and what shares leave out. Reached from the share sheet
 * and from Profile. [fallbackCenter]/[preview] give the zone map something to center on (a walk the person opened).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapPrivacyScreen(onBack: () -> Unit, unit: DistanceUnit = DistanceUnit.MILES, fallbackCenter: Pair<Double, Double>? = null, preview: List<RoutePoint> = emptyList()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { MapPrivacyStore.load(ctx) }
    val st by MapPrivacyStore.state.collectAsState()
    val s = st.settings
    var trim by remember(s.trimM, s.customTrim, s.secretTrimM) { mutableIntStateOf(WalkPrivacy.effectiveTrim(s)) }
    var kind by remember { mutableStateOf(ZoneKind.HOME) }
    var radius by remember(kind) { mutableIntStateOf(WalkPrivacy.defaultRadius(kind)) }
    val suggestion by produceState<WalkPrivacy.HomeSuggestion?>(null, s.zones) { value = MapPrivacyStore.suggestHome(ctx) }
    var picking by remember { mutableStateOf(false) }
    var pickCenter by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pressed by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var note by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(36.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
            Text("Map privacy", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("Walk pictures you share never show where you start or finish. Hidden parts are left off the picture and out of its numbers, on old walks too.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)

        Spacer(Modifier.height(16.dp))
        Text("Hide the start and end", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("{0} at each end".replace("{0}", lengthText(trim, unit)), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        Slider(value = trim.toFloat(), onValueChange = { trim = ((it / 100).toInt() * 100).coerceIn(WalkPrivacy.MIN_TRIM_M, WalkPrivacy.MAX_TRIM_M) },
            onValueChangeFinished = { val v = trim; scope.launch { MapPrivacyStore.setCustomTrim(ctx, v) } },
            valueRange = WalkPrivacy.MIN_TRIM_M.toFloat()..WalkPrivacy.MAX_TRIM_M.toFloat(), steps = (WalkPrivacy.MAX_TRIM_M - WalkPrivacy.MIN_TRIM_M) / 100 - 1)
        Text("Measured along your route, give or take up to 100 m on each walk.", color = TextSubtle, fontSize = 11.sp)
        if (!s.customTrim) Text("This length was picked at random just for you, so nobody can work back from it.", color = TextSubtle, fontSize = 11.sp)
        else Text("Use my random length", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(8.dp)).clickable { scope.launch { MapPrivacyStore.useSecretTrim(ctx) } }.padding(vertical = 6.dp))

        Spacer(Modifier.height(18.dp))
        Text("Private zones", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(if (com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL) "Nothing inside a zone is ever shown. Add your home, work, church, a school or family."
            else "Nothing inside a zone is ever shown. Add your home, work, a school or family.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(8.dp))
        if (s.zones.none { it.kind == ZoneKind.HOME }) suggestion?.let { sug ->
            HomeZonePrompt(sug, onAdd = { lat, lon -> scope.launch { MapPrivacyStore.addHomeZone(ctx, lat, lon); note = "Zone added." } },
                onPick = { kind = ZoneKind.HOME })
            Spacer(Modifier.height(8.dp))
        }
        if (s.zones.isEmpty()) Text("No zones yet.", color = TextSubtle, fontSize = 13.sp)
        s.zones.forEach { z ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(zoneLabel(z.kind), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("{0} across".replace("{0}", lengthText(z.radiusM * 2, unit)), color = TextMuted, fontSize = 12.sp)
                }
                Text("Remove", color = Color(0xFFF87171), fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable { scope.launch { MapPrivacyStore.removeZone(ctx, z.id) } }.padding(8.dp))
            }
        }
        if (s.zones.size < WalkPrivacy.MAX_ZONES) {
            Spacer(Modifier.height(8.dp))
            Text("Add a zone", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ZoneKind.entries.forEach { k -> ShareChip(zoneLabel(k), k == kind) { kind = k } }
            }
            Text("Size: {0} across".replace("{0}", lengthText(radius * 2, unit)), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Slider(value = radius.toFloat(), onValueChange = { radius = ((it / 100).toInt() * 100).coerceIn(WalkPrivacy.MIN_ZONE_M, WalkPrivacy.MAX_ZONE_M) },
                valueRange = WalkPrivacy.MIN_ZONE_M.toFloat()..WalkPrivacy.MAX_ZONE_M.toFloat(), steps = (WalkPrivacy.MAX_ZONE_M - WalkPrivacy.MIN_ZONE_M) / 100 - 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareChip(if (locating) "Finding you…" else "Use where I am now", false, enabled = !locating) {
                    locating = true; note = ""
                    scope.launch {
                        val here = currentPlace(ctx)
                        if (here == null) note = "Your location isn't available. Allow location for HolySteps, or pick the place on the map."
                        else { MapPrivacyStore.addZone(ctx, kind, here.first, here.second, radius); note = "Zone added." }
                        locating = false
                    }
                }
                ShareChip("Pick on the map", picking) {
                    note = ""
                    if (picking) { picking = false; return@ShareChip }
                    scope.launch {
                        pickCenter = fallbackCenter ?: currentPlace(ctx)
                        if (pickCenter == null) note = "Turn on location, or open a recorded walk and add the zone from its share screen."
                        else { pressed = null; picking = true }
                    }
                }
            }
            if (picking) pickCenter?.let { c ->
                Spacer(Modifier.height(8.dp))
                Text("Long-press the place to hide.", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                val shown = remember(preview, c) { preview.ifEmpty { listOf(RoutePoint(c.first, c.second)) } }
                WalkMap(shown, Modifier.fillMaxWidth().height(280.dp), showStart = false, zones = s.zones,
                    description = "Map for choosing a private zone", onLongPress = { lat, lon -> pressed = lat to lon })
                pressed?.let { p ->
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Add {0} zone here").replace("{0}", zoneLabel(kind)), color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(HarmonyGoldButton).clickable {
                            scope.launch { MapPrivacyStore.addZone(ctx, kind, p.first, p.second, radius); picking = false; pressed = null; note = "Zone added." }
                        }.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            if (note.isNotBlank()) Text(note, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("Zones are kept only on this phone, encrypted. HolySteps never looks up an address on a server. Each circle's center is moved a little at random, once, so it doesn't point at the exact spot.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)

        Spacer(Modifier.height(18.dp))
        Text("Usual audience", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        ShareAudience.entries.forEach { a ->
            val sel = s.audience == a
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp))
                .background(if (sel) HarmonyGoldButton.copy(alpha = 0.16f) else BgSurface)
                .border(1.dp, if (sel) HarmonyGoldEdge else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                .clickable { scope.launch { MapPrivacyStore.update(ctx) { it.copy(audience = a) } } }.padding(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(a.detail, color = TextMuted, fontSize = 12.sp)
                }
                if (sel) Text("✓", color = GoldText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("Shares are pictures you send yourself. HolySteps never posts your walks.", color = TextSubtle, fontSize = 11.sp)

        Spacer(Modifier.height(18.dp))
        Text("On every share", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        SwitchRow("Hide pace on shares", "", s.hidePace) { v -> scope.launch { MapPrivacyStore.update(ctx) { it.copy(hidePace = v) } } }
        SwitchRow("Hide start time", "Shows the day only", s.hideStartTime) { v -> scope.launch { MapPrivacyStore.update(ctx) { it.copy(hideStartTime = v) } } }
        SwitchRow("Hide map entirely", "Share the numbers only, rounded down", s.hideMap) { v -> scope.launch { MapPrivacyStore.update(ctx) { it.copy(hideMap = v) } } }
        Spacer(Modifier.height(80.dp))
    }
}

/** Where the phone is now, if location is allowed (for adding a zone). Stays on the phone. */
@SuppressLint("MissingPermission")
private suspend fun currentPlace(ctx: Context): Pair<Double, Double>? {
    val fine = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null
    WalkLive.live.value.last?.takeIf { WalkLive.isRecording }?.let { return it.lat to it.lon }
    return try {
        val client = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(ctx)
        val cts = com.google.android.gms.tasks.CancellationTokenSource()
        val l = try {
            withTimeoutOrNull(6_000) {
                client.getCurrentLocation(
                    if (fine) com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY else com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
            }
        } finally { cts.cancel() } ?: withTimeoutOrNull(2_000) { client.lastLocation.await() }
        l?.let { it.latitude to it.longitude }
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
}

// ── The picture ───────────────────────────────────────────────────────────────

/** Everything the share picture shows. [pieces] are already trimmed; nothing else about the route is passed in. */
data class WalkSharePicture(
    val style: WalkShareStyle,
    val pieces: List<List<RoutePoint>>,
    val stats: SharedWalkStats,
    val prayerWalk: Boolean,
    val faith: Boolean,
    val dateLine: String
) {
    val kicker: String get() = WalkShareWords.kicker(prayerWalk)
    /** Faith line only in faith mode (as on the walk summary). */
    val line: String get() = if (faith) "Walking with God, one step at a time." else "One step at a time."
    val distance: String get() = "${stats.distanceText} ${stats.unit.short}"
    val detail: String get() = (if (stats.coarse) "${stats.minutes}+ min" else "${stats.minutes} min") + " · " + "%,d".format(stats.steps) + (if (stats.coarse) "+ steps" else " steps")

    /** For the share sheet's words and link (the link names only the kind of share, never a place). */
    fun moment(): MomentShare = MomentShare(
        kind = "walk_map", emoji = WalkShareWords.emoji(prayerWalk), kicker = kicker, headline = distance, detail = detail, line = line,
        message = WalkShareWords.message(prayerWalk, distance)
    )
}

/** Draws the share picture on the phone. PNG output carries no location metadata (Android writes none for PNG). */
object WalkShareCard {
    private const val TOP = 0xFF0B1530.toInt()
    private const val BOTTOM = 0xFF1E2F5C.toInt()
    private const val GOLD = 0xFFDEBE82.toInt()
    private const val INK = 0xFFF4ECDD.toInt()

    private fun paint(size: Float, color: Int, bold: Boolean = false, serif: Boolean = false, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = size; this.color = color; letterSpacing = spacing; textAlign = Paint.Align.CENTER
    }

    suspend fun render(ctx: Context, p: WalkSharePicture, tileWaitMs: Long): Bitmap = when (p.style) {
        WalkShareStyle.STATS -> MomentShareCard.render(p.moment(), CardFormat.STORY)
        WalkShareStyle.STICKER -> sticker(p)
        WalkShareStyle.ROUTE, WalkShareStyle.MAP -> card(ctx, p, tileWaitMs)
    }

    private suspend fun card(ctx: Context, p: WalkSharePicture, tileWaitMs: Long): Bitmap {
        val w = 1080; val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), TOP, BOTTOM, Shader.TileMode.CLAMP) })
        c.drawText(tr(p.kicker).uppercase(), w / 2f, 150f, paint(30f, GOLD, bold = true, spacing = 0.3f))
        c.drawText(p.dateLine, w / 2f, 205f, paint(30f, (INK and 0x00FFFFFF) or (190 shl 24)))

        val box = RectF(70f, 250f, 1010f, 1250f)
        val clip = Path().apply { addRoundRect(box, 36f, 36f, Path.Direction.CW) }
        c.save(); c.clipPath(clip)
        if (p.style == WalkShareStyle.MAP) {
            drawMap(ctx, c, box, p.pieces, tileWaitMs)
        } else {
            c.drawRect(box, Paint().apply { color = 0x22FFFFFF })
            drawRoute(c, box, p.pieces, 0xCC0B1530.toInt(), GOLD, 22f, 12f)
        }
        c.restore()
        c.drawRoundRect(box, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = (GOLD and 0x00FFFFFF) or (90 shl 24) })

        // Numbers
        val cols = buildList {
            add(p.stats.distanceText to p.stats.unit.short)
            add("${p.stats.minutes}" to "min")
            add("%,d".format(p.stats.steps) to "steps")
            p.stats.paceText?.let { add(it to "/" + p.stats.unit.short) }
        }
        val colW = (w - 140f) / cols.size
        cols.forEachIndexed { i, (v, u) ->
            val x = 70f + colW * i + colW / 2
            c.drawText(tr(v), x, 1380f, paint(if (cols.size > 3) 64f else 76f, INK, bold = true, serif = true))
            c.drawText(tr(u), x, 1430f, paint(30f, (INK and 0x00FFFFFF) or (200 shl 24)))
        }
        c.drawText(tr(p.line), w / 2f, 1520f, paint(36f, GOLD, serif = true))
        c.drawText(tr("Start and end hidden for privacy"), w / 2f, 1570f, paint(24f, (INK and 0x00FFFFFF) or (150 shl 24)))

        // Footer: QR and the short link (no place, no route).
        val qr = 200f; val margin = 90f; val footTop = h - margin - qr
        ShareStamp.drawQr(c, com.holysteps.app.data.AppLinks.shareUrl("walk_map"), w - margin - qr, footTop, qr)
        val left = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 28f; color = (INK and 0x00FFFFFF) or (200 shl 24) }
        c.drawText(tr("Get HolySteps free:"), margin, footTop + qr * 0.42f, left)
        // No referral code on walk pictures (one stable code would tie a person's walks together).
        c.drawText(ShareStamp.shortLinkFor(""), margin, footTop + qr * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 30f; color = GOLD; typeface = Typeface.DEFAULT_BOLD })
        c.drawText("HOLYSTEPS", margin, footTop + qr * 0.95f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 26f; color = (INK and 0x00FFFFFF) or (170 shl 24); typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.25f })
        return bmp
    }

    /** A see-through picture: the route and the numbers, with a soft shadow so it reads on any photo. */
    private fun sticker(p: WalkSharePicture): Bitmap {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        drawRoute(c, RectF(90f, 40f, 990f, 940f), p.pieces, 0x99000000.toInt(), 0xFFFFFFFF.toInt(), 26f, 14f)
        fun t(text: String, y: Float, size: Float, bold: Boolean = false, color: Int = 0xFFFFFFFF.toInt()) {
            c.drawText(text, w / 2f, y, paint(size, color, bold = bold).apply { setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()) })
        }
        t(p.distance, 1060f, 96f, bold = true)
        t(tr(p.detail), 1130f, 42f)
        p.stats.paceText?.let { t("$it /${p.stats.unit.short}", 1185f, 36f) }
        t(tr(p.kicker).uppercase() + " · HOLYSTEPS", 1260f, 30f, bold = true, color = GOLD)
        return bmp
    }

    /** World pixels at a fixed zoom (Web Mercator), fitted into [box] keeping the shape. */
    private fun fit(pieces: List<List<RoutePoint>>, box: RectF, pad: Float): ((RoutePoint) -> Pair<Float, Float>)? {
        val pts = pieces.flatten()
        if (pts.size < 2) return null
        val z = 20; val tp = 256.0
        val xs = pts.map { MapMath.worldX(it.lon, z, tp) }; val ys = pts.map { MapMath.worldY(it.lat, z, tp) }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val sw = (maxX - minX).coerceAtLeast(1.0); val sh = (maxY - minY).coerceAtLeast(1.0)
        val s = minOf((box.width() - 2 * pad) / sw, (box.height() - 2 * pad) / sh)
        val ox = box.left + (box.width() - sw * s) / 2; val oy = box.top + (box.height() - sh * s) / 2
        return { p -> ((MapMath.worldX(p.lon, z, tp) - minX) * s + ox).toFloat() to ((MapMath.worldY(p.lat, z, tp) - minY) * s + oy).toFloat() }
    }

    private fun drawPieces(c: android.graphics.Canvas, pieces: List<List<RoutePoint>>, proj: (RoutePoint) -> Pair<Float, Float>, casing: Int, ink: Int, casingW: Float, lineW: Float) {
        // No start or finish dots: a dot marks the exact place the hidden part begins. Each piece's ends fade out instead
        // (WalkShareRules), so nothing points at the gap.
        val projected = pieces.map { piece -> piece.map(proj) }
        val fade = WalkShareRules.fadeLength(projected)
        val strokes = projected.flatMap { WalkShareRules.fadedStrokes(it, fade) }
        for ((col, wd) in listOf(casing to casingW, ink to lineW)) {
            val baseAlpha = (col ushr 24) and 0xFF
            strokes.forEach { st ->
                val path = Path().apply { st.points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
                val a = (baseAlpha * st.alpha).toInt().coerceIn(0, 255)
                c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; color = (col and 0x00FFFFFF) or (a shl 24); strokeWidth = wd
                    strokeCap = Paint.Cap.BUTT; strokeJoin = Paint.Join.ROUND
                })
            }
        }
    }

    private fun drawRoute(c: android.graphics.Canvas, box: RectF, pieces: List<List<RoutePoint>>, casing: Int, ink: Int, casingW: Float, lineW: Float) {
        val proj = fit(pieces, box, 70f) ?: return
        drawPieces(c, pieces, proj, casing, ink, casingW, lineW)
    }

    private suspend fun drawMap(ctx: Context, c: android.graphics.Canvas, box: RectF, pieces: List<List<RoutePoint>>, tileWaitMs: Long) {
        val pts = pieces.flatten()
        val b = RouteBounds.of(pts) ?: return
        val tilePx = 512.0
        val bw = box.width().toDouble(); val bh = box.height().toDouble()
        val z = MapMath.fitZoom(b.minLat, b.maxLat, b.minLon, b.maxLon, bw, bh, 80.0, tilePx, maxZoom = 17)
        val placed = MapMath.tilesFor(b.centerLat, b.centerLon, z, bw, bh, tilePx)
        val tiles = tilesForShare(ctx, placed.map { it.tile }.distinct(), tileWaitMs)
        c.drawRect(box, Paint().apply { color = 0xFFE5E7EB.toInt() })
        val dst = RectF()
        for (pl in placed) {
            val t = tiles[pl.tile] ?: continue
            dst.set((box.left + pl.left).toFloat(), (box.top + pl.top).toFloat(), (box.left + pl.left + tilePx).toFloat(), (box.top + pl.top + tilePx).toFloat())
            c.drawBitmap(t, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val proj = { p: RoutePoint ->
            val (x, y) = MapMath.project(p.lat, p.lon, b.centerLat, b.centerLon, z, bw, bh, tilePx)
            (box.left + x).toFloat() to (box.top + y).toFloat()
        }
        drawPieces(c, pieces, proj, 0xFFFFFFFF.toInt(), 0xFF7C3AED.toInt(), 20f, 11f)
        val attr = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; color = 0xFF374151.toInt(); textAlign = Paint.Align.RIGHT }
        val tw = attr.measureText(MapTiles.ATTRIBUTION)
        c.drawRect(box.right - tw - 24f, box.bottom - 40f, box.right, box.bottom, Paint().apply { color = 0xBFFFFFFF.toInt() })
        c.drawText(MapTiles.ATTRIBUTION, box.right - 12f, box.bottom - 12f, attr)
    }
}
