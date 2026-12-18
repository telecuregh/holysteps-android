package com.holysteps.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.ui.components.QrScannerDialog
import com.holysteps.app.ui.theme.*

/** What a scanned or typed code is: an invite (opens its join screen), a gift/access code, or one we can't place. */
sealed class ScannedCode {
    data class Invite(val route: String) : ScannedCode()
    data class Gift(val code: String) : ScannedCode()
    /** An 8-character code with no prefix: a safety circle or a shared baby log. The person picks which. */
    data class Unprefixed(val code: String) : ScannedCode()
    object Unknown : ScannedCode()
}

object ScanInvite {
    fun read(text: String): ScannedCode {
        val t = text.trim()
        if (t.isEmpty()) return ScannedCode.Unknown
        InviteLinks.parse(t)?.let { return ScannedCode.Invite(InviteLinks.route(it)) }
        val up = t.uppercase().replace(" ", "")
        InviteLinks.validate(up.takeIf { !it.startsWith("PAIR-") } ?: t, null)?.let { return ScannedCode.Invite(InviteLinks.route(it)) }
        // A shared-baby invite is a long code of its own shape, so it can be told apart without a prefix.
        if (com.holysteps.app.data.Vault.familyFromInvite(t) != null)
            InviteLinks.validate(t.filter { it.isLetterOrDigit() || it == '-' }, "baby")?.let { return ScannedCode.Invite(InviteLinks.route(it)) }
        if (up.startsWith("GIFT-") || Regex("^[A-Z0-9]{8}$|^[A-Z0-9]{12}$").matches(up) && SafetyLogic.parseInvite(up) == null) return ScannedCode.Gift(up)
        SafetyLogic.parseInvite(t)?.let { return ScannedCode.Unprefixed(it) }
        return ScannedCode.Unknown
    }
}

/** Profile → "Scan or enter an invite": one place for any HolySteps QR code or code, for people who don't know which
 *  screen an invite belongs to. It works out what the code is for and opens the right join screen (which still asks
 *  before joining). */
@Composable
fun ScanInviteDialog(onRoute: (String) -> Unit, onGiftCode: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var choose by remember { mutableStateOf<String?>(null) }

    fun go(value: String) {
        when (val r = ScanInvite.read(value)) {
            is ScannedCode.Invite -> onRoute(r.route)
            is ScannedCode.Gift -> if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) onGiftCode(r.code) else error = "We don't recognize that code. Check it with the person who sent it."
            is ScannedCode.Unprefixed -> { choose = r.code; error = "" }
            ScannedCode.Unknown -> error = "We don't recognize that code. Check it with the person who sent it."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Scan or enter an invite", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Scan the QR code someone showed you, or type the code they sent. We'll open the right place to join.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { scanning = true }, modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)) { Text("📷  Scan a QR code", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(300); error = ""; choose = null },
                    label = { Text("Or type the code") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f))
                )
                if (error.isNotEmpty()) Text(error, color = Warning, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                choose?.let { c ->
                    Spacer(Modifier.height(10.dp))
                    Text("What is this code for?", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedButton(onClick = { InviteLinks.validate(c, "safety")?.let { onRoute(InviteLinks.route(it)) } }, modifier = Modifier.weight(1f)) { Text("Safety circle", fontSize = 12.sp) }
                        if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active))
                            OutlinedButton(onClick = { onGiftCode(c) }, modifier = Modifier.weight(1f)) { Text("Gift code", fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { go(text) }) { Text("Continue", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
    if (scanning) QrScannerDialog(
        onResult = { scanning = false; text = it; go(it) },
        onDismiss = { scanning = false },
        hint = "Point your camera at any HolySteps QR code",
        normalize = false
    )
}
