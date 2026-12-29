package com.holysteps.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import com.holysteps.app.R
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.foundation.horizontalScroll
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

private const val PIN_VISION = "pinVision"

@Composable
internal fun visionPinned(): Boolean {
    val prefs = LocalContext.current.applicationContext.sealedPrefs("home_shortcuts")
    var pinned by remember(prefs) { mutableStateOf(prefs.getBoolean(PIN_VISION, false)) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
            if (key == null || key == PIN_VISION) pinned = source.getBoolean(PIN_VISION, false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        pinned = prefs.getBoolean(PIN_VISION, false)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return pinned
}

@Composable
internal fun VisionPinSwitch() {
    val prefs = LocalContext.current.applicationContext.sealedPrefs("home_shortcuts")
    val pinned = visionPinned()
    Row(Modifier.fillMaxWidth().toggleable(value = pinned, role = androidx.compose.ui.semantics.Role.Switch,
        onValueChange = { prefs.edit().putBoolean(PIN_VISION, it).apply() }).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("Show Vision Board in Your usual", color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = pinned, onCheckedChange = null)
    }
}

@Composable
internal fun VisionBoardLauncher(state: AppState, launch: @Composable (() -> Unit) -> Unit) {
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
    launch { open = true }
    if (!open) return
    LaunchedEffect(prefs) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { prefs.getString("board",null)?.let { VisionBook.decode(it) } ?: VisionBook() }.getOrNull()
        }
        if (loaded == null) {
            warn("My Vision Board · unavailable")
            open = false
        } else {
            year = current
            reflection = loaded.reflections[current].orEmpty()
            book = loaded
        }
    }
    val data = book ?: return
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
    var section by remember { mutableIntStateOf(0) }
    var filter by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<String?>(null) }
    if (open) {
        val selected = goals.find { it.id == detail }
        fun close() { if (selected != null) detail=null else if(note()) { open=false;book=null;section=0;filter=0 } }
        Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            VisionTheme {
                Column(Modifier.safeDrawingPadding().imePadding().widthIn(max=680.dp).fillMaxSize()) {
                    Row(modifier=Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick={close()}) { Text(if(selected==null) "Done" else "‹ Back") }
                        Spacer(Modifier.weight(1f))
                        if(selected != null) Text("Goal Details",fontWeight=FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if(selected == null) {
                            TextButton(onClick={select(current)}) { Text("This year") }
                            TextButton(onClick={
                                val intent=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(android.content.Intent.EXTRA_TEXT,goals.joinToString("\n"){it.title})
                                runCatching { ctx.startActivity(android.content.Intent.createChooser(intent,"Share goal titles")) }
                                    .onFailure {warn("No sharing app available.")}
                            },enabled=goals.isNotEmpty()){ Text("Share titles") }
                        } else TextButton(onClick={edit=selected}){Text("Edit")}
                    }
                    key(section,year,detail) {
                        LazyColumn(Modifier.fillMaxWidth(),contentPadding=PaddingValues(bottom=28.dp),
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            if(selected!=null) {
                                if(selected.milestones.isEmpty() && (!selected.finished || selected.guide!=null)) {
                                    item { VisionActions(selected){save(data.put(it))} }
                                }
                                item { VisionIdeaCard(selected,progress(selected)>=selected.total) }
                                item { VisionTile(selected,progress(selected),data.goals.any { it.origin==selected.id },
                                    {save(data.put(it))},{edit=selected},{removing=selected}) }
                            } else {
                                item { VisionHeader(year,section,{section=it},{select(it)}) }
                                if(section==0) item { VisionCollage(goals){detail=it.id} }
                                if(section==1) item {
                                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                        listOf("All (${goals.size})","In progress","Achieved","Pending").forEachIndexed { i,label ->
                                            FilterChip(selected=filter==i,onClick={filter=i},label={Text(label,fontSize=12.sp)})
                                        }
                                    }
                                }
                                if(section==2) item { VisionReport(goals,::progress) }
                                if(section==3) item {
                                    VisionPanel {
                                        Text("My highlights",fontWeight=FontWeight.Bold,fontSize=20.sp)
                                        OutlinedTextField(reflection,{reflection=it},label={Text("What are you proud of this year?")},minLines=3,modifier=Modifier.fillMaxWidth())
                                        Button(onClick={note()}){Text("Save reflection")}
                                    }
                                }
                                if(section<2) item {
                                    VisionPrimary("+  Create New Goal") { edit=VisionGoal(year,pending=true) }
                                }
                                if(section==0 && first!=null) item { VisionIdeaCard(first,false) }
                                val shown=goals.filter {
                                    val done=progress(it)>=it.total
                                    val status=if(done) 2 else if(it.pending) 3 else 1
                                    section==0 || (section==1 && (filter==0 || filter==status)) || (section==3 && (done || it.memory.isNotBlank()))
                                }
                                items(shown,key={it.id}) { g ->
                                    VisionPreview(g,progress(g),{detail=g.id},{save(data.put(it))})
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    edit?.let { draft -> VisionEditor(draft, data.goals.none { it.id==draft.id }, {edit=null}) {
        if(save(data.put(it))) { edit=null;filter=0 }
    } }
    removing?.let { g ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("Delete this vision?") }, text = { Text(g.title) },
            confirmButton = { TextButton(onClick = { if (save(data.copy(goals = data.goals - g))) { removing = null; detail = null } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } })
    }
}

@Composable
private fun VisionTile(g: VisionGoal, value: Int, copied: Boolean, save: (VisionGoal) -> Unit, edit: () -> Unit, remove: () -> Unit) {
    val done = value >= g.total
    VisionPanel {
        VisionPhoto(g.photo)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.category.uppercase(), color = purpleBoard, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            TextButton(onClick = edit) { Text("Edit") }
            TextButton(onClick = remove) { Text("Delete") }
        }
        if(g.due.isNotEmpty()) Text("Target date · "+g.due)
        Text(g.title, color = inkBoard, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        if (g.inspiration.isNotBlank()) Text(g.inspiration, color = inkBoard, modifier = Modifier.padding(top = 8.dp))
        val fraction by androidx.compose.animation.core.animateFloatAsState((value.toFloat()/g.total).coerceIn(0f,1f),label="Goal progress")
        LinearProgressIndicator(progress = { fraction },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), color = if (done) greenBoard else purpleBoard)
        if(g.total>1) Text("$value / ${g.total} · " + (if (g.metric == "Manual") "Milestones" else g.route?.unit ?: g.metric) +
            (if (done) " · Achieved!" else ""), color = purpleBoard)
        g.route?.let { VisionGuide(g,it,save) }
        if(g.route==null && !done) VisionReminder()
        g.milestones.forEach { m ->
            val checked = m in g.checked
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                value = checked,
                role = androidx.compose.ui.semantics.Role.Checkbox,
                onValueChange = { enabled ->
                    save(g.copy(checked = if (enabled) g.checked + m else g.checked - m, finished = false))
                }
            ), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, null); Spacer(Modifier.width(10.dp)); Text(m, color = inkBoard)
            }
        }
        if (g.metric == "Manual" && g.milestones.isEmpty()) OutlinedButton(onClick = { save(g.marked(!done,todayString())) }) {
            Text(if (done) "Reopen vision" else "Mark achieved")
        }
        if (g.memory.isNotBlank()) Text("My story\n${g.memory}", modifier = Modifier.padding(vertical = 8.dp), color = inkBoard)
        var note by remember(g.id,g.memory) { mutableStateOf("") }
        OutlinedTextField(note,{note=it},label={Text("What changed today?")},modifier=Modifier.fillMaxWidth())
        TextButton(enabled=note.isNotBlank(),onClick={
            val entry=todayString()+"  ·  "+note.trim()
            save(g.copy(memory=listOf(entry,g.memory).filter { it.isNotEmpty() }.joinToString("\n\n")))
        }){ Text("Add reflection") }
        if (!done && g.year < 9999) TextButton(onClick = { save(g.nextYear()) }, enabled = !copied) {
            Text((if (copied) "Carried to " else "Carry forward to ") + (g.year + 1))
        }
    }
}

@Composable
private fun VisionEditor(initial: VisionGoal, isNew:Boolean, close: () -> Unit, save: (VisionGoal) -> Unit) {
    var goal by remember { mutableStateOf(initial) }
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
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        VisionTheme {
            Column(Modifier.safeDrawingPadding().imePadding().widthIn(max=640.dp).fillMaxSize()) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=close){Text("Cancel")}
                    Text(if(isNew)"Create a New Goal" else "Edit Goal",fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f))
                    TextButton(enabled=!busy && goal.title.isNotBlank(),onClick={
                        save(goal.copy(title=goal.title.trim()))
                    }) { Text(if(busy)"Preparing photo…" else "Save Goal",fontWeight=FontWeight.Bold) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    Text("What do you want to achieve?",fontWeight=FontWeight.Bold,fontSize=18.sp)
                    OutlinedTextField(goal.title,{goal=goal.copy(title=it)},placeholder={Text("Buy my first home")},modifier=Modifier.fillMaxWidth())
                    Row {
                        TextButton(onClick={picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))},enabled=!busy){
                            Text(if(goal.photo.isEmpty())"+ Add photo" else "Change photo")
                        }
                        if(goal.photo.isNotEmpty()) TextButton(onClick={goal=goal.copy(photo="")}){Text("Remove photo")}
                    }
                    VisionPhoto(goal.photo)
                    Text("Category · Optional",fontWeight=FontWeight.Bold)
                    VisionGoal.categories.chunked(4).forEach { row ->
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            row.forEach { category ->
                                Surface(onClick={goal=goal.copy(category=category)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(10.dp),color=Color.White,
                                    border=androidx.compose.foundation.BorderStroke(1.dp,if(goal.category==category)purpleBoard else inkBoard.copy(alpha=.12f))) {
                                    Column(Modifier.padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                        Text(symbol(category),fontSize=22.sp)
                                        Text(category,fontSize=12.sp,fontWeight=FontWeight.SemiBold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                                    }
                                }
                            }
                            repeat(4-row.size){Spacer(Modifier.weight(1f))}
                        }
                    }
                    OutlinedTextField(goal.inspiration,{goal=goal.copy(inspiration=it)},label={Text("Why this matters to me (optional)")},modifier=Modifier.fillMaxWidth())
                    Row {
                        TextButton(onClick={
                            val day=runCatching { java.time.LocalDate.parse(goal.due) }.getOrDefault(java.time.LocalDate.of(goal.year,12,31))
                            fun millis(m:Int,d:Int)=java.util.Calendar.getInstance().apply { clear();set(goal.year,m,d) }.timeInMillis
                            android.app.DatePickerDialog(ctx,{_,y,m,d->goal=goal.copy(due=java.time.LocalDate.of(y,m+1,d).toString())},goal.year,day.monthValue-1,day.dayOfMonth).apply {
                                datePicker.minDate=millis(0,1)
                                datePicker.maxDate=millis(11,31)
                            }.show()
                        }){Text(goal.due.ifEmpty { "+ Add target date" })}
                        if(goal.due.isNotEmpty()) TextButton(onClick={goal=goal.copy(due="")}){Text("Remove date")}
                    }
                    if(!isNew) OutlinedTextField(goal.memory,{goal=goal.copy(memory=it)},label={Text("Notes")},modifier=Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(14.dp))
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
    Column(Modifier.padding(top=12.dp).fillMaxWidth().background(purpleBoard.copy(alpha=.09f),RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("My Roadmap",color=purpleBoard,fontWeight=FontWeight.Bold,fontSize=18.sp)
        Text(route.action(goal.target,goal.year,today),color=inkBoard)
        if(left>0) {
            Text("Next milestone  ·  ${route.milestone(goal.target)} of ${goal.target}",color=purpleBoard,fontWeight=FontWeight.Bold)
            if(days>0) {
                val date=route.deadline(goal.year).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
                Text("By $date  ·  $left left",color=inkBoard)
                Text(listOf(7,30).map { minOf(it,days) }.distinct().joinToString("    •    ") {
                    "Next $it days  +${route.pace(goal.target,goal.year,today,it)}"
                },color=inkBoard,fontSize=14.sp)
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
            Text("Last 7 days  +${route.lastWeek(today)}",color=purpleBoard)
            Text("What helped this week? Choose one thing to repeat. If your pace feels too fast, edit your deadline.",color=inkBoard)
            VisionReminder()
        }
    }
}

private val inkBoard = Color(0xFF1C103D)
private val purpleBoard = Color(0xFF6515AB)
private val greenBoard = Color(0xFF00865A)
private val paperBoard = Color(0xFFF9F8FD)
private val categorySymbols=listOf("🎯","❤","👪","💼","💰","🎓","🏢","✈","🤝","🏡","🌿","•••")
private fun symbol(c:String)=categorySymbols.getOrNull(VisionGoal.categories.indexOf(c)) ?: "🎯"

@Composable private fun VisionTheme(content:@Composable ()->Unit) {
    MaterialTheme(colorScheme=lightColorScheme(primary=purpleBoard,onPrimary=Color.White,surface=Color.White,onSurface=inkBoard,background=paperBoard,onBackground=inkBoard)) {
        Surface(Modifier.fillMaxSize(),color=paperBoard,contentColor=inkBoard) {
            Box(contentAlignment=Alignment.TopCenter) { content() }
        }
    }
}

@Composable private fun VisionPrimary(label:String,enabled:Boolean=true,click:()->Unit) {
    Button(onClick=click,enabled=enabled,modifier=Modifier.padding(horizontal=16.dp).fillMaxWidth().heightIn(min=52.dp),shape=RoundedCornerShape(13.dp)) {
        Text(label,fontWeight=FontWeight.Bold,fontSize=17.sp)
    }
}

@Composable private fun VisionPanel(content:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.padding(horizontal=16.dp).fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=Color.White,shadowElevation=2.dp) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}

@Composable private fun VisionHeader(year:Int,section:Int,change:(Int)->Unit,select:(Int)->Unit) {
    Column {
        Box(contentAlignment=Alignment.TopCenter) {
            Image(painterResource(R.drawable.vision_sun),null,Modifier.fillMaxWidth().height(172.dp),contentScale=ContentScale.Crop)
            Column(Modifier.padding(top=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text("My Vision Board",fontSize=26.sp,fontWeight=FontWeight.ExtraBold)
                Text("Vision, Goals & Growth",fontSize=15.sp,fontWeight=FontWeight.Bold)
            }
        }
        Row(Modifier.offset(y=(-22).dp).padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("My Board","My Goals","Progress","Highlights").forEachIndexed { i,label ->
                Surface(onClick={change(i)},modifier=Modifier.weight(1f),color=Color.White,shadowElevation=3.dp,
                    shape=RoundedCornerShape(12.dp),border=if(section==i) androidx.compose.foundation.BorderStroke(1.dp,purpleBoard) else null) {
                    Column(Modifier.heightIn(min=84.dp).padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        Text(listOf("🖼","🎯","📊","🏆")[i],fontSize=24.sp)
                        Text(label,fontWeight=FontWeight.Bold,fontSize=12.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={select(year-1)},enabled=year>1900){Text("‹",fontSize=24.sp)}
            Text("My $year "+listOf("Vision","Goals","Progress","Highlights")[section],fontWeight=FontWeight.Bold,fontSize=21.sp)
            TextButton(onClick={select(year+1)},enabled=year<9999){Text("›",fontSize=24.sp)}
        }
    }
}

@Composable private fun VisionCollage(goals:List<VisionGoal>,select:(VisionGoal)->Unit) {
    val photos=goals.filter { it.photo.isNotEmpty() }
    val images=listOf(R.drawable.vision_0,R.drawable.vision_1,R.drawable.vision_2,R.drawable.vision_3,R.drawable.vision_4,R.drawable.vision_5)
    Column(Modifier.padding(horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        repeat(maxOf(2,(photos.size+2)/3)) { row ->
            Row {
                repeat(3) { col ->
                    val i=row*3+col
                    val g=photos.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1.1f).rotate(if(i%2==0) -3f else 3f).background(Color.White)
                        .padding(2.dp).clip(RoundedCornerShape(2.dp)).clickable(enabled=g!=null){g?.let(select)}) {
                        val bmp=remember(g?.photo) { g?.let { runCatching {
                            val b=Base64.decode(it.photo,Base64.NO_WRAP)
                            BitmapFactory.decodeByteArray(b,0,b.size)?.asImageBitmap()
                        }.getOrNull() } }
                        if(bmp!=null) Image(bmp,g?.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                        else Image(painterResource(images[i%6]),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                    }
                }
            }
        }
        Text(goals.map { it.category }.distinct().joinToString("  •  ").ifBlank { "What do you want to achieve?" },
            modifier=Modifier.padding(top=14.dp),fontStyle=androidx.compose.ui.text.font.FontStyle.Italic,fontWeight=FontWeight.SemiBold)
    }
}

@Composable private fun VisionPreview(g:VisionGoal,value:Int,details:()->Unit,change:(VisionGoal)->Unit) {
    val done=value>=g.total
    VisionPanel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(symbol(g.category),fontSize=24.sp)
            Column(Modifier.weight(1f).padding(horizontal=10.dp)){
                Text(g.title,fontWeight=FontWeight.Bold,fontSize=17.sp)
                Text(g.category,color=purpleBoard,fontSize=13.sp)
            }
            if(g.metric=="Manual" && g.milestones.isEmpty()) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick={menu=true}) { Text(if(done)"Achieved ▾" else if(g.pending)"Pending ▾" else "In progress ▾",fontSize=12.sp) }
                    DropdownMenu(menu,{menu=false}) {
                        listOf("Pending","In progress","Achieved").forEachIndexed { i,label ->
                            DropdownMenuItem(text={Text(label)},onClick={
                                menu=false
                                change(g.marked(i==2,todayString()).copy(pending=i==0))
                            })
                        }
                    }
                }
            } else Text(if(done)"Achieved" else "In progress",color=greenBoard,fontWeight=FontWeight.Bold,fontSize=12.sp)
        }
        if(g.total>1) LinearProgressIndicator(progress={ (value.toFloat()/g.total).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),color=greenBoard)
        if(done && g.achievedOn.isNotBlank()) Text("Achieved · "+g.achievedOn,color=greenBoard)
        else if(g.due.isNotBlank()) Text("Target date · ${g.due}")
        Row(verticalAlignment=Alignment.CenterVertically) {
            if(g.metric=="Manual") Button(onClick={
                change(g.marked(!done,todayString()))
            },modifier=Modifier.weight(1f),shape=RoundedCornerShape(10.dp),contentPadding=PaddingValues(6.dp)){
                Text(if(done)"Reopen" else "✓ Mark complete",fontSize=13.sp)
            }
            TextButton(onClick=details,modifier=Modifier.weight(1f)){Text(if(done)"View Details" else "View steps")}
        }
    }
}

@Composable private fun VisionReport(goals:List<VisionGoal>,value:(VisionGoal)->Int) {
    val done=goals.filter { value(it)>=it.total }
    val pending=goals.count { it.pending && it !in done }
    val ratio=done.size.toFloat()/maxOf(1,goals.size)
    VisionPanel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Box(contentAlignment=Alignment.Center) {
                CircularProgressIndicator(progress={ratio},modifier=Modifier.size(120.dp),strokeWidth=10.dp,color=greenBoard,trackColor=paperBoard)
                Text("${kotlin.math.round(ratio*100).toInt()}%",fontWeight=FontWeight.Bold,fontSize=25.sp)
            }
            Column(Modifier.padding(start=18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("${goals.size} total goals")
                Text("$pending pending")
                Text("${goals.size-done.size-pending} in progress")
                Text("${done.size} completed")
            }
        }
        Text("Category progress",fontWeight=FontWeight.Bold,fontSize=18.sp)
        goals.groupBy { it.category }.forEach { (c,group) ->
            val n=done.count { it.category==c }
            Text("${symbol(c)} $c   $n of ${group.size}")
            LinearProgressIndicator(progress={n.toFloat()/group.size},color=greenBoard,modifier=Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun VisionReminder() {
    val ctx=LocalContext.current
            OutlinedButton(onClick={
                val whenMs=java.time.ZonedDateTime.now().plusWeeks(1).toInstant().toEpochMilli()
                val intent=android.content.Intent(android.content.Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,whenMs)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,whenMs+600000L)
                    .putExtra(android.provider.CalendarContract.Events.TITLE,"Weekly review")
                runCatching { ctx.startActivity(intent) }.onFailure {Toast.makeText(ctx,"No calendar app available.",Toast.LENGTH_SHORT).show()}
            }){Text("Add next week’s review to calendar")}
}

@Composable private fun VisionIdeaCard(goal:VisionGoal, done:Boolean) {
    var index by remember(goal.id,done){mutableIntStateOf(0)}
    val day=java.time.LocalDate.now()
    val ideas=remember(goal.title,goal.category,goal.due,day,done){goal.ideas(done,day.toString())}
    VisionPanel {
        Text(if(done)"Celebrate your goal" else "💡 Today’s idea",color=purpleBoard,fontWeight=FontWeight.Bold)
        Text(goal.title,fontWeight=FontWeight.Bold,fontSize=18.sp)
        Text(ideas[(day.dayOfYear-1+index)%ideas.size])
        TextButton(onClick={index=(index+1)%ideas.size}){Text("Another idea")}
    }
}

@Composable private fun VisionActions(goal:VisionGoal,save:(VisionGoal)->Unit) {
    var editing by remember(goal.id) { mutableStateOf(false) }
    var original by remember(goal.id) { mutableStateOf<String?>(null) }
    var draft by remember(goal.id) { mutableStateOf("") }
    fun edit(item:String?) { original=item; draft=item.orEmpty(); editing=true }
    val actions=remember(goal.title,goal.category,goal.guide) { goal.suggestedActions }
    val checks=goal.guideChecks
    val next=actions.firstOrNull { it !in checks }
    VisionPanel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("How to get there",fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            Text("${checks.size} of ${actions.size}",color=purpleBoard,fontWeight=FontWeight.Bold)
        }
        if(actions.isNotEmpty())LinearProgressIndicator(progress={checks.size.toFloat()/actions.size},color=greenBoard,modifier=Modifier.fillMaxWidth())
        actions.forEach { item ->
            val checked=item in checks
            var menu by remember(item) { mutableStateOf(false) }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min=48.dp).toggleable(value=checked,role=androidx.compose.ui.semantics.Role.Checkbox,onValueChange={save(goal.toggleAction(item))}),
                    verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(checked,null)
                    Column(Modifier.padding(start=10.dp)) {
                        if(item==next) Text("UP NEXT",color=purpleBoard,fontSize=11.sp,fontWeight=FontWeight.Bold)
                        Text(item,textDecoration=if(checked) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                    }
                }
                Box {
                    TextButton(onClick={menu=true},modifier=Modifier.semantics { contentDescription="Edit or remove $item" }) {Text("•••")}
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                        DropdownMenuItem(text={Text("Edit")},onClick={menu=false;edit(item)})
                        DropdownMenuItem(text={Text("Remove")},onClick={menu=false;save(goal.editAction(item,""))})
                    }
                }
            }
        }
        if(next==null && actions.isNotEmpty() && !goal.finished) Text("You finished your plan. Mark the goal complete when you reach it, or add another step.")
        TextButton(onClick={edit(null)}) { Text("+  Add a step") }
    }
    if(editing) AlertDialog(onDismissRequest={editing=false},title={Text(if(original==null)"Add a step" else "Edit step")},
        text={OutlinedTextField(draft,{draft=it},label={Text("What will you do?")},isError=draft.trim()!=original && draft.trim() in actions)},
        confirmButton={TextButton(enabled=draft.isNotBlank() && draft.trim() !in actions,onClick={save(goal.editAction(original,draft));editing=false}){Text("Save")}},
        dismissButton={TextButton(onClick={editing=false}){Text("Cancel")}})
}
