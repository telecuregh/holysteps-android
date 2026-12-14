package com.holysteps.app.ui.components

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.holysteps.app.ui.theme.TextMuted

/**
 * The app's standard header back arrow (as on Duels, Music, Freedom): a 48 dp target, spoken as "Back" ("Atrás").
 * It takes the place of a header's 48 dp top space, so a screen keeps its height ([HEADER_TOP_WITH_BACK]).
 */
@Composable
fun ScreenBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier.offset(x = (-12).dp).size(48.dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted)
    }
}
