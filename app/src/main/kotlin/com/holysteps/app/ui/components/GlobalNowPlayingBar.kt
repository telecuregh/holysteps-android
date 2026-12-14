package com.holysteps.app.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.AmbiencePolicy
import com.holysteps.app.audio.BibleListening
import com.holysteps.app.data.LocalContentMode
import com.holysteps.app.data.labelFor
import com.holysteps.app.audio.MusicPlayer
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.ui.theme.*

@Composable
fun GlobalNowPlayingBar(onOpen: (String) -> Unit = {}) {
    val sanctuaryState by SanctuaryEngine.state.collectAsState()
    val bibleState     by BibleListening.state.collectAsState()
    val musicState     by MusicPlayer.state.collectAsState()

    val spatialPlaying = com.holysteps.app.ui.screens.SpatialSanctuaryEngine.playing
    val sleepSounds by com.holysteps.app.audio.BabyNoise.state.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val mode = LocalContentMode.current

    // Whatever can be heard is shown here with its own Stop ("Now playing: Gentle rain"), ambience included, so a
    // sound never plays with nothing on screen.
    val now = AmbiencePolicy.pick(listOf(
        AmbiencePolicy.sanctuary(sanctuaryState.active, sanctuaryState.playing, sanctuaryState.ambientOnly, sanctuaryState.title,
            if (sanctuaryState.soundscape == com.holysteps.app.data.Soundscape.NONE) "" else sanctuaryState.soundscape.labelFor(mode), sanctuaryState.journeyId),
        AmbiencePolicy.Playing(AmbiencePolicy.Source.BIBLE, bibleState.active && bibleState.playing,
            (bibleState.bookTitle.ifBlank { bibleState.book }).ifBlank { "Bible" } + " ${bibleState.ch + bibleState.chShift}",
            // The Bible player: the ancient books have their own reader (it opens at the chapter being read).
            when {
                bibleState.translation == com.holysteps.app.data.AncientWritings.ID -> "ancient"
                bibleState.book.isNotBlank() -> "bible?book=${android.net.Uri.encode(bibleState.book)}&ch=${bibleState.ch}"
                else -> "bible"
            }),
        AmbiencePolicy.Playing(AmbiencePolicy.Source.MUSIC, musicState.active && musicState.playing, musicState.title.ifBlank { "Music" }, "music"),
        AmbiencePolicy.Playing(AmbiencePolicy.Source.SPATIAL, spatialPlaying, "Spatial Sanctuary", "spatial_sanctuary"),
        AmbiencePolicy.Playing(AmbiencePolicy.Source.SLEEP_SOUNDS, sleepSounds.playing, sleepSounds.sound.labelFor(mode),
            if (sleepSounds.forBaby) "baby" else "sleep"),
    ))
    val icon: String? = when (now?.source) {
        AmbiencePolicy.Source.SANCTUARY -> if (sanctuaryState.ambientOnly) sanctuaryState.soundscape.emoji else "🎙️"
        AmbiencePolicy.Source.BIBLE -> "📖"
        AmbiencePolicy.Source.MUSIC -> "🎵"
        AmbiencePolicy.Source.SPATIAL -> "🕊️"
        AmbiencePolicy.Source.SLEEP_SOUNDS -> sleepSounds.sound.emoji
        null -> null
    }
    val label: String = now?.label.orEmpty()
    val onStop: () -> Unit = when (now?.source) {
        AmbiencePolicy.Source.SANCTUARY -> { { SanctuaryEngine.stop() } }
        AmbiencePolicy.Source.BIBLE -> { { BibleListening.stop() } }
        AmbiencePolicy.Source.MUSIC -> { { MusicPlayer.stop() } }
        AmbiencePolicy.Source.SPATIAL -> { { com.holysteps.app.ui.screens.SpatialSanctuaryEngine.stop() } }
        AmbiencePolicy.Source.SLEEP_SOUNDS -> { { com.holysteps.app.audio.BabyNoise.stop(ctx) } }
        null -> { {} }
    }

    // Tapping the bar reopens the player for what is playing.
    val openRoute: String? = now?.openRoute

    val surfaceBg  = BgSurface
    val harmony    = LocalHarmonyTheme.current && !IsLightTheme
    val dividerCol = if (harmony) HarmonyGoldEdge else TextMuted

    AnimatedVisibility(
        visible = icon != null,
        enter   = expandVertically(animationSpec = tween(220), expandFrom = Alignment.Top) +
                  fadeIn(animationSpec = tween(220)),
        exit    = shrinkVertically(animationSpec = tween(180), shrinkTowards = Alignment.Top) +
                  fadeOut(animationSpec = tween(180)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(surfaceBg)
                .drawBehind {
                    drawLine(
                        color       = dividerCol.copy(alpha = 0.25f),
                        start       = Offset(0f, size.height),
                        end         = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier          = Modifier.weight(1f)
                    .then(if (openRoute != null) Modifier.clickable { onOpen(openRoute) } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(icon ?: "🎵", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text       = com.holysteps.app.i18n.tr("Now playing"),
                        color      = TextMuted,
                        fontSize   = 11.sp,
                        lineHeight = 13.sp,
                    )
                    Text(
                        text       = com.holysteps.app.i18n.tr(label),
                        color      = TextPrimary,
                        fontSize   = 13.sp,
                        lineHeight = 17.sp,
                        maxLines   = 1,
                        overflow   = TextOverflow.Ellipsis,
                    )
                }
            }

            // A plain "Stop" with the icon, so there is never any doubt how to end the sound.
            TextButton(
                onClick  = onStop,
                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
            ) {
                Icon(
                    imageVector        = Icons.Default.StopCircle,
                    contentDescription = null,
                    tint               = GoldText,
                    modifier           = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(com.holysteps.app.i18n.tr("Stop"), color = GoldText, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Stop") + " " + label })
            }
        }
    }
}
