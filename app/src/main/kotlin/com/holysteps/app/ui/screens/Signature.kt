package com.holysteps.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.holysteps.app.i18n.tr
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.R
import com.holysteps.app.data.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import com.holysteps.app.ui.components.HeaderSearchButton
import kotlin.math.roundToInt

internal val AppState.signatureLook: Boolean
    get() = themeMode == ThemeMode.DARK && !TeenMode.isTeen

@Composable
private fun BoxScope.Art(photo: Int) {
    Image(painterResource(photo), null, Modifier.matchParentSize(), Alignment.CenterEnd, ContentScale.Crop)
    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xC2000000),Color(0x6E000000),Color.Transparent)))
        .background(Brush.verticalGradient(0f to Color(0x70000000),.3f to Color.Transparent,.67f to Color.Transparent,1f to BgDark)))
}

@Composable
internal fun SignatureHeader(photo: Int, title: String, detail: String, navigate: (String) -> Unit,
                             action: String? = null, caption: String? = null, onAction: () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().heightIn(min = 224.dp)) {
        Art(photo)
        HeaderSearchButton(onClick = { navigate("search") }, modifier = Modifier.align(Alignment.TopEnd).padding(end=14.dp,top=20.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(start=20.dp,end=64.dp,top=62.dp,bottom=25.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Text(title, color=Color.White, fontSize=if (photo==R.drawable.prem_bible || photo==R.drawable.prem_strength) 32.sp else 30.sp, lineHeight=37.sp,fontFamily=FontFamily.Serif,fontWeight=FontWeight.SemiBold)
            if(detail.isNotBlank()) Text(detail,color=Color.White,fontSize=if(photo==R.drawable.prem_bible) 19.sp else 17.sp,lineHeight=24.sp,maxLines=4,
                fontFamily=HarmonySerif,fontStyle=FontStyle.Italic,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if(!caption.isNullOrBlank()) Text(caption,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            if(action!=null) SignatureButton(action,onAction)
        }
    }
}

@Composable
internal fun SignatureGreeting(greeting: String, name: String) {
    val line = tr(greeting)
    val title = buildAnnotatedString {
        if (line.endsWith(name) && name.isNotBlank()) {
            append(line.dropLast(name.length).trimEnd())
            append("\n")
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontSize = 35.sp)) { append(name) }
        } else append(line)
    }
    Text(title, color = Color.White, fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium)
}

@Composable
internal fun SignatureButton(label:String, click:()->Unit) {
    val shape=RoundedCornerShape(50)
    Row(Modifier.clip(shape).satinGold(shape).clickable(onClick=click).heightIn(min=48.dp).padding(horizontal=18.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        val glyph = when(label) {
            "Start a walk" -> Icons.Outlined.DirectionsWalk
            "Check in" -> Icons.Outlined.FavoriteBorder
            "My training" -> Icons.Outlined.FitnessCenter
            else -> Icons.Outlined.PlayArrow
        }
        Icon(glyph,null,Modifier.size(18.dp),tint=Color(0xFF261804))
        Text(label,Modifier.weight(1f,fill=false),color=Color(0xFF261804),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
        Icon(Icons.Outlined.ArrowForward,null,Modifier.size(19.dp),tint=Color(0xFF261804))
    }
}

private fun Modifier.surfaceCard(click:(()->Unit)?):Modifier {
    val shape=RoundedCornerShape(21.dp)
    return clip(shape).background(Brush.linearGradient(listOf(Color(0xFF1D3029),Color(0xFF0B1512))))
        .border(1.dp,Color(0x24FFFFFF),shape).then(if(click!=null) Modifier.clickable(onClick=click) else Modifier)
}
@Composable
private fun Reading(icon:ImageVector,label:String,modifier:Modifier,history:Map<String,Int>,tint:Color,sleep:Boolean) {
    Column(modifier.surfaceCard(null).heightIn(min=96.dp).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Icon(icon,null,Modifier.size(16.dp),tint=GoldText)
            Text(label,Modifier.heightIn(min=30.dp),color=TextSecondary,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
        }
        val series = lastNDates(todayString(), 7).map { history[it]?.takeIf { v -> v >= (if(sleep) 60 else 1) } }
        val recorded = series.filterNotNull()
        val mean = if(recorded.isEmpty()) 0 else recorded.average().roundToInt()
        val value = when {
            recorded.isEmpty() -> "No readings"
            sleep -> "%d h %02d m".format(mean/60,mean%60)
            else -> "$mean bpm"
        }
        Text(value, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val low = recorded.minOrNull()
        val high = recorded.maxOrNull()
        if (low != null && high != null) {
            Canvas(Modifier.fillMaxWidth().height(28.dp).padding(3.dp)) {
                var previous: Offset? = null
                series.forEachIndexed { index, sample ->
                    if (sample == null) previous = null
                    else {
                        val fraction = if (high == low) 0.5f else (sample - low).toFloat() / (high - low)
                        val point = Offset(index * size.width / 6f, (1 - fraction) * size.height)
                        previous?.let { drawLine(tint, it, point, 2.dp.toPx()) }
                        drawCircle(tint, (if (index == 6) 3.dp else 2.dp).toPx(), point)
                        previous = point
                    }
                }
            }
        } else {
            Canvas(Modifier.fillMaxWidth().height(28.dp).padding(3.dp)) {
                drawLine(tint.copy(alpha=.55f), Offset(0f,size.height/2), Offset(size.width,size.height/2),
                    strokeWidth=1.5.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),5.dp.toPx())))
            }
        }
        Text(if(recorded.isEmpty()) "Last 7 days" else tr("Avg")+" · "+recorded.size+"/7 "+tr("days"),
            fontSize=11.sp,color=TextSecondary)
    }
}

@Composable
internal fun WeeklyPatterns(state:AppState) {
    val wear=state.wearForInsights()
    val sleep=wear?.sleepByDay.orEmpty()
    val pulse=wear?.restingHrByDay.orEmpty()
    if(androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.35f) {
        Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Reading(Icons.Outlined.Bedtime,"Sleep",Modifier.fillMaxWidth(),sleep,Color(0xFF9DE0CB),true)
            Reading(Icons.Outlined.FavoriteBorder,"Resting heart rate",Modifier.fillMaxWidth(),pulse,Color(0xFFFFA582),false)
        }
    } else Row(Modifier.widthIn(max=520.dp).fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Reading(Icons.Outlined.Bedtime,"Sleep",Modifier.weight(1f),sleep,Color(0xFF9DE0CB),true)
        Reading(Icons.Outlined.FavoriteBorder,"Resting heart rate",Modifier.weight(1f),pulse,Color(0xFFFFA582),false)
    }
}
@Composable
private fun StepsTile(state:AppState,goal:Int,modifier:Modifier,navigate:(String)->Unit) {
    Row(modifier.surfaceCard { navigate("weekly_report") }.heightIn(min=96.dp).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)){
            Text("Steps",color=TextSecondary,fontSize=14.sp)
            Text("%,d".format(state.todaySteps),fontFamily=FontFamily.Serif,color=TextPrimary,fontSize=30.sp)
            if(goal>0) Text("/ %,d".format(goal),color=TextMuted,fontSize=13.sp)
        }
        if(goal>0){
            val p=(state.todaySteps.toFloat()/goal).coerceIn(0f,1f)
            Box(Modifier.size(64.dp),contentAlignment=Alignment.Center){
                Canvas(Modifier.fillMaxSize().padding(4.dp)){
                    val s=Stroke(7.dp.toPx(),cap=StrokeCap.Round)
                    drawCircle(Color(0x19FFFFFF),style=s)
                    if(p>0) drawArc(Brush.sweepGradient(listOf(Color(0xFFFFD583),Color(0xFFB97935),Color(0xFFFFE2A4),Color(0xFFFFD583))),-90f,360*p,false,style=s)
                }
                Text("${(100*p).roundToInt()}%",color=TextPrimary,fontSize=15.sp)
            }
        }
    }
}
@Composable
private fun Shortcut(art:Int,label:String,detail:String,modifier:Modifier,click:()->Unit){
    Box(modifier.surfaceCard(click).heightIn(min=126.dp)){
        Art(art)
        Column(Modifier.padding(start=14.dp,end=55.dp,top=16.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(label,color=GoldText,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
            Text(detail,color=Color.White,fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,fontSize=18.sp,lineHeight=22.sp,maxLines=3,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.ArrowForward,null,Modifier.align(Alignment.BottomEnd).padding(14.dp),tint=Color.White)
    }
}
@Composable
internal fun SignatureSummary(state:AppState,goal:Int,faith:Boolean,navigate:(String)->Unit){
    val gap=Arrangement.spacedBy(10.dp)
    Column(Modifier.padding(horizontal=16.dp).fillMaxWidth(),verticalArrangement=gap){
        StepsTile(state,goal,Modifier.fillMaxWidth(),navigate)
        Shortcut(fitnessArt(state),"Fitness","My training",Modifier.fillMaxWidth()){navigate("walk")}
    }
}

@Composable
internal fun SignaturePetals() {
    Canvas(Modifier.size(154.dp)){
        repeat(10){i->rotate(36f*i){
            val top=Offset(size.width*.36f,0f)
            val petals=Size(size.width*.28f,size.height*.52f)
            drawOval(Color(0x21FF9CA8),top,petals)
            drawOval(Color(0x40FFA392),top,petals,style=Stroke(1.dp.toPx()))
        }}
    }
}

@Composable
internal fun SignatureReadiness(label:String){
    Box(Modifier.fillMaxWidth().padding(vertical=14.dp),contentAlignment=Alignment.BottomCenter){
        Canvas(Modifier.size(218.dp,110.dp)){
            val center=Offset(size.width/2,size.height)
            val r=center.x-1.dp.toPx()
            repeat(51){j->rotate(j*3.6f,center){
                drawLine(lerp(Color(0xFF77D8BA),Color(0xFFFFD791),j/50f),Offset(center.x-r,center.y),Offset(center.x-r+14.dp.toPx(),center.y),3.dp.toPx())
            }}
        }
        Text(label,color=TextPrimary,fontFamily=FontFamily.Serif,fontSize=22.sp,modifier=Modifier.widthIn(max=160.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    }
}

// Completed walks and training sessions are distinct from the step target, including on rest days.
@Composable
internal fun SignatureTrainingWeek(state: AppState) {
    val trained = remember(state.walkRecords, state.coachLog, state.programDates) {
        state.walkRecords.map { recordDate(it) }.toSet() + state.coachLog.map { it.date } + state.programDates
    }
    CalendarWeek(state, 0, trained)
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun CalendarWeek(state: AppState, target: Int, trained:Set<String>? = null, open: (() -> Unit)? = null) {
    val gold = Color(0xFFEFCC8C)
    val mint = Color(0xFF91D8BE)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val today = java.time.LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val values = days.map { day ->
        if (trained != null) return@map if(day.toString() in trained) 1f else 0f
        val goal = if (day == today) target else state.user.stepGoal
        val count = if (day == today) state.todaySteps else state.stepHistory[day.toString()] ?: 0
        if (goal > 0) (count.toFloat()/goal).coerceIn(0f,1f) else null
    }
    val start = days.first()
    val month = java.time.format.DateTimeFormatter.ofPattern("MMM d", locale)
    val last = if (start.month == today.month) today.dayOfMonth.toString() else today.format(month)
    val completed = values.count { it == 1f }
    val shape = RoundedCornerShape(23.dp)
    Column(Modifier.padding(horizontal=14.dp, vertical=6.dp).widthIn(max=520.dp).fillMaxWidth()
        .clip(shape).background(Brush.linearGradient(listOf(Color(0xFF1B3029),Color(0xFF0E1916))))
        .border(1.dp,Color(0xFF32443B),shape).then(if(open!=null) Modifier.clickable(onClick=open) else Modifier)
        .padding(horizontal=12.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(if(trained==null) "Your week" else "Training",Modifier.weight(1f),fontFamily=FontFamily.Serif,fontSize=21.sp,color=Color.White)
            Text(start.format(month)+" – "+last+(if(open!=null) "  ›" else ""),color=gold,fontSize=13.sp)
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { index, day ->
                val current=day==today
                val fraction=values[index] ?: 0f
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT,locale).trimEnd('.'),
                        color=if(current) gold else Color(0xFFB2C4BB),fontSize=11.sp,fontWeight=FontWeight.SemiBold)
                    Box(Modifier.widthIn(max=37.dp).fillMaxWidth(.93f).aspectRatio(1f),contentAlignment=Alignment.Center) {
                        Canvas(Modifier.matchParentSize().padding(1.5.dp)) {
                            val stroke=androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
                            if(current) drawCircle(Brush.linearGradient(listOf(Color(0xFFFFEDB7),Color(0xFFDFA95A))))
                            else {
                                drawCircle(Color(0xFF3A4B43),style=stroke)
                                if(fraction>0f) drawArc(if(fraction==1f) mint else gold,-90f,360f*fraction,false,style=stroke)
                            }
                        }
                        Text(day.dayOfMonth.toString(),fontWeight=FontWeight.Bold,fontSize=14.sp,color=if(current) Color(0xFF231806) else Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF31413A)))
        val summary = if (trained != null) tr("Active days: {0} of 7").replace("{0}", completed.toString())
            else if (completed == 1) tr("Step goal reached on 1 day")
            else tr("Step goal reached on {0} days").replace("{0}", completed.toString())
        val status = if (trained != null) {
            if (values.last() == 1f) "Trained today" else "No activity logged"
        } else values.last()?.let { "${(it * 100).roundToInt()}% " + tr("today") } ?: "Rest day"
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val lead = if (completed > 0) "✓  " else ""
            if (maxWidth < 272.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(lead + summary, color = Color(0xFFDAE6DD), fontSize = 12.sp)
                    Text(status, color = gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(lead + summary, Modifier.weight(1f), color = Color(0xFFDAE6DD), fontSize = 12.sp)
                    Text(status, color = gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

internal fun fitnessArt(state: AppState): Int = when (state.user.gender) {
    com.holysteps.app.data.UserGender.MALE -> R.drawable.prem_strength
    com.holysteps.app.data.UserGender.FEMALE -> R.drawable.prem_bloom
    else -> R.drawable.prem_together
}
