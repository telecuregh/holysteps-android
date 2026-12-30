package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.BuildConfig
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*

/** Short text for the Profile row: what the person wants to know at a glance. */
@Composable
fun updateRowSummary(): String {
    val status by AppUpdater.status.collectAsState()
    val v = "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
    return when (val s = status) {
        is UpdateStatus.Available, is UpdateStatus.ViaPlayStore,
        is UpdateStatus.Downloading, is UpdateStatus.Verifying,
        is UpdateStatus.NeedsInstallPermission, is UpdateStatus.ReadyToInstall -> "$v · Update available"
        is UpdateStatus.UpToDate -> "$v · Up to date"
        else -> v
    }
}

@Composable
fun AppUpdateScreen(onBack: () -> Unit) {
    val status by AppUpdater.status.collectAsState()
    val website = remember { AppUpdater.usesWebsiteUpdates() }
    // Keep the retry action visible after an unsuccessful in-app update.
    LaunchedEffect(Unit) { if (website || status !is UpdateStatus.Failed) AppUpdater.check() }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 40.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
            Text("App updates", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                Text("Installed version", color = TextMuted, fontSize = 12.sp)
                Text(BuildConfig.VERSION_NAME, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Build ${BuildConfig.VERSION_CODE}", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text("© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} Amdan Holdings. All rights reserved.", color = TextMuted, fontSize = 11.sp)
            }

            if (BuildConfig.STORE == "galaxy") {
                Card { Text("Check Galaxy Store for HolySteps updates.", color = TextPrimary) }
            } else when (val s = status) {
                is UpdateStatus.Idle, is UpdateStatus.Checking ->
                    StatusCard("🔄", "Checking for updates…", "One moment.", TextMuted) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = PurplePrimary) }

                is UpdateStatus.UpToDate ->
                    StatusCard("✅", "You're up to date", "You have the latest version of HolySteps. ${lastCheckedText(s.checkedAtMs, System.currentTimeMillis())}.", GreenText) {
                        OutlinedButton(onClick = { AppUpdater.check() }) { Text("Check again", color = PurpleText) }
                    }

                is UpdateStatus.Available -> UpdateOffer(s.info) {
                    Button(onClick = { AppUpdater.startUpdate() }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), modifier = Modifier.fillMaxWidth()) {
                        Text("Update to ${s.info.versionName}", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateStatus.Downloading -> UpdateOffer(s.info) {
                    Text("Downloading… ${(s.progress * 100).toInt()}%", color = TextPrimary, fontSize = 14.sp)
                    LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth(), color = PurplePrimary)
                }

                is UpdateStatus.Verifying -> UpdateOffer(s.info) {
                    Text("Checking the download is genuine…", color = TextPrimary, fontSize = 14.sp)
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = PurplePrimary)
                }

                is UpdateStatus.NeedsInstallPermission -> UpdateOffer(s.info) {
                    Text("Android needs your OK first: allow HolySteps to install updates, then come back here and it will continue by itself.", color = TextMuted, fontSize = 13.sp)
                    Button(onClick = { AppUpdater.launchInstall() }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), modifier = Modifier.fillMaxWidth()) {
                        Text("Open the Android setting", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateStatus.ReadyToInstall -> UpdateOffer(s.info) {
                    Text("Downloaded and verified. Tap Install on the Android screen to finish. HolySteps will restart on the new version.", color = TextMuted, fontSize = 13.sp)
                    Button(onClick = { AppUpdater.launchInstall() }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), modifier = Modifier.fillMaxWidth()) {
                        Text("Install now", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateStatus.ViaPlayStore -> Card {
                    Text("This copy came from Google Play, so Play delivers the update.", color = TextMuted, fontSize = 13.sp)
                    Button(onClick = { AppUpdater.openPlayStore() }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), modifier = Modifier.fillMaxWidth()) {
                        Text("Open Google Play", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
                    }
                }

                is UpdateStatus.Failed -> StatusCard("⚠️", "Update didn't complete", s.message, Warning) {
                    if (!website) {
                        OutlinedButton(onClick = { AppUpdater.openPlayStore() }) { Text("Open Google Play", color = PurpleText) }
                    }
                    Button(onClick = { if (s.info != null) AppUpdater.startUpdate() else AppUpdater.check() }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                        Text("Try again", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (BuildConfig.STORE == "play") {
                OutlinedButton(onClick = { PlayUpdates.help.value = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(UpdateWords.get("help"), color = PurpleText)
                }
            }
            Text(
                when {
                    BuildConfig.STORE == "galaxy" -> "Use Galaxy Store to update HolySteps."
                    website -> "HolySteps checks the downloaded file and its signature before installation."
                    else -> "If Google Play can’t install the update, check your free storage and restart your phone. Keep HolySteps installed. Uninstalling it or clearing its data can erase your local records."
                },
                color = TextSubtle, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgCard)
            .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content
    )
}

@Composable
private fun StatusCard(emoji: String, title: String, body: String, accent: Color, actions: @Composable ColumnScope.() -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(emoji, fontSize = 24.sp)
            Text(title, color = accent.readable(), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text(body, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(4.dp))
        actions()
    }
}

@Composable
private fun UpdateOffer(info: UpdateInfo, actions: @Composable ColumnScope.() -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🎉", fontSize = 24.sp)
            Column {
                Text("Update available", color = GreenText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Version ${info.versionName} · ${"%.1f".format(info.sizeBytes / 1_048_576.0)} MB", color = TextMuted, fontSize = 12.sp)
            }
        }
        if (info.releaseNotes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("What's new", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(info.releaseNotes, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        actions()
    }
}

/** Home banner: only when there is something to act on; dismissable per version. */
@Composable
fun UpdateBanner(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val status by AppUpdater.status.collectAsState()
    val dismissed by AppUpdater.dismissedCode.collectAsState()
    val (code, label) = when (val s = status) {
        is UpdateStatus.Available -> s.info.versionCode to s.info.versionName
        is UpdateStatus.ViaPlayStore -> s.code to "Google Play"
        is UpdateStatus.NeedsInstallPermission -> s.info.versionCode to s.info.versionName
        is UpdateStatus.ReadyToInstall -> s.info.versionCode to s.info.versionName
        else -> null
    } ?: return
    if (code <= dismissed) return
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Deep(0xFF064E3B))
            .border(1.dp, GreenPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🎉", fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Update available · $label", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Tap to see what's new and update", color = TextMuted, fontSize = 12.sp)
        }
        Text("✕", color = TextMuted, fontSize = 16.sp, modifier = Modifier.clickable { AppUpdater.dismissBanner(code) }.padding(8.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("Close") })
    }
}
