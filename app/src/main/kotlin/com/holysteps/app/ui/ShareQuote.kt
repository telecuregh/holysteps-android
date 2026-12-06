package com.holysteps.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.GoldText

/** Shares a verse or a reflection as plain text through the phone's share sheet. */
object ShareQuote {
    fun body(quote: String, reference: String = ""): String = buildString {
        append("“").append(quote.trim().trim('"', '“', '”')).append("”")
        if (reference.isNotBlank()) append("\n— ").append(reference.trim())
        append("\n\nShared from HolySteps. Get the app: ").append(com.holysteps.app.data.AppLinks.shareUrl("quote"))
    }

    fun send(ctx: Context, quote: String, reference: String = "") {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body(quote, reference))
        runCatching { ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/**
 * A small "Share" link to put under any verse or reflection. With [asCard] (use it for verses) it opens the
 * card maker, so the verse goes out as a picture; otherwise it shares plain text.
 */
@Composable
fun ShareQuoteLink(quote: String, reference: String = "", modifier: Modifier = Modifier, color: Color = GoldText, asCard: Boolean = false) {
    val ctx = LocalContext.current
    var card by remember { mutableStateOf<VerseCard?>(null) }
    card?.let { c -> VerseImageDialog(c, onDismiss = { card = null }) }
    Text("Share ↗", color = color, fontSize = 12.sp, modifier = modifier.clickable {
        if (asCard) card = VerseCard(quote.trim().trim('"', '“', '”'), reference, "") else ShareQuote.send(ctx, quote, reference)
    }.padding(vertical = 6.dp))
}
