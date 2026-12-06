package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val Rose = Color(0xFFF9A8D4)

/** Photos live in the app's private files and the list in private prefs; neither is backed up or uploaded. */
object SkinStore {
    private const val PREFS = "skin_journal"
    private const val KEY = "entries"
    val entries = MutableStateFlow<List<SkinJournal.Entry>?>(null)

    fun dir(ctx: Context) = File(ctx.filesDir, "skin").apply { mkdirs() }
    fun load(ctx: Context): List<SkinJournal.Entry> = entries.value
        ?: SkinJournal.parse(com.holysteps.app.data.LocalCrypto.openString(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)))
            .filter { File(dir(ctx), it.file).exists() }.also { entries.value = it }

    fun save(ctx: Context, list: List<SkinJournal.Entry>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, com.holysteps.app.data.LocalCrypto.sealString(SkinJournal.serialize(list))).apply()
        entries.value = list
    }

    fun delete(ctx: Context, e: SkinJournal.Entry) {
        File(dir(ctx), e.file).delete()
        save(ctx, load(ctx).filter { it.date != e.date })
    }

    /** Shrinks the camera's photo to at most 1080 px, turned upright, and keeps it as the day's picture. */
    @android.annotation.SuppressLint("ExifInterface")   // the platform reader is sound from API 24, the app's minimum
    fun keep(ctx: Context, tmp: File, date: String): Boolean = try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(tmp.path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 1080) sample *= 2
        val raw = BitmapFactory.decodeFile(tmp.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: throw IllegalStateException()
        val rot = when (android.media.ExifInterface(tmp.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f; android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f; android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
        }
        val bmp = if (rot == 0f) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rot) }, true)
        // Kept encrypted (LocalCrypto); the camera's temporary file is deleted below.
        val jpeg = java.io.ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        File(dir(ctx), SkinJournal.fileFor(date)).writeBytes(com.holysteps.app.data.LocalCrypto.seal(jpeg))
        true
    } catch (_: Exception) { false } finally { tmp.delete() }

    fun thumb(ctx: Context, e: SkinJournal.Entry, px: Int): Bitmap? = try {
        val bytes = com.holysteps.app.data.LocalCrypto.open(File(dir(ctx), e.file).readBytes())   // older photos are plain
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= px) s *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (_: Exception) { null }
}

@Composable
fun SkinJournalScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stored by SkinStore.entries.collectAsState()
    val list = stored ?: remember { SkinStore.load(context) }
    val today = todayString()
    val todayEntry = list.lastOrNull { it.date == today }
    val cycleDay = if (state.hasCycleData()) state.currentCycleDay else null
    val tmp = remember { File(SkinStore.dir(context), "capture.tmp") }
    var busy by remember { mutableStateOf(false) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (!ok) { tmp.delete(); return@rememberLauncherForActivityResult }
        busy = true
        scope.launch {
            val kept = withContext(Dispatchers.IO) { SkinStore.keep(context, tmp, today) }
            if (kept) SkinStore.save(context, SkinJournal.upsert(SkinStore.load(context), SkinJournal.Entry(today, SkinJournal.fileFor(today), todayEntry?.tags ?: emptySet(), cycleDay)))
            busy = false
        }
    }
    fun shoot() {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
            take.launch(uri)
        }
    }
    var leftDate by remember { mutableStateOf<String?>(null) }
    val patterns = remember(list, state.user.cycleLength) { SkinJournal.patterns(list, state.user.cycleLength) }
    val unlocked = state.user.canUse(Feature.CYCLE_INSIGHTS)
    val day = remember { SimpleDateFormat("EEE MMM d", Locale.US) }
    val ymd = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    fun pretty(d: String) = runCatching { day.format(ymd.parse(d)!!) }.getOrDefault(d)

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 80.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(headerBrush(Brush.verticalGradient(listOf(Color(0xFF3B0A2A), BgDark)))).padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                Column {
                    Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                    Spacer(Modifier.height(6.dp))
                    Text("🪞 SKIN JOURNAL", color = Rose, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Your skin, over time", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(4.dp))
                    Text("One photo a day in the same light, with a note or two. Compare any two days, and see how your skin follows your cycle. " +
                        "Photos stay on this phone only: never uploaded, never backed up.", color = Color(0xFFFCE7F3), fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
        item {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Rose.copy(alpha = 0.08f)) {
                Text(if (todayEntry == null) "Today" else "Today ✓" + (cycleDay?.let { " · cycle day $it" } ?: ""), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Rose).clickable(enabled = !busy) { shoot() }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Text(if (busy) "Saving…" else if (todayEntry == null) "📷 Take today's photo" else "📷 Retake today's photo", color = Color(0xFF500724), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Text("Tip: same spot, same window light, no makeup, for fair comparisons.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                if (todayEntry != null) {
                    Spacer(Modifier.height(10.dp))
                    Text("How does it feel today?", color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    TagRow(todayEntry.tags) { tag ->
                        val t = if (tag in todayEntry.tags) todayEntry.tags - tag else todayEntry.tags + tag
                        SkinStore.save(context, SkinJournal.upsert(SkinStore.load(context), todayEntry.copy(tags = t)))
                    }
                }
            }
        }
        if (state.tracksCycle() && list.size >= 3) item {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
                Text("🌙 Your skin and your cycle", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                if (!unlocked) {
                    Text("See which notes come with which part of your cycle.", color = TextSecondary, fontSize = 13.sp)
                    Text("👑 Unlock cycle insights", color = Color(0xFFFBBF24), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { viewModel.showPaywall(PaywallReason.CYCLE_INSIGHTS) }.padding(vertical = 4.dp))
                } else if (patterns.isEmpty()) Text("Keep noting how your skin feels; patterns show once a note has come up three times.", color = TextSecondary, fontSize = 13.sp)
                else patterns.forEach { p -> Text("• ${p.tag}: ${p.times} of ${p.of} times ${p.stretch.label}.", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
        if (list.size >= 2) item {
            val b = list.last()
            val a = list.firstOrNull { it.date == leftDate && it.date != b.date } ?: list.first()
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
                Text("Compare", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Tap any day below to put it on the left; your newest photo stays on the right.", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(a, b).forEach { e ->
                        Column(Modifier.weight(1f)) {
                            SkinThumb(e, 540, Modifier.fillMaxWidth().aspectRatio(0.8f))
                            Text(pretty(e.date) + (e.cycleDay?.let { " · day $it" } ?: ""), color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        items(list.reversed(), key = { it.date }) { e ->
            var confirm by remember { mutableStateOf(false) }
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.04f))
                    .clickable { leftDate = e.date }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkinThumb(e, 160, Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(pretty(e.date) + (e.cycleDay?.let { " · cycle day $it" } ?: ""), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (e.tags.isNotEmpty()) Text(e.tags.joinToString(" · "), color = TextMuted, fontSize = 12.sp)
                }
                Text(if (confirm) "Delete?" else "🗑", color = if (confirm) Color(0xFFFCA5A5) else TextMuted, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (confirm) SkinStore.delete(context, e) else confirm = true }.padding(8.dp))
            }
        }
        item {
            Text("A journal for your own eyes, not a skin check. For a mole or spot that changes, bleeds or worries you, see a doctor or dermatologist.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun TagRow(selected: Set<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkinJournal.TAGS.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { t ->
                    val on = t in selected
                    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Rose else NeutralOverlay(0.06f))
                        .border(1.dp, if (on) Rose else NeutralOverlay(0.1f), RoundedCornerShape(14.dp)).clickable { onToggle(t) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(t, color = if (on) Color(0xFF500724) else TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinThumb(e: SkinJournal.Entry, px: Int, modifier: Modifier) {
    val context = LocalContext.current
    var bmp by remember(e.date, e.file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(e.date, e.file) { bmp = withContext(Dispatchers.IO) { SkinStore.thumb(context, e, px) } }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.06f)), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), contentDescription = com.holysteps.app.i18n.tr("Skin photo from ${e.date}"), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            ?: Text("🪞", fontSize = 18.sp)
    }
}
