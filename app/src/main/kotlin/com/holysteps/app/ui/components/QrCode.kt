package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.holysteps.app.ui.theme.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Pure encode, no camera or permission involved — renders [content] (an
 *  invite code) as a square black-on-white QR bitmap. Returns null only if
 *  zxing itself can't encode the string (practically never, for the short
 *  alphanumeric codes this app generates). */
fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    if (content.isBlank()) return null
    return try {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp
    } catch (_: Exception) {
        null
    }
}

/** Renders [content] as a QR code. Caches the bitmap per [content] value
 *  (regenerating a 512x512 bitmap on every recomposition would be wasteful). */
@Composable
fun QrCodeImage(content: String, sizeDp: Dp = 180.dp, modifier: Modifier = Modifier) {
    val bmp = remember(content) { generateQrBitmap(content) }
    if (bmp != null) {
        androidx.compose.foundation.Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = com.holysteps.app.i18n.tr("QR code for invite code $content"),
            modifier = modifier.size(sizeDp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(10.dp)
        )
    }
}

/** A code row used on every "you created/joined a group" screen: the plain
 *  text code (so it can be read aloud or typed), plus a "Show QR" toggle so
 *  it can be scanned by someone else's camera instead — see [JoinByCodeDialog]
 *  for the scanning half of this pair. */
@Composable
fun InviteCodeRow(code: String, modifier: Modifier = Modifier, label: String = "Invite code", kind: String? = null, showShare: Boolean = true) {
    var showQr by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$label: $code", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { showQr = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Show QR", color = PurpleText, fontSize = 12.sp) }
        }
        if (showShare) ShareInviteButton(code, kind)
        if (showQr) {
            Dialog(onDismissRequest = { showQr = false }) {
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(SolidSurface.copy(alpha = 1f)).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Scan to join", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Any phone camera works: it opens HolySteps, or shows how to get it.", color = TextMuted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    // A fresh Faith Family token each time the QR is shown (none for teens, or invites that never carry one).
                    val ft = remember { com.holysteps.app.data.FaithFamily.mint(com.holysteps.app.data.InviteLinks.viaFor(code, kind)) }
                    QrCodeImage(content = com.holysteps.app.data.InviteLinks.url(code, kind, ft), sizeDp = 220.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(code, color = TextMuted, fontSize = 13.sp)
                    if (showShare) ShareInviteButton(code, kind)
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { showQr = false }) { Text("Close", color = PurpleText) }
                }
            }
        }
    }
}

/** A computer's link code was scanned somewhere other than the Link screen: open that screen (it shows the code
 *  to confirm), with a short note when the code couldn't be used. */
private fun openLinkScreen(context: android.content.Context, message: String?) {
    var c: android.content.Context? = context
    while (c is android.content.ContextWrapper && c !is androidx.activity.ComponentActivity) c = c.baseContext
    val activity = c as? androidx.activity.ComponentActivity
    if (message != null) android.widget.Toast.makeText(context, com.holysteps.app.i18n.tr(message), android.widget.Toast.LENGTH_LONG).show()
    activity?.let { androidx.lifecycle.ViewModelProvider(it)[com.holysteps.app.data.AppViewModel::class.java].openRoute("link_computer") }
}

/** Decodes at most one QR code then stops calling back — a scanner that kept
 *  firing on every frame while the result dialog is closing would re-trigger
 *  a join attempt mid-animation. */
private class QrAnalyzer(products: Boolean, private val onFound: (String) -> Unit) : ImageAnalysis.Analyzer {
    @Volatile private var done = false
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().apply {
            if (products) setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A)
            else setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        }.build()
    )

    @androidx.camera.core.ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        if (done) { imageProxy.close(); return }
        val mediaImage = imageProxy.image
        if (mediaImage == null) { imageProxy.close(); return }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val value = barcodes.firstOrNull { it.rawValue != null }?.rawValue
                if (value != null && !done) {
                    done = true
                    onFound(value)
                }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    fun close() = scanner.close()
}

/** Full-screen camera scanner for invite-code QR codes. Same CameraX
 *  preview + permission flow as Form Coach, swapped to ML Kit's barcode
 *  reader instead of pose detection — on-device only, no frame leaves the
 *  phone. Calls [onResult] once with the decoded text, then the caller is
 *  expected to dismiss. */
@Composable
fun QrScannerDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String = "Point your camera at the invite QR code",
    /** false: hand back exactly what the QR holds (the "Scan an invite" screen reads the whole link itself). */
    normalize: Boolean = true,
    /** false only on the Link screen, which reads computer codes itself. Everywhere else a computer's link code
     *  opens the Link screen instead of being handed back as an invite or join code (it holds the key). */
    linkCodes: Boolean = true,
    products: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black)
        ) {
            if (hasCameraPermission) {
                val analyzer = remember {
                    QrAnalyzer(products, onFound = { value ->
                        val kind = if (linkCodes) com.holysteps.app.data.LinkScan.classify(value) else com.holysteps.app.data.LinkScan.Kind.NotLink
                        if (kind == com.holysteps.app.data.LinkScan.Kind.NotLink) {
                            onResult(if (normalize) com.holysteps.app.data.InviteLinks.codeFrom(value) else value.trim())
                        } else {
                            openLinkScreen(context, com.holysteps.app.data.LinkScan.take(kind))
                            onDismiss()
                        }
                    })
                }
                DisposableEffect(analyzer) { onDispose { analyzer.close() } }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { it.setAnalyzer(ContextCompat.getMainExecutor(ctx), analyzer) }
                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis
                                )
                            } catch (_: Exception) { /* no usable camera — permission text below already covers it */ }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    }
                )
                Box(
                    Modifier.align(Alignment.Center).size(220.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                )
                Text(
                    hint,
                    color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).fillMaxWidth()
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text("Camera permission needed to scan a code.", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
        }
    }
}


/** "Show QR" for any invite code: opens the code as a big QR for the other person's camera. */
@Composable
fun ShowQrButton(code: String, label: String = "Show QR", kind: String? = null) {
    var showQr by remember { mutableStateOf(false) }
    TextButton(onClick = { showQr = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("▦ $label", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    if (showQr) Dialog(onDismissRequest = { showQr = false }) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SolidSurface.copy(alpha = 1f)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Scan to join", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Any phone camera works: it opens HolySteps, or shows how to get it.", color = TextMuted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            val ft = remember { com.holysteps.app.data.FaithFamily.mint(com.holysteps.app.data.InviteLinks.viaFor(code, kind)) }
            QrCodeImage(content = com.holysteps.app.data.InviteLinks.url(code, kind, ft), sizeDp = 220.dp)
            Spacer(Modifier.height(12.dp))
            Text(code, color = TextMuted, fontSize = 13.sp)
            ShareInviteButton(code, kind)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { showQr = false }) { Text("Close", color = PurpleText) }
        }
    }
}

/** "Scan QR code" for any join-by-code field: opens the camera and hands back what it read. */
@Composable
fun ScanQrButton(onCode: (String) -> Unit, label: String = "Scan QR code instead") {
    var scanning by remember { mutableStateOf(false) }
    TextButton(onClick = { scanning = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("📷 $label", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    if (scanning) QrScannerDialog(onResult = { scanning = false; onCode(it.trim()) }, onDismiss = { scanning = false })
}


/** The text sent when someone shares an invite: a tap-to-join link, and the code for typing in by hand. */
fun inviteShareText(code: String, kind: String? = null): String =
    com.holysteps.app.i18n.tr("Join me on HolySteps! Tap to join:") + "\n" + com.holysteps.app.data.InviteLinks.url(code, kind) +
        "\n\n" + com.holysteps.app.i18n.tr("Or open HolySteps, go to Profile, then Scan or enter an invite, and type this code:") + " " + code +
        "\n\n" + com.holysteps.app.i18n.tr("Don't have HolySteps yet? Get it here:") + " " + com.holysteps.app.data.AppLinks.shareUrl("invite")

/**
 * Every invite goes out the same way: a picture of the QR code with the code under it, and a message holding the
 * join link, the code, and where to get the app, so the person who receives it can scan, tap or type, whichever
 * they have. Callers pass their own wording; anything missing (link, code, store link) is added.
 */
object InviteShare {
    fun text(message: String, code: String, kind: String? = null, ft: String = ""): String {
        val base = com.holysteps.app.data.InviteLinks.url(code, kind)
        val link = com.holysteps.app.data.InviteLinks.url(code, kind, ft)
        val store = com.holysteps.app.data.AppLinks.shareUrl("invite_" + (kind ?: "code"))
        // The caller's own words may hold the plain link: it becomes the one with this share's Faith Family token.
        val msg = if (link != base) message.replace(base, link) else message
        return buildString {
            append(msg.trim())
            if (!msg.contains(link)) append("\n\n").append(com.holysteps.app.i18n.tr("Tap to join:")).append(" ").append(link)
            if (!msg.contains(code)) append("\n").append(com.holysteps.app.i18n.tr("Invite code:")).append(" ").append(code)
            if (!msg.contains(store)) append("\n\n").append(com.holysteps.app.i18n.tr("Don't have HolySteps yet? Get it here:")).append(" ").append(store)
        }
    }

    /** The QR code on a white card with the code under it, written where the share sheet can read it. Null if it can't be made. */
    private fun cardUri(
        ctx: android.content.Context,
        code: String,
        kind: String?,
        ft: String = "",
        cardTitle: String = "Join me on HolySteps",
        cardSubtitle: String = ""
    ): android.net.Uri? = runCatching {
        val qr = generateQrBitmap(com.holysteps.app.data.InviteLinks.url(code, kind, ft), 640) ?: return null
        val w = 760; val h = 960
        val card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(card)
        c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textAlign = android.graphics.Paint.Align.CENTER }
        fun drawFitted(text: String, y: Float, maxSize: Float, minSize: Float, color: Int, bold: Boolean) {
            p.color = color
            p.textSize = maxSize
            p.typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            while (p.textSize > minSize && p.measureText(text) > w - 80f) p.textSize -= 2f
            c.drawText(text, w / 2f, y, p)
        }
        drawFitted(cardTitle, 70f, 46f, 28f, android.graphics.Color.parseColor("#4C1D95"), bold = true)
        val hasSubtitle = cardSubtitle.isNotBlank()
        if (hasSubtitle) drawFitted(cardSubtitle, 116f, 28f, 20f, android.graphics.Color.DKGRAY, bold = false)
        c.drawBitmap(qr, null, android.graphics.Rect(60, if (hasSubtitle) 142 else 120, 700, 760), null)
        p.color = android.graphics.Color.BLACK; p.textSize = 54f; p.typeface = android.graphics.Typeface.MONOSPACE
        c.drawText(code.take(24), w / 2f, 836f, p)
        p.color = android.graphics.Color.DKGRAY; p.textSize = 30f; p.typeface = android.graphics.Typeface.DEFAULT
        c.drawText("Scan with your camera, or type the code in HolySteps", w / 2f, 896f, p)
        val dir = java.io.File(ctx.cacheDir, "share").apply { mkdirs() }
        val now = System.currentTimeMillis()
        dir.listFiles()?.filter { now - it.lastModified() > 60 * 60_000L }?.forEach { it.delete() }
        val f = java.io.File(dir, "invite_$now.png")
        f.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
        androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    }.getOrNull()

    fun send(
        ctx: android.content.Context,
        title: String,
        message: String,
        code: String,
        kind: String? = null,
        cardTitle: String = "Join me on HolySteps",
        cardSubtitle: String = ""
    ) {
        // One fresh Faith Family token per share sheet (TREE-CONTRACT §3.1); "" for teens and invites that carry none.
        val ft = com.holysteps.app.data.FaithFamily.mint(com.holysteps.app.data.InviteLinks.viaFor(code, kind))
        val uri = cardUri(ctx, code, kind, ft, cardTitle, cardSubtitle)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).putExtra(android.content.Intent.EXTRA_TEXT, text(message, code, kind, ft))
        if (uri != null) send.setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        else send.setType("text/plain")
        runCatching { ctx.startActivity(android.content.Intent.createChooser(send, com.holysteps.app.i18n.tr(title)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** "Share invite": sends the join link (and the code) through any app: messages, WhatsApp, email. */
@Composable
fun ShareInviteButton(code: String, kind: String? = null) {
    val ctx = LocalContext.current
    Button(
        onClick = { InviteShare.send(ctx, "Share invite", inviteShareText(code, kind), code, kind) },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
    ) { Text("↗ Share invite", color = Color.White, fontWeight = FontWeight.SemiBold) }
}
