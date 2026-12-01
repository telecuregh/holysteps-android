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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.BibleListening
import com.holysteps.app.audio.MusicPlayer
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.ui.theme.*

@Composable
fun GlobalNowPlayingBar(onOpen: (String) -> Unit = {}) {
    val sanctuaryState by SanctuaryEngine.state.collectAsState()
    val bibleState     by BibleListening.state.collectAsState()
    val musicState     by MusicPlayer.state.collectAsState()

    val icon: String? = when {
        sanctuaryState.active && sanctuaryState.playing -> "🎙️"
        bibleState.active     && bibleState.playing     -> "📖"
        musicState.active     && musicState.playing     -> "🎵"
        else -> null
    }
    val label: String = when {
        sanctuaryState.active && sanctuaryState.playing ->
            sanctuaryState.title.ifBlank { "Audio" }
        bibleState.active && bibleState.playing ->
            (bibleState.bookTitle.ifBlank { bibleState.book }).ifBlank { "Bible" } +
                    " ${bibleState.ch + bibleState.chShift}"
        musicState.active && musicState.playing ->
            musicState.title.ifBlank { "Music" }
        else -> ""
    }
    val onStop: () -> Unit = when {
        sanctuaryState.active && sanctuaryState.playing -> { { SanctuaryEngine.stop() } }
        bibleState.active     && bibleState.playing     -> { { BibleListening.stop() } }
        musicState.active     && musicState.playing     -> { { MusicPlayer.stop() } }
        else -> { {} }
    }

    // Tapping the bar reopens the player for what is playing.
    val openRoute: String? = when {
        sanctuaryState.active && sanctuaryState.playing && sanctuaryState.journeyId.isNotBlank() -> "sanctuary/${sanctuaryState.journeyId}"
        // The Bible player: the ancient books have their own reader (it opens at the chapter being read).
        bibleState.active && bibleState.playing && bibleState.translation == com.holysteps.app.data.AncientWritings.ID -> "ancient"
        bibleState.active && bibleState.playing && bibleState.book.isNotBlank() ->
            "bible?book=${android.net.Uri.encode(bibleState.book)}&ch=${bibleState.ch}"
        bibleState.active && bibleState.playing -> "bible"
        musicState.active && musicState.playing -> "music"
        else -> null
    }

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
                        text       = "Now playing",
                        color      = TextMuted,
                        fontSize   = 10.sp,
                        lineHeight = 13.sp,
                    )
                    Text(
                        text       = label,
                        color      = TextPrimary,
                        fontSize   = 13.sp,
                        lineHeight = 17.sp,
                        maxLines   = 1,
                        overflow   = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick  = onStop,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector        = Icons.Default.StopCircle,
                    contentDescription = "Stop audio",
                    tint               = GoldText,
                    modifier           = Modifier.size(26.dp),
                )
            }
        }
    }
}
