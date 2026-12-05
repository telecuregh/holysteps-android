package com.holysteps.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Text back links ("← Back") get a 48 dp touch target and a Button role, while the label keeps its look. */
object BackTap {
    fun modifier(onClick: () -> Unit): Modifier = Modifier
        .clickable(role = Role.Button, onClickLabel = "Go back", onClick = onClick)
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .wrapContentSize(Alignment.CenterStart)
}
