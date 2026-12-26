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

@Composable
internal fun TrainingStudioEntry(state: AppState, navigate: (String) -> Unit, plans: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    Button(onClick = { visible = true }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("My training")
    }
    if (!visible) return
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
                    val payload = JSONObject().put("completed", completed).put("library", library).put("name", state.user.name)
                        .put("paid", state.user.hasPaid(Feature.WALK_PLUS)).put("raw", prefs.getString(key, ""))
                    val data = Base64.encodeToString(payload.toString().toByteArray(), Base64.NO_WRAP)
                    val html = ctx.assets.open("FitnessStudio.html").bufferedReader().use { it.readText() }
                    WebView(ctx).apply {
                        val web = this
                        settings.blockNetworkLoads = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) = true
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface fun post(payload: String) {
                                val obj = runCatching { JSONObject(payload) }.getOrNull() ?: return
                                web.post {
                                    if (!visible || TeenMode.isTeen || owner != LocalIdentity.id(ctx)) return@post
                                    if (obj.has("bucket")) {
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
