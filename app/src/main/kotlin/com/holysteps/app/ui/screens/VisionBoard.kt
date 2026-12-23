package com.holysteps.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal fun VisionBoardHome(state: AppState) {
    val ctx = LocalContext.current
    val today = todayString()
    val current = today.take(4).toInt()
    val prefs = remember(ctx) { ctx.sealedPrefs(VisionBook.FILE) }
    var book by remember { mutableStateOf<VisionBook?>(null) }
    var open by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<VisionGoal?>(null) }
    var removing by remember { mutableStateOf<VisionGoal?>(null) }
    var year by remember { mutableIntStateOf(current) }
    var reflection by remember { mutableStateOf("") }
    fun warn(message: String) { Toast.makeText(ctx,message,Toast.LENGTH_LONG).show() }
    LaunchedEffect(prefs) {
        book = withContext(Dispatchers.IO) {
            runCatching { prefs.getString("board",null)?.let { VisionBook.decode(it) } ?: VisionBook() }.getOrNull()
        }
    }
    val data = book
    if (data == null) {
        Text("My Vision Board · unavailable", color = TextMuted, modifier = Modifier.padding(20.dp))
        return
    }
    fun save(next: VisionBook): Boolean {
        val ok = runCatching {
            val raw = next.encode()
            raw.toByteArray().size <= 6_000_000 && prefs.edit().putString("board",raw).commit()
        }.getOrDefault(false)
        if (ok) book = next else warn("Couldn’t save. Check phone storage or reduce the number of photos.")
        return ok
    }
    fun note() = reflection == data.reflections[year].orEmpty() ||
        save(data.copy(reflections = data.reflections + (year to reflection)))
    fun select(y: Int) {
        if (note()) { year = y; reflection = data.reflections[y].orEmpty() }
    }
    val display = if (open) year else current
    val goals = data.goals.filter { it.year == display }
    val counts = if (goals.isEmpty()) emptyMap() else VisionBook.counts(state,display,today)
    fun progress(g: VisionGoal) = g.progress(counts[g.metric] ?: 0)
    val first = goals.firstOrNull { progress(it) < it.total }
    val count = goals.count { progress(it) >= it.total }
    val name = state.user.name.trim().substringBefore(" ").let { if (it.isBlank()) "" else "$it, " }
    val next = first?.milestones?.firstOrNull { it !in first.checked } ?: first?.title
    val line = when {
        goals.isEmpty() -> "What would you love to look back on this year?"
        first?.route != null -> name + first.route.action(first.target,year,java.time.LocalDate.now())
        next == null -> name + "you did it! What do you want to remember?"
        else -> name + "one small step for today could be “$next”."
    }
    val summary: @Composable () -> Unit = {
        GlassCard(Modifier.fillMaxWidth(), warm = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("My Vision Board", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text(if (open) "$display" else "$display  ›", color = GoldText, fontSize = 17.sp)
            }
            if (goals.isNotEmpty()) {
                Text("$count of ${goals.size} visions achieved", color = GoldText, modifier = Modifier.padding(vertical = 8.dp))
                LinearProgressIndicator(progress = { count.toFloat() / goals.size }, modifier = Modifier.fillMaxWidth(), color = GoldPrimary)
            }
            Text(line, color = TextSecondary, modifier = Modifier.padding(top = 10.dp))
        }
    }
    if (!open) Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).clickable {
        year = current; reflection = data.reflections[current].orEmpty(); open = true
    }) { summary() }
    if (open) {
        fun close() { if (note()) open = false }
        Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = BgSurface, contentColor = TextPrimary) {
                Column(Modifier.safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.widthIn(max = 680.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { select(year-1) }, enabled = year > 1900) { Text("‹ ${year-1}") }
                        TextButton(onClick = { select(current) }) { Text("This year") }
                        TextButton(onClick = { select(year+1) }, enabled = year < 9999) { Text("${year+1} ›") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { close() }) { Text("Done") }
                    }
                    LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item { summary() }
                        item { Button(onClick = { edit = VisionGoal(year,metric="Roadmap",route=VisionRoute()) }, modifier = Modifier.fillMaxWidth()) { Text("+  Add a vision") } }
                        items(goals, key = { it.id }) { g ->
                            VisionTile(g, progress(g), data.goals.any { it.origin == g.id },
                                { save(data.put(it)) }, { edit = g }, { removing = g })
                        }
                        if (goals.isNotEmpty() || year in data.reflections) item {
                            OutlinedTextField(reflection, { reflection = it }, label = { Text("$year reflection") },
                                placeholder = { Text("What changed in you this year?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            TextButton(onClick = { note() }, enabled = reflection != data.reflections[year].orEmpty()) { Text("Save reflection") }
                        }
                    }
                }
            }
        }
    }
    edit?.let { draft -> VisionEditor(draft, { edit = null }) { if (save(data.put(it))) edit = null } }
    removing?.let { g ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("Delete this vision?") }, text = { Text(g.title) },
            confirmButton = { TextButton(onClick = { if (save(data.copy(goals = data.goals - g))) removing = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } })
    }
}

@Composable
private fun VisionTile(g: VisionGoal, value: Int, copied: Boolean, save: (VisionGoal) -> Unit, edit: () -> Unit, remove: () -> Unit) {
    val done = value >= g.total
    GlassCard(Modifier.fillMaxWidth()) {
        VisionPhoto(g.photo)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.category.uppercase(), color = GoldText, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            TextButton(onClick = edit) { Text("Edit") }
            TextButton(onClick = remove) { Text("Delete") }
        }
        Text(g.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        if (g.inspiration.isNotBlank()) Text(g.inspiration, color = TextSecondary, modifier = Modifier.padding(top = 8.dp))
        val fraction by androidx.compose.animation.core.animateFloatAsState((value.toFloat()/g.total).coerceIn(0f,1f),label="Goal progress")
        LinearProgressIndicator(progress = { fraction },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), color = if (done) GreenPrimary else GoldPrimary)
        Text("$value / ${g.total} · " + (if (g.metric == "Manual") "Milestones" else g.route?.unit ?: g.metric) +
            (if (done) " · Achieved!" else ""), color = GoldText)
        g.route?.let { VisionGuide(g,it,save) }
        g.milestones.forEach { m ->
            val checked = m in g.checked
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                save(g.copy(checked = if (checked) g.checked - m else g.checked + m, finished = false))
            }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, null); Spacer(Modifier.width(10.dp)); Text(m, color = TextPrimary)
            }
        }
        if (g.metric == "Manual" && g.milestones.isEmpty()) OutlinedButton(onClick = { save(g.copy(finished = !done)) }) {
            Text(if (done) "Reopen vision" else "Mark achieved")
        }
        if (g.memory.isNotBlank()) Text("My story\n${g.memory}", modifier = Modifier.padding(vertical = 8.dp), color = TextSecondary)
        else if (done) TextButton(onClick = edit) { Text("Remember this moment") }
        if (!done && g.year < 9999) TextButton(onClick = { save(g.nextYear()) }, enabled = !copied) {
            Text((if (copied) "Carried to " else "Carry forward to ") + (g.year + 1))
        }
    }
}

@Composable
private fun VisionChoice(label: String, value: String, choices: List<String>, select: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { show = true }) { Text("$label · $value  ▾") }
        DropdownMenu(show, { show = false }) {
            choices.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { select(c); show = false }) }
        }
    }
}

@Composable
private fun VisionEditor(initial: VisionGoal, close: () -> Unit, save: (VisionGoal) -> Unit) {
    var goal by remember { mutableStateOf(initial) }
    var lines by remember { mutableStateOf(initial.milestones.joinToString("\n")) }
    var target by remember { mutableStateOf(initial.target.toString()) }
    var start by remember { mutableStateOf((initial.route?.start ?: 0).toString()) }
    var options by remember { mutableStateOf(false) }
    val validRoute = goal.route?.let { start.toIntOrNull()!=null && it.amount <= (target.toIntOrNull() ?: 0) } ?: true
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val photo = withContext(Dispatchers.IO) { runCatching { thumbnail(ctx,uri) }.getOrNull() }
            if (photo != null) goal = goal.copy(photo = photo)
            else Toast.makeText(ctx,"Choose another photo.",Toast.LENGTH_SHORT).show()
            busy = false
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = BgSurface, contentColor = TextPrimary) {
            Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = close) { Text("Cancel") }
                    Text("My vision · ${goal.year}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Button(enabled = validRoute && !busy && goal.title.isNotBlank() && (goal.metric == "Manual" || (target.toIntOrNull() ?: 0) in 1..100000000),
                        onClick = {
                            val ms = lines.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
                            save(goal.copy(title = goal.title.trim(), milestones = ms, checked = goal.checked.intersect(ms.toSet()),
                                finished = goal.finished && ms.isEmpty() && goal.metric == "Manual", target = target.toIntOrNull() ?: 30))
                        }) { Text("Save") }
                }
                OutlinedTextField(goal.title, { goal = goal.copy(title = it) }, label = { Text("What would you like to achieve?") }, modifier = Modifier.fillMaxWidth())
                goal.route?.let { r ->
                    if (r.entries.isEmpty()) VisionChoice("Measure",r.unit,VisionRoute.units) { goal=goal.copy(route=r.copy(unit=it)) }
                    OutlinedTextField(target,{target=it.filter(Char::isDigit).take(9)}, label={Text("Target · ${r.unit}")},
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,modifier=Modifier.fillMaxWidth())
                    val months = java.time.Month.values().map { it.getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.getDefault()) }
                    VisionChoice("Finish by",months[r.month-1],months) { goal=goal.copy(route=r.copy(month=months.indexOf(it)+1)) }
                    OutlinedTextField(start,{ start=it.filter(Char::isDigit).take(9);goal=goal.copy(route=r.copy(start=start.toIntOrNull() ?: 0)) },
                        label={Text("Starting amount")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,modifier=Modifier.fillMaxWidth())
                    val t=target.toIntOrNull() ?: 0
                    Text(if(validRoute && t in 1..100000000) r.action(t,goal.year,java.time.LocalDate.now())
                        else "Use a positive target up to 100 million and a starting amount within your goal.",color=TextSecondary)
                }
                TextButton(onClick={ options=!options }) {Text(if(options) "Personalize your goal  ▴" else "Personalize your goal  ▾")}
                if(options) {
                VisionChoice("Category",goal.category,VisionGoal.categories) { goal = goal.copy(category = it) }
                OutlinedTextField(goal.inspiration, { goal = goal.copy(inspiration = it) }, label = { Text("Why this matters to me") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                VisionPhoto(goal.photo)
                Row {
                    TextButton(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, enabled = !busy) { Text(if (busy) "Preparing…" else "Choose photo") }
                    if (goal.photo.isNotEmpty()) TextButton(onClick = { goal = goal.copy(photo = "") }) { Text("Remove photo") }
                }
                if(goal.route?.entries?.isEmpty()!=false) VisionChoice("Tracking",goal.metric,VisionGoal.metrics) {
                    goal=goal.copy(metric=it,route=if(it=="Roadmap") goal.route ?: VisionRoute(start=start.toIntOrNull() ?: 0) else null)
                }
                if (goal.route == null && goal.metric != "Manual") {
                    OutlinedTextField(target, { target = it.filter(Char::isDigit).take(9) }, label = { Text("Target") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Text("Counts recorded activity in this calendar year. Milestones are extra reminders.", color = TextSecondary)
                }
                OutlinedTextField(lines, { lines = it }, label = { Text("Optional steps, one per line") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(goal.memory, { goal = goal.copy(memory = it) }, label = { Text("Reflection") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun VisionPhoto(data: String) {
    if (data.isEmpty()) return
    val bitmap = remember(data) { runCatching {
        val bytes = Base64.decode(data, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.asImageBitmap()
    }.getOrNull() }
    if (bitmap != null) Image(bitmap, null, modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(14.dp)))
}

private fun thumbnail(ctx: Context, uri: Uri): String {
    val resolver = ctx.contentResolver
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
    require(options.outWidth > 0 && options.outHeight > 0)
    options.inJustDecodeBounds = false
    while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1) > 900)
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    val bmp = requireNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) })
    val orientation = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) } }.getOrNull()
    val matrix = Matrix().apply { postRotate(when (orientation) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }) }
    val rotated = Bitmap.createBitmap(bmp,0,0,bmp.width,bmp.height,matrix,true)
    val out = ByteArrayOutputStream()
    check(rotated.compress(Bitmap.CompressFormat.JPEG,72,out))
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
private fun VisionGuide(goal: VisionGoal, route: VisionRoute, save:(VisionGoal)->Unit) {
    val ctx=LocalContext.current
    val today=java.time.LocalDate.now()
    val key=today.toString()
    val left=(goal.target-route.amount).coerceAtLeast(0)
    val days=route.days(goal.year,today)
    var amount by remember(goal.id) { mutableStateOf("") }
    var review by remember(goal.id) { mutableStateOf(false) }
    Column(Modifier.padding(top=12.dp).fillMaxWidth().background(GoldPrimary.copy(alpha=.09f),RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("My Roadmap",color=GoldText,fontWeight=FontWeight.Bold,fontSize=18.sp)
        Text(route.action(goal.target,goal.year,today),color=TextPrimary)
        if(left>0) {
            Text("Next milestone  ·  ${route.milestone(goal.target)} of ${goal.target}",color=GoldText,fontWeight=FontWeight.Bold)
            if(days>0) {
                val date=route.deadline(goal.year).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
                Text("By $date  ·  $left left",color=TextSecondary)
                Text(listOf(7,30).map { minOf(it,days) }.distinct().joinToString("    •    ") {
                    "Next $it days  +${route.pace(goal.target,goal.year,today,it)}"
                },color=TextSecondary,fontSize=14.sp)
            }
            if(today.year==goal.year) {
                val n=amount.toIntOrNull() ?: 0
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(amount,{ amount=it.filter(Char::isDigit).take(9) },label={Text("Amount to add")},
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,modifier=Modifier.weight(1f))
                    Button(onClick={
                        save(goal.copy(route=route.copy(entries=route.entries+(key to ((route.entries[key] ?: 0)+n)))))
                        amount=""
                    },enabled=n in 1..left){Text("Log progress")}
                }
                if(amount.isNotEmpty() && n !in 1..left) Text("Enter a whole number from 1 to $left.")
            }
        }
        if(key in route.entries) TextButton(onClick={save(goal.copy(route=route.copy(entries=route.entries-key)))}) { Text("Undo today’s entries") }
        TextButton(onClick={review=!review}) {Text(if(review) "Weekly review  ▴" else "Weekly review  ▾")}
        if(review) {
            Text("Last 7 days  +${route.lastWeek(today)}",color=GoldText)
            Text("What helped this week? Choose one thing to repeat. If your pace feels too fast, edit your deadline.",color=TextSecondary)
            OutlinedButton(onClick={
                val whenMs=java.time.ZonedDateTime.now().plusWeeks(1).toInstant().toEpochMilli()
                val intent=android.content.Intent(android.content.Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,whenMs)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,whenMs+600000L)
                    .putExtra(android.provider.CalendarContract.Events.TITLE,"Weekly review")
                runCatching { ctx.startActivity(intent) }.onFailure {Toast.makeText(ctx,"No calendar app available.",Toast.LENGTH_SHORT).show()}
            }){Text("Add next week’s review to calendar")}
        }
    }
}
