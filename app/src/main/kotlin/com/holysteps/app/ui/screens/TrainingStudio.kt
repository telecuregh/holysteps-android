package com.holysteps.app.ui.screens

import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.*
import com.holysteps.app.data.relay.LocalIdentity
import org.json.*
import kotlinx.coroutines.launch

@Composable
internal fun TrainingStudioEntry(
    state: AppState, navigate: (String) -> Unit,
    header: (@Composable (() -> Unit) -> Unit)? = null, plans: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    if (header != null) header { visible = true }
    else Button(onClick = { visible = true }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("My training")
    }
    if (!visible) return
    val scope = rememberCoroutineScope()
    var selection by remember { mutableStateOf<android.webkit.ValueCallback<Array<android.net.Uri>>?>(null) }
    val chooseFile = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        val safe = uri?.takeIf { it.scheme == "content" && visible && !TeenMode.isTeen }
        selection?.onReceiveValue(safe?.let { arrayOf(it) })
        selection = null
    }
    DisposableEffect(Unit) { onDispose { selection?.onReceiveValue(null); selection = null } }
    var scanner by remember { mutableStateOf<WebView?>(null) }
    scanner?.let { target ->
        com.holysteps.app.ui.components.QrScannerDialog(
            onResult = { value ->
                scanner = null
                if (value.matches(Regex("[0-9]{8,14}"))) target.evaluateJavascript("window.foodScanned('$value')", null)
            }, onDismiss = { scanner = null }, hint = "Scan a food barcode",
            normalize = false, linkCodes = false, products = true
        )
    }
    Dialog(onDismissRequest = { visible = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                TextButton(onClick = { visible = false }) { Text("Done") }
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                    val routines = libraryRoutines(null, state.user.gender, state.user.lifeStage,
                        fitnessFaithFull(state), state.pregnancyWeekOrNull()).filter { it.externalRoute == null && it.id != "cramp_relief" }
                    val library = JSONArray()
                    routines.forEach { r ->
                        library.put(JSONObject().put("id", r.id).put("title", r.title).put("summary", r.summary)
                            .put("kind", r.kind.name).put("equipment", r.equipment).put("minutes", r.minutes)
                            .put("gentle", r.zones.any { it == EnergyZone.LOW || it == EnergyZone.RECOVER }))
                    }
                    val owner = LocalIdentity.id(ctx)
                    val key = "fitnessStudioV1.$owner"
                    val prefs = ctx.applicationContext.sealedPrefs("body_basics")
                    val completed = JSONArray()
                    state.coachLog.takeLast(30).forEach { entry ->
                        completed.put(JSONObject().put("id", entry.routineId).put("date", entry.date).put("t", entry.completedMs))
                    }
                    val body = state.bodyAdjust()
                    val payload = JSONObject().put("readinessDay", todayString())
                        .put("readiness", if (body.rest) "rest" else if (body.multiplier < 1.0) "light" else "normal").put("completed", completed).put("library", library).put("name", state.user.name)
                        .put("paid", state.user.hasPaid(Feature.WALK_PLUS)).put("raw", prefs.getString(key, ""))
                    val data = Base64.encodeToString(payload.toString().toByteArray(), Base64.NO_WRAP)
                    val html = ctx.assets.open("FitnessStudio.html").bufferedReader().use { it.readText() }
                    WebView(ctx).apply {
                        val web = this
                        settings.blockNetworkLoads = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptEnabled = true
                        webChromeClient = object : android.webkit.WebChromeClient() {
                            override fun onShowFileChooser(view: WebView, callback: android.webkit.ValueCallback<Array<android.net.Uri>>,
                                params: android.webkit.WebChromeClient.FileChooserParams): Boolean {
                                if (selection != null || owner != LocalIdentity.id(ctx) || TeenMode.isTeen) return false
                                val image = params.acceptTypes.any { it.startsWith("image/") }
                                selection = android.webkit.ValueCallback { result ->
                                    callback.onReceiveValue(if (owner == LocalIdentity.id(ctx)) result else null)
                                }
                                try {
                                    chooseFile.launch(if (image) arrayOf("image/jpeg","image/png","image/webp")
                                        else arrayOf("application/gpx+xml","application/xml","text/xml","text/csv","text/plain","application/vnd.ms-excel","application/csv"))
                                } catch (_: android.content.ActivityNotFoundException) {
                                    selection?.onReceiveValue(null); selection = null
                                }
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) = true
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface fun post(payload: String) {
                                val obj = runCatching { JSONObject(payload) }.getOrNull() ?: return
                                web.post {
                                    if (!visible || TeenMode.isTeen || owner != LocalIdentity.id(ctx)) return@post
                                    if (obj.has("pair")) {
                                        val id = obj.optInt("id")
                                        val body = obj.optJSONObject("pair")?.toString() ?: return@post
                                        if (body.length > 512) return@post
                                        scope.launch {
                                            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    val conn = java.net.URL("https://holysteps.org/holysteps/api/workout-pair").openConnection() as java.net.HttpURLConnection
                                                    try {
                                                        conn.instanceFollowRedirects = false
                                                        conn.connectTimeout = 5000
                                                        conn.readTimeout = 7000
                                                        conn.requestMethod = "POST"
                                                        conn.setRequestProperty("Content-Type","application/json")
                                                        conn.doOutput = true
                                                        conn.outputStream.use { it.write(body.toByteArray()) }
                                                        val stream = if (conn.responseCode == 400) conn.errorStream else conn.inputStream
                                                        Base64.encodeToString(stream.use { it.readBytes() }, Base64.NO_WRAP)
                                                    } finally { conn.disconnect() }
                                                }.getOrDefault("")
                                            }
                                            if (visible && !TeenMode.isTeen && owner == LocalIdentity.id(ctx))
                                                web.evaluateJavascript("window.trainingSaved($id,'$encoded')", null)
                                        }
                                    } else if (obj.has("part")) {
                                        val part = obj.optInt("part", -1)
                                        if (part !in 0..9) return@post
                                        scope.launch {
                                            val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    ctx.assets.open("hsfood.bin").use {
                                                        val input = java.io.DataInputStream(it)
                                                        val offset = part * 262144
                                                        require(input.skipBytes(offset) == offset)
                                                        val chunk = ByteArray(minOf(262144, 2467884 - offset))
                                                        input.readFully(chunk)
                                                        Base64.encodeToString(chunk, Base64.NO_WRAP)
                                                    }
                                                }.getOrDefault("")
                                            }
                                            if (visible && !TeenMode.isTeen && owner == LocalIdentity.id(ctx))
                                                web.evaluateJavascript("window.trainingSaved(${obj.optInt("id")},'$encoded')", null)
                                        }
                                    } else if (obj.has("bucket")) {
                                        val bucket = obj.optInt("bucket", -1)
                                        val encoded = runCatching {
                                            require(bucket in 0..255)
                                            ctx.assets.open("FoodLabels/usda$bucket.bin").use {
                                                android.util.Base64.encodeToString(it.readBytes(), android.util.Base64.NO_WRAP)
                                            }
                                        }.getOrDefault("")
                                        web.evaluateJavascript("window.trainingSaved(${obj.optInt("id")},'$encoded')", null)
                                    } else if (obj.has("raw")) {
                                        val raw = obj.getString("raw")
                                        val ok = runCatching {
                                            require(raw.toByteArray().size <= 380000)
                                            prefs.edit().putString(key, raw).apply()
                                            prefs.getString(key, "") == raw
                                        }.getOrDefault(false)
                                        web.evaluateJavascript("window.trainingSaved(${obj.optInt("id")},$ok)", null)
                                    } else {
                                        val cmd = obj.optString("cmd")
                                        if (cmd == "scanFood") scanner = web
                                        else if (cmd == "plans") { visible = false; plans() }
                                        else routines.firstOrNull { "routine:" + it.id == cmd }?.let {
                                            visible = false
                                            navigate(routineRoute(it))
                                        }
                                    }
                                }
                            }
                        }, "Training")
                        loadDataWithBaseURL(null, html.replace("__BOOT__", data), "text/html", "utf-8", null)
                    }
                }, onRelease = { it.removeJavascriptInterface("Training"); it.destroy() })
            }
        }
    }
}
