package com.holysteps.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.holysteps.app.data.*
import kotlinx.coroutines.*
import java.io.File

@Composable
private fun ArtOptions(items:List<String>, choice:String, select:(String)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        items.forEach { name -> FilterChip(choice==name,{select(name)},{Text(name)}) }
    }
}

@Composable
internal fun FaithWidgetStudio(access:Boolean, plans:()->Unit){
    val c=LocalContext.current
    var open by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    OutlinedButton(onClick={open=true},modifier=Modifier.padding(horizontal=20.dp)){
        Text(if(access) "Customize Faith widgets" else "Faith plan · Widget themes, prayers & art")
    }
    if(!open) return
    if(!access) {
        var demo by remember { mutableStateOf(FaithArt(kind="Prayer")) }
        val sample=remember(demo){ demo.art(FaithLibrary.cards.first(),640) }
        Dialog(onDismissRequest={open=false}) {
            Surface(shape=MaterialTheme.shapes.extraLarge) {
                Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState())) {
                    Text("Preview Faith widgets",style=MaterialTheme.typography.titleLarge)
                    Image(sample.asImageBitmap(),demo.message(FaithLibrary.cards.first()),Modifier.fillMaxWidth().aspectRatio(1f))
                    ArtOptions(FaithArt.styles,demo.style){demo=demo.copy(style=it)}
                    ArtOptions(FaithArt.kinds,demo.kind){demo=demo.copy(kind=it)}
                    Button({open=false;plans()}){Text("View Faith plan")}
                    TextButton({open=false}){Text("Keep free widget")}
                }
            }
        }
        return
    }
    val owner=FaithArt.owner(c)
    var art by remember(owner){mutableStateOf(FaithArt.read(c))}
    var index by remember { mutableIntStateOf(0) }
    val pool=art.pool().ifEmpty { FaithLibrary.cards }
    val card=pool[index%pool.size]
    val spanish=com.holysteps.app.i18n.I18n.language.startsWith("es")
    val image=remember(art,card,spanish){art.art(card,960,spanish)}
    fun update(next:FaithArt){
        if(owner==null || owner!=FaithArt.owner(c) || !FaithArt.allowed(c)) return
        val fixed=if(next.pool().isEmpty()) next.copy(topic="All") else next
        val reschedule=fixed.times!=art.times
        art=fixed
        fixed.write(c)
        if(reschedule) fixed.reminders(c)
        scope.launch(Dispatchers.IO){ ScriptureWidget.updateAll(c) }
    }
    fun feedback(msg:String)=android.widget.Toast.makeText(c,msg,android.widget.Toast.LENGTH_SHORT).show()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri ->
        if(uri!=null) scope.launch {
            val value=withContext(Dispatchers.IO){ runCatching {
                val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) }
                while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>960) opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
                opts.inJustDecodeBounds=false
                val photo=requireNotNull(c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,opts) })
                val bytes=java.io.ByteArrayOutputStream()
                photo.compress(Bitmap.CompressFormat.JPEG,78,bytes)
                android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP)
            }.getOrNull() }
            if(value!=null) update(art.copy(photo=value)) else feedback("Choose a different photo.")
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){ uri ->
        if(uri!=null) scope.launch(Dispatchers.IO){
            val ok=runCatching { c.contentResolver.openOutputStream(uri)?.use { image.compress(Bitmap.CompressFormat.PNG,100,it) } }.getOrNull()
            if(ok!=true) withContext(Dispatchers.Main){feedback("Could not save this image.")}
        }
    }
    fun timePicker(){
        android.app.TimePickerDialog(c,{_,h,m->update(art.copy(times=art.times+"%02d:%02d".format(java.util.Locale.US,h,m)))},8,0,true).show()
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it) timePicker() else feedback("Enable notifications in Settings.")}
    Dialog(onDismissRequest={ open=false }){
        Surface(shape=MaterialTheme.shapes.extraLarge){
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text("Faith widgets",style=MaterialTheme.typography.titleLarge)
                    TextButton({open=false}){Text("Done")}
                }
                Image(image.asImageBitmap(),art.message(card,spanish),Modifier.fillMaxWidth().aspectRatio(1f))
                Row {
                    TextButton({index=(index+1)%pool.size}){Text("Next")}
                    val fav=card[0] in art.saved
                    TextButton({ update(art.copy(saved=if(fav) art.saved-card[0] else art.saved+card[0])) }){Text(if(fav) "♥ Saved" else "♡ Save")}
                }
                ArtOptions(FaithArt.topics.filter { it!="Favorites" || art.saved.isNotEmpty() },art.topic){index=0;update(art.copy(topic=it))}
                ArtOptions(FaithArt.kinds,art.kind){update(art.copy(kind=it))}
                ArtOptions(FaithArt.styles,if(art.photo.isEmpty()) art.style else ""){update(art.copy(style=it,photo=""))}
                TextButton({picker.launch("image/*")}){Text("Use a photo from this device")}
                Text("The verse widget rotates through your selection. Your photo will be visible on your Home Screen.")
                Row { Checkbox(art.active,{update(art.copy(active=it))}); Text("Use on verse widget",Modifier.padding(top=12.dp)) }
                Row { Checkbox(art.clock,{update(art.copy(clock=it))}); Text("Show clock",Modifier.padding(top=12.dp)) }
                ArtOptions(listOf("Daily","3 times a day"),if(art.often)"3 times a day" else "Daily"){update(art.copy(often=it!="Daily"))}
                Button({
                    update(art.copy(active=true))
                    scope.launch {
                        if(!ScriptureWidget.setEnabled(c,true)) feedback(if(ScriptureWidget.placedCount(c)>0)
                            "Your widget is updated." else "Add the HolySteps widget from your Home Screen.")
                    }
                }){Text("Apply to Home Screen")}
                Text("Read with "+card[0],style=MaterialTheme.typography.titleMedium)
                Text(card[if(spanish) 2 else 1], Modifier.padding(vertical=6.dp))
                listOf("Meaning","Today","Prayer","Affirmation").forEachIndexed { i,title -> Text("$title · "+card[4+i],Modifier.padding(vertical=5.dp)) }
                Row {
                    TextButton({save.launch("HolySteps.png")}){Text("Save art")}
                    TextButton({
                        scope.launch {
                            runCatching {
                                val uri=withContext(Dispatchers.IO){
                                    val dir=File(c.cacheDir,"share").apply { mkdirs() }
                                    dir.listFiles()?.filter { it.name.startsWith("faith-") && System.currentTimeMillis()-it.lastModified()>86400000 }?.forEach { it.delete() }
                                    val f=File.createTempFile("faith-",".png",dir)
                                    f.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                                    androidx.core.content.FileProvider.getUriForFile(c,c.packageName+".fileprovider",f)
                                }
                                c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="image/png";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) },null))
                            }.onFailure { feedback("Could not share this image.") }
                        }
                    }){Text("Share art")}
                }
                Text("Daily reminders · approximate times")
                art.times.sorted().forEach { t -> TextButton({update(art.copy(times=art.times-t))}){Text("Remove "+t)} }
                TextButton({if(android.os.Build.VERSION.SDK_INT>=33) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else timePicker()}){Text("Add reminder")}
            }
        }
    }
}
