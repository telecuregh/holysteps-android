package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.holysteps.app.ui.components.lockedDim
import com.holysteps.app.data.paywallReason
import com.holysteps.app.data.lockLabel
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.FeatureSearch
import com.holysteps.app.data.Feature
import com.holysteps.app.data.canUse
import com.holysteps.app.data.UserGender
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/** Find anything by name: type a word and tap the result. */
@Composable
fun SearchScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val faith = state.user.contentMode.isFaith
    val catalog = remember(faith, state.user.gender, state.aiFeaturesOn) {
        FeatureSearch.catalog(faith, state.user.gender != UserGender.MALE).filter { state.aiFeaturesOn || it.route != "chat" }
            .filter { it.route != "church" || state.user.canUse(Feature.CHURCH) }
    }
    val results = remember(query, catalog) { FeatureSearch.search(catalog, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val suggestions = remember(catalog) {
        val wanted = if (faith) listOf("Read the Bible", "Prayer List", "Sleep", "Walk", "Journal", "Devotional", "Rings & watches", "Profile & settings")
        else listOf("Sleep", "Walk", "Journal", "Breathing Pace", "Audio Sanctuary", "Rings & watches", "Profile & settings")
        wanted.mapNotNull { w -> catalog.firstOrNull { it.title == w } }
    }

    Column(Modifier.fillMaxSize().background(BgDark).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(48.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(BgSurface)
                    .border(1.dp, NeutralOverlay(0.10f), RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search features, stories, settings", color = TextMuted, fontSize = 15.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it.take(60) }, singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(TextPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    )
                }
                if (query.isNotEmpty()) Text("✕", color = TextMuted, fontSize = 14.sp, modifier = Modifier.clickable { query = "" }.padding(start = 8.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("Clear") })
            }
        }
        Spacer(Modifier.height(16.dp))
        when {
            query.isBlank() -> {
                Text("Popular", color = TextMuted, fontSize = 12.sp, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(8.dp))
                ResultList(suggestions, state, onNavigate)
            }
            results.isEmpty() -> Text(if (!faith) "Nothing by that name yet. Try another word." else "Nothing called \"${query.trim()}\". Try another word, like \"sleep\", \"prayer\" or \"steps\".",
                color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 12.dp))
            else -> ResultList(results, state, onNavigate)
        }
    }
}

/** Screens that are wholly a paid feature: in results they show grayed out with their plan, and can't be opened. */
private val PAID_ROUTES = mapOf(
    "form_coach" to com.holysteps.app.data.Feature.FORM_COACH, "challenges" to com.holysteps.app.data.Feature.REAL_STAKES,
    "church" to com.holysteps.app.data.Feature.CHURCH, "trends" to com.holysteps.app.data.Feature.TRENDS,
    "family_relay" to com.holysteps.app.data.Feature.FAMILY_RELAY, "partner_coaching" to com.holysteps.app.data.Feature.PARTNER_COACHING,
)

@Composable
private fun ResultList(items: List<FeatureSearch.Item>, state: AppState, onNavigate: (String) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
        items(items, key = { it.route + it.title }) { item ->
            val paid = PAID_ROUTES[item.route]?.takeIf { !state.user.canUse(it) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                    .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(16.dp))
                    .then(if (paid != null) Modifier.lockedLook(paid.paywallReason(), dimAll = false) else Modifier.clickable {
                        if (item.route == "profile") SubTabRequest.profileTarget = item.profileTarget
                        onNavigate(item.route)
                    }).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Locked: the emoji and words are grayed out, the lock label stays fully readable, and a tap opens the plans.
                val dim = if (paid != null) Modifier.lockedDim() else Modifier
                com.holysteps.app.ui.components.EmojiLineIcon(item.emoji, modifier = dim, tint = GoldText, size = 20.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).then(dim)) {
                    Text(item.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (paid != null) com.holysteps.app.ui.components.LockTag(paid.lockLabel(state.user.contentMode.isFaith))
                else { Text(item.kind.label, color = TextSubtle, fontSize = 11.sp); Text("  ›", color = TextMuted, fontSize = 18.sp) }
            }
        }
    }
}
