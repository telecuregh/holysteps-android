package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.LegalDoc
import com.holysteps.app.data.LegalText
import com.holysteps.app.ui.theme.*

/** The Terms of Service / Privacy Policy summary, readable offline, with the link to the full (binding) text on the website. */
@Composable
fun LegalScreen(doc: LegalDoc, onBack: () -> Unit) {
    val context = LocalContext.current
    val sections = LegalText.sections(doc)
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 40.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
                Text(doc.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Last updated ${LegalText.LAST_UPDATED}", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text(LegalText.intro(doc), color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(6.dp))
                // The in-app text is a summary; the website has the full, binding text, so the link shows in every build
                // (Google Play requires the privacy policy to be reachable from inside the app). The legal pages link only
                // to each other and to support, not to plans.
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(LegalText.url(doc))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (doc == LegalDoc.TERMS) "Read the full Terms of Service" else "Read the full Privacy Policy", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        items(sections) { s ->
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(s.heading, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                s.body.forEach { line ->
                    val bullet = line.startsWith("• ")
                    Text(
                        if (bullet) line else line,
                        color = if (bullet) TextMuted else TextMuted,
                        fontSize = 13.sp, lineHeight = 20.sp,
                        modifier = Modifier.padding(start = if (bullet) 10.dp else 0.dp, bottom = 7.dp)
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Questions? ${LegalText.CONTACT_EMAIL}", color = TextSubtle, fontSize = 12.sp)
            }
        }
    }
}
