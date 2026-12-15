package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.*
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*

// ═══════════════════════════════════════════════════════════════════════════════
// Christian music: four instrumental public-domain hymns the phone plays by itself, and the person's own audio files,
// played where they are. Nothing is streamed, downloaded or uploaded, and the app ships no copyrighted songs.
// ═══════════════════════════════════════════════════════════════════════════════

private fun mmss(ms: Int): String {
    val s = (ms.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun MusicScreen(onBack: () -> Unit, full: Boolean, onPaywall: () -> Unit, startTab: Int = 0,
                /** "gospel", "hymns" or "mine": that one kind only, with no tabs to the others. null shows them all. */
                mode: String? = null, onOpenMine: (() -> Unit)? = null) {
    val context = LocalContext.current
    val player by MusicPlayer.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(when (mode) { "hymns" -> 1; "mine" -> 2; "gospel" -> 0; else -> startTab }) }
    val allHymns = remember { (SUNG_HYMNS + COUNTRY_GOSPEL).map { sungHymnItem(it) } + HYMNS.map { hymnItem(it) } }
    var need by rememberSaveable { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf(MyMusicStore.load(context)) }
    var note by rememberSaveable { mutableStateOf("") }
    // Worship music the admins add from the console (served from HolySteps). Empty when there's none or the phone is offline.
    var libMusic by remember { mutableStateOf<List<com.holysteps.app.data.ContentLibrary.Item>>(emptyList()) }
    var libHymns by remember { mutableStateOf<List<com.holysteps.app.data.ContentLibrary.Item>>(emptyList()) }
    var libLoading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        libMusic = com.holysteps.app.data.ContentLibrary.catalog(context, "music")
        libHymns = com.holysteps.app.data.ContentLibrary.catalog(context, "hymn")
        libLoading = false
    }

    // Free plays one song/hymn/own track (the first); the Faith plan opens them all. Server-library tabs aren't gated here.
    // The free ones: the first worship song, the first hymn and the first of your own tracks, wherever they appear
    // (a filtered list's first song isn't automatically free).
    val freeIds = buildSet {
        WORSHIP_TRACKS.firstOrNull()?.let { add(worshipItem(it).id) }
        HYMNS.firstOrNull()?.let { add(hymnItem(it).id) }
        tracks.firstOrNull()?.let { add(it.toItem().id) }
    }
    fun lockedId(id: String) = !full && id !in freeIds
    fun playGated(items: List<MusicItem>, index: Int, shuffle: Boolean) {
        if (full) { MusicPlayer.play(context, items, index, shuffle); return }
        val target = items.getOrNull(index)
        if (!shuffle && target != null && target.id in freeIds) MusicPlayer.play(context, listOf(target), 0, false)
        else if (!shuffle && index == 0 && items.any { it.id in freeIds }) MusicPlayer.play(context, items.filter { it.id in freeIds }.take(1), 0, false)
        else onPaywall()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val added = ArrayList<MyTrack>()
        var failed = 0
        uris.forEach { uri ->
            val kept = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); true
            }.getOrDefault(false)
            if (!kept) { failed++; return@forEach }
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
            added += MyTrack(uri.toString(), trackTitleFromName(name))
        }
        val merged = mergeMyTracks(tracks, added)
        MyMusicStore.save(context, merged)
        tracks = merged
        note = when {
            failed > 0 -> "$failed file${if (failed == 1) "" else "s"} couldn't be kept. Pick them from Files or Downloads instead."
            merged.size >= MAX_MY_TRACKS -> "Your list is full at $MAX_MY_TRACKS tracks."
            else -> ""
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 44.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
            Column {
                Text(when (mode) { "gospel" -> "🎶 Gospel songs"; "hymns" -> "🎼 Hymns"; "mine" -> "🎧 Your music"; else -> "🎶 Christian music" },
                    color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(when (mode) { "gospel" -> "Songs on Bible passages, no streaming"; "hymns" -> "Classic hymns, sung and instrumental";
                    "mine" -> "Songs from your phone"; else -> "Hymns and your own music, no streaming" }, color = TextMuted, fontSize = 12.sp)
            }
            if (mode == "gospel" && onOpenMine != null) {
                Spacer(Modifier.weight(1f))
                Text("Your music ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onOpenMine() })
            }
        }

        if (player.active) PlayerCard(player)

        if (mode == null) TabRow(selectedTabIndex = tab, containerColor = Color.Transparent, contentColor = PurpleText) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Gospel") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Hymns") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Mine (${tracks.size})") })
            if (libLoading || libMusic.isNotEmpty())
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Library") })
        } else if (mode == "gospel" && libMusic.isNotEmpty()) {
            // Both are gospel songs: the ones built in, and the new ones added on the server.
            TabRow(selectedTabIndex = if (tab == 3) 1 else 0, containerColor = Color.Transparent, contentColor = PurpleText) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Songs") })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("New songs") })
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            if (tab == 0) {
                val picked = MusicNeed.values().firstOrNull { it.name == need }
                val shown = if (picked == null) WORSHIP_TRACKS else tracksForNeed(picked)
                Text("What are you carrying today?", color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MusicChip("All", picked == null) { need = null }
                    MusicNeed.values().forEach { n -> MusicChip("${n.emoji} ${n.label}", picked == n) { need = if (picked == n) null else n.name } }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MusicAction("Play ${if (picked == null) "all" else "these"}", Icons.Default.PlayArrow) { playGated(shown.map { worshipItem(it) }, 0, false) }
                    MusicAction("Shuffle", Icons.Default.Shuffle) { playGated(shown.map { worshipItem(it) }, 0, true) }
                }
                Spacer(Modifier.height(12.dp))
                shown.forEachIndexed { i, t ->
                    val current = player.active && player.currentId == "worship:${t.id}"
                    val lockedRow = lockedId(worshipItem(t).id)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                            .then(if (lockedRow) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { playGated(shown.map { worshipItem(it) }, i, false) }).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (lockedRow) Icons.Default.Lock else if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, if (lockedRow) "Locked" else null, tint = if (lockedRow) TextMuted else PurpleText)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                if (!full && !lockedRow) Text("Free", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(t.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(t.about, color = TextSecondary, fontSize = 12.sp)
                            }
                            Text(mmss(t.seconds * 1000), color = TextMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(t.scripture, color = TextMuted, fontSize = 11.sp)
                    }
                }
                Text(
                    "These songs are built on Bible passages and live inside the app, so they play with no signal. They suggest themselves in Freedom, Walk and Audio too, and which song goes with what you're facing stays on this phone.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp
                )
            } else if (tab == 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MusicAction("Play all", Icons.Default.PlayArrow) { playGated(allHymns, 0, false) }
                    MusicAction("Shuffle", Icons.Default.Shuffle) { playGated(allHymns, 0, true) }
                }
                Spacer(Modifier.height(12.dp))
                Text("Sung hymns", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                SUNG_HYMNS.forEachIndexed { i, t ->
                    val item = sungHymnItem(t)
                    val current = player.active && player.currentId == item.id
                    val lockedRow = lockedId(item.id)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                            .then(if (lockedRow) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { playGated(allHymns, i, false) }).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (lockedRow) Icons.Default.Lock else if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, if (lockedRow) "Locked" else null, tint = if (lockedRow) TextMuted else PurpleText)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                if (!full && !lockedRow) Text("Free", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(t.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(t.about, color = TextSecondary, fontSize = 12.sp)
                            }
                            Text(mmss(t.seconds * 1000), color = TextMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(t.scripture, color = TextMuted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Country gospel", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                COUNTRY_GOSPEL.forEachIndexed { i0, t ->
                    val i = SUNG_HYMNS.size + i0
                    val item = sungHymnItem(t)
                    val current = player.active && player.currentId == item.id
                    val lockedRow = lockedId(item.id)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                            .then(if (lockedRow) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { playGated(allHymns, i, false) }).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (lockedRow) Icons.Default.Lock else if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, if (lockedRow) "Locked" else null, tint = if (lockedRow) TextMuted else PurpleText)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                if (!full && !lockedRow) Text("Free", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(t.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(t.about, color = TextSecondary, fontSize = 12.sp)
                            }
                            Text(mmss(t.seconds * 1000), color = TextMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(t.scripture, color = TextMuted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Instrumental hymns", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                HYMNS.forEachIndexed { i0, h ->
                    val i = SUNG_HYMNS.size + COUNTRY_GOSPEL.size + i0
                    val current = player.active && player.currentId == "hymn:${h.id}"
                    val lockedRow = lockedId(hymnItem(h).id)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                            .then(if (lockedRow) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { playGated(allHymns, i, false) }).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (lockedRow) Icons.Default.Lock else if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, if (lockedRow) "Locked" else null, tint = if (lockedRow) TextMuted else PurpleText)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                if (!full && !lockedRow) Text("Free", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(h.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(h.subtitle, color = TextMuted, fontSize = 12.sp)
                            }
                            Text(mmss((hymnSeconds(h) * 1000).toInt()), color = TextMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(h.blurb, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                Text(
                    "These tunes are old public-domain melodies, played by a synthesizer on your phone, so they're instrumental. The first play of a hymn takes a moment while it's made.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp
                )
                if (libHymns.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Text("Recorded hymns", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    libHymns.forEachIndexed { i, item ->
                        val current = player.active && player.currentId == "lib:${item.id}"
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                                .then(if (item.premium && !full) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { MusicPlayer.play(context, libHymns.filter { m -> full || !m.premium }.map { m -> m.toMusicItem(context) }, libHymns.filter { m -> full || !m.premium }.indexOf(item).coerceAtLeast(0), false) }).padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, null, tint = PurpleText)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    val sub = listOf(item.author, item.category).filter { s -> s.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotBlank()) Text(sub, color = TextSecondary, fontSize = 12.sp)
                                }
                                if (item.premium) Text("Premium", color = TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("These hymns are recordings added by HolySteps and streamed, so the first play needs a connection.",
                        color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            } else if (tab == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MusicAction("Add songs", Icons.Default.Add) { picker.launch(arrayOf("audio/*")) }
                    if (tracks.isNotEmpty()) {
                        MusicAction("Play all", Icons.Default.PlayArrow) { playGated(tracks.map { it.toItem() }, 0, false) }
                        MusicAction("Shuffle", Icons.Default.Shuffle) { playGated(tracks.map { it.toItem() }, 0, true) }
                    }
                }
                if (note.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(note, color = Color(0xFFF59E0B), fontSize = 12.sp) }
                Spacer(Modifier.height(12.dp))
                if (tracks.isEmpty()) {
                    Text(
                        "Add worship songs you already own (MP3, M4A, WAV and more) from your phone. HolySteps only remembers where each file is and its name. Nothing is copied or uploaded.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
                tracks.forEachIndexed { i, t ->
                    val current = player.active && player.currentId == "file:${t.uri}"
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface)
                            .then(if (lockedId(t.toItem().id)) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { playGated(tracks.map { it.toItem() }, i, false) }).padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val lockedRow = lockedId(t.toItem().id)
                        Icon(if (lockedRow) Icons.Default.Lock else if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.MusicNote, if (lockedRow) "Locked" else null, tint = if (lockedRow) TextMuted else PurpleText)
                        Spacer(Modifier.width(10.dp))
                        Text(t.title, color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(t.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            val left = tracks.filterNot { it.uri == t.uri }
                            MyMusicStore.save(context, left); tracks = left
                        }) { Icon(Icons.Default.Close, "Remove from list", tint = TextMuted) }
                    }
                }
            } else {
                // Library: worship music the admins add from the console, served from HolySteps.
                if (libLoading && libMusic.isEmpty()) {
                    Text("Loading…", color = TextMuted, fontSize = 13.sp)
                } else if (libMusic.isEmpty()) {
                    Text("No library music yet. Worship music added in the HolySteps console shows up here.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MusicAction("Play all", Icons.Default.PlayArrow) { val ok = libMusic.filter { m -> full || !m.premium }; if (ok.isEmpty()) onPaywall() else MusicPlayer.play(context, ok.map { m -> m.toMusicItem(context) }, 0, false) }
                        MusicAction("Shuffle", Icons.Default.Shuffle) { val ok = shuffleableLibrary(libMusic, full); if (ok.isEmpty()) onPaywall() else MusicPlayer.play(context, ok.map { m -> m.toMusicItem(context) }, 0, true) }
                    }
                    Spacer(Modifier.height(12.dp))
                    libMusic.forEachIndexed { i, item ->
                        val current = player.active && player.currentId == "lib:${item.id}"
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                                .then(if (item.premium && !full) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.HYMNS) else Modifier.clickable { MusicPlayer.play(context, libMusic.filter { m -> full || !m.premium }.map { m -> m.toMusicItem(context) }, libMusic.filter { m -> full || !m.premium }.indexOf(item).coerceAtLeast(0), false) }).padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (current && player.playing) Icons.Default.GraphicEq else Icons.Default.PlayArrow, null, tint = PurpleText)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    val sub = listOf(item.author, item.category).filter { s -> s.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotBlank()) Text(sub, color = TextSecondary, fontSize = 12.sp)
                                }
                                if (item.premium) Text("Premium", color = TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("This music is added by HolySteps and streamed, so the first play of a song needs a connection.",
                        color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun MyTrack.toItem() = MusicItem("file:$uri", title, "My music", MusicSource.DeviceFile(uri))

/** Turns a server library item into a playable track: the on-phone copy if it's been saved, otherwise its stream URL. */
private fun com.holysteps.app.data.ContentLibrary.Item.toMusicItem(context: android.content.Context): MusicItem {
    val uri = com.holysteps.app.data.ContentLibrary.cachedFile(context, this)
        ?.let { android.net.Uri.fromFile(it).toString() } ?: url
    return MusicItem("lib:$id", title, author.ifBlank { category.ifBlank { "HolySteps" } }, MusicSource.DeviceFile(uri))
}

@Composable
private fun MusicAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(PurplePrimary.copy(alpha = 0.14f)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = PurpleText, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlayerCard(s: MusicPlayer.State) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val progress = if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.sleepEndMs) {
        while (s.sleepEndMs > 0L) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(15_000) }
    }
    val sleepLeft = if (s.sleepEndMs > 0L) ((s.sleepEndMs - now) / 60_000L + 1).coerceAtLeast(1) else 0L

    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)) {
        Text(
            if (s.loading) "Getting ready…" else s.title,
            color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(if (s.error.isNotBlank()) s.error else s.subtitle, color = if (s.error.isNotBlank()) Color(0xFFF59E0B) else TextMuted, fontSize = 12.sp, maxLines = 2)
        Slider(
            value = dragging ?: progress,
            onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let { MusicPlayer.seekTo((it * s.durationMs).toInt()) }; dragging = null },
            enabled = !s.loading && s.durationMs > 0
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(mmss(((dragging ?: progress) * s.durationMs).toInt()), color = TextMuted, fontSize = 11.sp)
            Text(mmss(s.durationMs), color = TextMuted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { MusicPlayer.setShuffle(!s.shuffle) }) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (s.shuffle) PurpleText else TextMuted) }
            IconButton(onClick = { MusicPlayer.previous() }) { Icon(Icons.Default.SkipPrevious, "Previous", tint = TextPrimary) }
            IconButton(onClick = { MusicPlayer.toggle() }, modifier = Modifier.size(52.dp)) {
                Icon(if (s.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (s.playing) "Pause" else "Play", tint = PurpleText, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = { MusicPlayer.next() }) { Icon(Icons.Default.SkipNext, "Next", tint = TextPrimary) }
            IconButton(onClick = { MusicPlayer.setRepeat(!s.repeat) }) { Icon(Icons.Default.Repeat, "Repeat", tint = if (s.repeat) PurpleText else TextMuted) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.VolumeUp, null, tint = TextMuted, modifier = Modifier.size(18.dp))
            Slider(value = s.volume, onValueChange = { MusicPlayer.setVolume(it) }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (sleepLeft > 0) "Stops in $sleepLeft min" else "Sleep timer", color = TextMuted, fontSize = 12.sp)
            listOf(15, 30, 60).forEach { m -> MusicChip("$m", false) { MusicPlayer.setSleepTimer(m) } }
            MusicChip("Off", s.sleepEndMs == 0L) { MusicPlayer.setSleepTimer(0) }
            Spacer(Modifier.weight(1f))
            MusicChip("Stop", false) { MusicPlayer.stop() }
        }
    }
}

@Composable
private fun MusicChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) PurplePrimary.copy(alpha = 0.25f) else NeutralOverlay(0.06f))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(label, color = if (selected) PurpleText else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

/** The card on the Audio Sanctuary home that opens this screen. */
@Composable
fun MusicEntryCard(onClick: () -> Unit) {
    val player by MusicPlayer.state.collectAsState()
    com.holysteps.app.ui.components.GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clickable(onClick = onClick),
        glow = HarmonyRingFaith
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎶", fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Christian music", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    if (player.active) "Playing: ${player.title}" else "Worship songs, hymns and your own music",
                    color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = HarmonyAccent)
        }
    }
}

/** Song suggestions for a moment, used inside Freedom (urge, after a slip, home), Walk and Audio. [kind] is only passed from inside Freedom. */
@Composable
fun MusicForMoment(phase: MusicPhase, kind: com.holysteps.app.data.FreedomKind?, onDark: Boolean, onMore: () -> Unit, full: Boolean, modifier: Modifier = Modifier) {
    // Christian music is part of faith mode only.
    if (!com.holysteps.app.data.LocalContentMode.current.isFaith) return
    val context = LocalContext.current
    val player by MusicPlayer.state.collectAsState()
    val picks = remember(phase, kind) {
        val cal = java.util.Calendar.getInstance()
        recommendTracks(
            MusicContext(phase = phase, kindNeeds = kind?.musicNeeds().orEmpty(), hour = cal.get(java.util.Calendar.HOUR_OF_DAY), dayKey = cal.get(java.util.Calendar.DAY_OF_YEAR)),
            limit = 2
        )
    }
    val fg = if (onDark) Color.White else TextPrimary
    val sub = if (onDark) Color.White.copy(alpha = 0.7f) else TextSecondary
    val bg = if (onDark) Color.White.copy(alpha = 0.10f) else BgSurface
    val title = when (phase) {
        MusicPhase.URGE -> "Music for this moment"
        MusicPhase.AFTER_SLIP -> "A song for getting back up"
        MusicPhase.WALKING -> "Worship for your walk"
        MusicPhase.ANY -> "Music for today"
    }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(14.dp)) {
        Text("🎶 $title", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        picks.forEachIndexed { i, t ->
            val current = player.active && player.currentId == "worship:${t.id}"
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                    if (current) MusicPlayer.toggle() else {
                        // Without the Faith plan only the first worship song is free; the others open the plans.
                        val ok = playableMoment(picks, i, full)
                        if (ok.isEmpty()) com.holysteps.app.data.PlansSheet.open(com.holysteps.app.data.Feature.HYMNS.paywallReason())
                        else MusicPlayer.play(context, ok.map { worshipItem(it) }, ok.indexOf(t).coerceAtLeast(0), false)
                    }
                }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (current && player.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (current && player.playing) "Pause" else "Play", tint = if (onDark) Color.White else PurpleText)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(t.about, color = sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        TextButton(onClick = onMore, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text("More music", color = if (onDark) Color.White.copy(alpha = 0.85f) else PurpleText, fontSize = 13.sp)
        }
    }
}

/** What the Library's Shuffle may play: every song with the Faith plan, otherwise only the free ones (as "Play all"). */
internal fun shuffleableLibrary(items: List<com.holysteps.app.data.ContentLibrary.Item>, full: Boolean): List<com.holysteps.app.data.ContentLibrary.Item> =
    items.filter { full || !it.premium }
