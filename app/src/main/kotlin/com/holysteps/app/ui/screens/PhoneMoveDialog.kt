package com.holysteps.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.holysteps.app.data.PhoneMove
import com.holysteps.app.ui.components.QrCodeImage
import com.holysteps.app.ui.components.QrScannerDialog
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable internal fun PhoneMoveDialog(close:()->Unit) {
    val c=LocalContext.current.applicationContext
    var scan by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<String,JSONObject>?>(null) }
    val scope=rememberCoroutineScope()
    val session=remember { PhoneMove.Session() }
    DisposableEffect(Unit) { onDispose { session.close() } }
    fun start(input:String?) {
        busy=true
        note="Connecting…"
        scope.launch {
            val deadline=launch { delay(180000);session.close() }
            try {
                val id=PhoneMove.owner(c)
                if(input==null) {
                    withContext(Dispatchers.IO) {
                        session.send(c,id) { code -> scope.launch { if(busy) {qr=code;note="Scan on your new phone within 3 minutes. Keep this code private."} } }
                    }
                    note="Sent. Confirm on your new phone. This phone is unchanged."
                } else {
                    val m=withContext(Dispatchers.IO){session.receive(input,id)}
                    require(id==PhoneMove.owner(c))
                    note="${m.getJSONObject("vision").getJSONArray("goals").length()} goals, ${m.getJSONArray("prayers").length()} prayers, ${m.getJSONArray("journal").length()} journal entries and ${m.getJSONArray("readDays").length()} reading days. Existing entries are kept."
                    pending=id to m
                }
            } catch(e:Exception) {
                note="Couldn’t connect. Check the same account and backup key on both phones, join the same Wi-Fi and reopen Transfer."
            } finally { deadline.cancel();session.close();qr="";busy=false }
        }
    }
    if(scan) QrScannerDialog(onResult={ if(scan){scan=false;start(it)} },onDismiss={scan=false},hint="Scan the old phone’s transfer code",normalize=false,linkCodes=false)
    AlertDialog(onDismissRequest=close,title={Text("Transfer between phones")}, text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Sign in to the same account on both phones and join the same Wi-Fi. Copy your Vision Board, prayers, faith journal, reading days and missing name, gender or step goal. Other data stays on the old phone.")
            if(qr.isNotEmpty()) QrCodeImage(qr)
            if(note.isNotEmpty()) Text(note)
            if(note.isEmpty()) {
                Button(onClick={start(null)}){ Text("Old phone · Show QR code") }
                OutlinedButton(onClick={scan=true}){Text("New phone · Scan code")}
            }
        }
    },confirmButton={
        pending?.let { pair -> Button(enabled=!busy,onClick={
            busy=true
            scope.launch {
                note=try { withContext(Dispatchers.IO){ PhoneMove.merge(c,pair.first,pair.second) };"Copy complete." } catch(e:Exception) { "Copy incomplete. Check your records and retry. Existing entries are kept." }
                pending=null;busy=false
            }
        }){Text("Add to this phone")} }
    },dismissButton={TextButton(onClick=close){Text("Close")}})
}
