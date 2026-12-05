package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.PrayerGarden
import com.holysteps.app.data.PrayerGarden.Stage
import com.holysteps.app.data.PrayerRequest
import com.holysteps.app.data.todayString
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.io.File

private val PinkBloom = Color(0xFFED93B1)
private val PurpleBloom = Color(0xFFAFA9EC)
private val GoldBloom = Color(0xFFF4C46A)
private val SproutGreen = Color(0xFF97C459)

private fun plantColor(r: PrayerRequest): Color =
    if (PrayerGarden.stage(r) == Stage.BLOOM) GoldBloom else if (PrayerGarden.forOthers(r)) PinkBloom else PurpleBloom

/** The first garden picture in [names] that is in the app (the later stages arrive as their pictures are made). */
private fun gardenDrawable(ctx: Context, scene: PrayerGarden.Scene): Int =
    PrayerGarden.fallbacks(scene).firstNotNullOfOrNull { s ->
        ctx.resources.getIdentifier(s.drawable, "drawable", ctx.packageName).takeIf { it != 0 }
    } ?: ctx.resources.getIdentifier("garden_sprouts", "drawable", ctx.packageName)

@Composable
fun PrayerGardenScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val plants = PrayerGarden.plants(state.prayerRequests, state.gardenBed)
    val tally = PrayerGarden.tally(plants)
    val scene = PrayerGarden.scene(plants)
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = plants.firstOrNull { it.id == selectedId }
    var showAdd by remember { mutableStateOf(false) }
    var answeringId by remember { mutableStateOf<String?>(null) }
    var confirmNewBed by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val today = todayString()

    if (showAdd) AddPrayerDialog(faith = faith, onAdd = { t, w -> viewModel.addPrayerRequest(t, w); showAdd = false; note = "A new sprout is in your garden." }, onDismiss = { showAdd = false })
    answeringId?.let { id ->
        plants.firstOrNull { it.id == id }?.let { req ->
            AnsweredTestimonyDialog(faith = faith, prayerText = req.text,
                onConfirm = { t -> viewModel.markPrayerAnswered(id, t); answeringId = null; selectedId = id; note = "It bloomed. Praise God!" },
                onDismiss = { answeringId = null })
        }
    }
    if (confirmNewBed) AlertDialog(
        onDismissRequest = { confirmNewBed = false },
        title = { Text("Start a new bed?") },
        text = { Text("This bed is kept as a keepsake with every answered prayer in it. Prayers you're still praying for move to the new bed and keep their growth.") },
        confirmButton = { TextButton(onClick = { viewModel.startNewGardenBed(); confirmNewBed = false; selectedId = null; note = "Fresh soil. Your keepsake bed is saved below." }) { Text("Start new bed") } },
        dismissButton = { TextButton(onClick = { confirmNewBed = false }) { Text("Not yet") } }
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 48.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
            Spacer(Modifier.height(10.dp))
            Text("PRAYER GARDEN & WALK", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Text("Botanical Sanctuary Garden", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Every prayer is planted here. It grows as you keep praying and blooms when God answers.",
                color = HarmonyPeachItalic, fontSize = 14.sp, fontStyle = FontStyle.Italic, lineHeight = 20.sp)
            Spacer(Modifier.height(6.dp))
            Text("Bed ${state.gardenBed + 1} · ${tally.plants} ${if (tally.plants == 1) "prayer" else "prayers"} · ${tally.answered} answered",
                color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))

        // The garden: one picture per growth stage of the same garden, with a marker on each plant.
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(720f / 894f)
                .clip(RoundedCornerShape(22.dp))
        ) {
            Crossfade(targetState = scene, label = "garden") { s ->
                Image(painterResource(gardenDrawable(ctx, s)), contentDescription = "Your prayer garden",
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val w = maxWidth; val h = maxHeight
                plants.take(PrayerGarden.BED_SIZE).forEachIndexed { i, p ->
                    val (fx, fy, sc) = PrayerGarden.spot(i)
                    val size = 30.dp * sc
                    PlantMarker(p, selected = p.id == selectedId, modifier = Modifier
                        .offset(x = w * fx - size / 2, y = h * fy - size / 2).size(size)
                        .clickable { selectedId = if (selectedId == p.id) null else p.id })
                }
            }
            if (plants.isEmpty()) {
                Column(
                    Modifier.align(Alignment.BottomCenter).padding(18.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xB3140C18)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Fresh soil, ready for your first prayer", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text("Pray for someone or something on your heart and a sprout will appear.", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    GardenButton("Plant a prayer", primary = true) { showAdd = true }
                }
            }
        }

        note?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
        }

        // The plant that was tapped.
        selected?.let { p ->
            Spacer(Modifier.height(12.dp))
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                val st = PrayerGarden.stage(p)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(plantColor(p)))
                    Spacer(Modifier.width(8.dp))
                    Text(st.label + if (p.forWhom.isNotBlank()) " · for ${p.forWhom}" else "", color = TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(p.text, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp)
                Spacer(Modifier.height(6.dp))
                val growth = when {
                    p.answered && p.testimony.isNotBlank() -> "What God did: ${p.testimony}"
                    p.answered -> "Answered. You prayed for this on ${p.daysPrayed} ${if (p.daysPrayed == 1) "day" else "days"}."
                    else -> {
                        val next = PrayerGarden.daysToNext(p)
                        "Prayed on ${p.daysPrayed} ${if (p.daysPrayed == 1) "day" else "days"}. " +
                            if (next != null) "$next more ${if (next == 1) "day" else "days"} of prayer and it grows." else "Only God's answer makes it bloom. \"Be not weary in well doing.\" Galatians 6:9"
                    }
                }
                Text(growth, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!p.answered) {
                        if (p.lastPrayedDay != today) GardenButton("I prayed today", primary = true, modifier = Modifier.weight(1f)) {
                            val before = PrayerGarden.stage(p)
                            viewModel.prayForRequest(p.id)
                            val after = PrayerGarden.stage(p.copy(daysPrayed = p.daysPrayed + 1))
                            note = if (after != before) "It grew into a ${after.label.lowercase()}!" else "Watered with prayer today."
                        } else GardenButton("Prayed today ✓", primary = false, modifier = Modifier.weight(1f)) { note = "You've already prayed for this today. Come back tomorrow." }
                        GardenButton(if (faith) "Prayer answered" else "It happened", primary = false, modifier = Modifier.weight(1f)) { answeringId = p.id }
                    } else {
                        GardenButton("Share testimony", primary = true, modifier = Modifier.weight(1f)) { shareTestimony(ctx, p) }
                    }
                }
                // Tapped by mistake: today's prayer, or "answered", can be taken back.
                if (!p.answered && p.lastPrayedDay == today) Text("Undo today's prayer", color = TextMuted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { viewModel.undoPrayForRequest(p.id); note = null }.padding(6.dp))
                if (p.answered) Text(if (faith) "Not answered yet? Undo" else "Not yet? Undo", color = TextMuted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { viewModel.unmarkPrayerAnswered(p.id); note = null }.padding(6.dp))
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GardenButton("Plant a prayer", primary = plants.isNotEmpty(), modifier = Modifier.weight(1f)) { showAdd = true }
            if (plants.isNotEmpty()) GardenButton("Share my garden", primary = false, modifier = Modifier.weight(1f)) {
                shareGarden(ctx, gardenDrawable(ctx, scene), state.gardenBed, tally)
            }
        }

        if (plants.isNotEmpty()) {
            SectionHeader("In this bed")
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                plants.forEachIndexed { i, p ->
                    if (i > 0) Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().clickable { selectedId = p.id }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(plantColor(p)))
                        Spacer(Modifier.width(10.dp))
                        Text(p.text, color = TextPrimary, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(PrayerGarden.stage(p).label, color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
            if (tally.answered > 0 || tally.plants >= PrayerGarden.BED_SIZE) {
                Spacer(Modifier.height(10.dp))
                Text(if (tally.plants >= PrayerGarden.BED_SIZE) "This bed is full. Start a new bed →" else "Start a new bed →",
                    color = HarmonyPeachItalic, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp).clickable { confirmNewBed = true })
            }
        }

        val past = PrayerGarden.pastBeds(state.prayerRequests, state.gardenBed)
        if (past.isNotEmpty()) {
            SectionHeader("Keepsake beds")
            past.forEach { (bed, list) ->
                val t = PrayerGarden.tally(list)
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    Text("Bed ${bed + 1} · ${t.plants} prayers · ${t.answered} answered", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    list.filter { it.answered }.take(5).forEach { p ->
                        Spacer(Modifier.height(4.dp))
                        Text("🌸 ${p.text}" + if (p.testimony.isNotBlank()) ": ${p.testimony}" else "", color = TextMuted, fontSize = 12.sp, maxLines = 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlantMarker(p: PrayerRequest, selected: Boolean, modifier: Modifier) {
    val st = PrayerGarden.stage(p)
    val pulse by rememberInfiniteTransition(label = "plant").animateFloat(
        initialValue = 0.9f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "pulse")
    val c = plantColor(p)
    Box(modifier.scale(if (selected) 1.25f else if (st == Stage.BLOOM) pulse else 1f), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), Color.Transparent))))
        Box(
            Modifier.fillMaxSize(0.5f).clip(CircleShape).background(if (st == Stage.SPROUT) SproutGreen else c)
                .border(if (selected) 2.dp else 1.dp, Color.White.copy(alpha = if (selected) 1f else 0.7f), CircleShape)
        )
    }
}

@Composable
private fun GardenButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (primary) HarmonyGoldButton else BgSurface)
            .border(1.dp, if (primary) Color.Transparent else HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (primary) HarmonyOnGold else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

private fun shareTestimony(ctx: Context, p: PrayerRequest) {
    val text = buildString {
        append("God answered my prayer: ").append(p.text)
        if (p.testimony.isNotBlank()) append("\n\n").append(p.testimony)
        append("\n\nPrayed for on ${p.daysPrayed} ${if (p.daysPrayed == 1) "day" else "days"}. — from my prayer garden on HolySteps")
    }
    runCatching {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share testimony")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** The garden picture with a caption band, written to the share folder and sent to the share sheet. */
private fun shareGarden(ctx: Context, drawable: Int, bed: Int, t: PrayerGarden.Tally) {
    runCatching {
        val src = BitmapFactory.decodeResource(ctx.resources, drawable) ?: return
        val band = (src.height * 0.16f).toInt()
        val out = Bitmap.createBitmap(src.width, src.height + band, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(android.graphics.Color.rgb(20, 12, 24))
        c.drawBitmap(src, 0f, 0f, null)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = src.width * 0.055f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(244, 196, 106); textSize = src.width * 0.036f }
        val x = src.width * 0.06f
        c.drawText("My prayer garden", x, src.height + band * 0.45f, title)
        c.drawText("Bed ${bed + 1} · ${t.plants} prayers · ${t.answered} answered · HolySteps", x, src.height + band * 0.78f, sub)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "garden_${System.currentTimeMillis()}.jpg")
        f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share my garden").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** The garden's picture in small, at the top of Faith → Pray. */
@Composable
fun PrayerGardenCard(state: AppState, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val plants = PrayerGarden.plants(state.prayerRequests, state.gardenBed)
    val t = PrayerGarden.tally(plants)
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpen)
    ) {
        Image(painterResource(gardenDrawable(ctx, PrayerGarden.scene(plants))), contentDescription = null,
            contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC140C18)))))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text("Your prayer garden", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (t.plants == 0) "Plant your first prayer and watch it grow"
                else "${t.praying} growing · ${t.answered} in bloom",
                color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
            )
        }
    }
}
