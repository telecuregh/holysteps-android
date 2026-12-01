package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FaithTradition
import com.holysteps.app.ui.theme.*

/**
 * One feature on its own screen: a back link, a title, a line of explanation, then the feature itself. Used for
 * tools that were sitting inline on a tab and making it long; the tab now shows a single tile that opens this.
 */
@Composable
fun DetailScreen(
    label: String,
    title: String,
    subtitle: String?,
    accent: Color,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // imePadding: the page shrinks above the keyboard, so the box being typed in scrolls into view and is never covered.
    Column(Modifier.fillMaxSize().background(BgDark).imePadding().verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.clickable(onClickLabel = "Go back", onClick = onBack).padding(vertical = 6.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, color = accent.readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(title, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        content()
    }
}

@Composable
fun FastingScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) =
    DetailScreen("🕊️ FAITH", "Fasting", "Set a fast, track it, and pray through it.", PurplePrimary, onBack) {
        FastingCard(viewModel = viewModel, state = state)
    }

@Composable
fun TraditionPracticeScreen(state: AppState, onBack: () -> Unit) {
    val t = state.user.faithTradition
    DetailScreen("${t.emoji} FAITH", "Your ${t.label} practice",
        if (t == FaithTradition.NON_DENOMINATIONAL) "Pick a tradition in Profile to get its daily prayers here." else "Today's prayers from your tradition.",
        PurplePrimary, onBack) {
        if (t != FaithTradition.NON_DENOMINATIONAL) TraditionPracticeCard(state)
    }
}

@Composable
fun AdaptiveCoachScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) =
    DetailScreen("🧠 FITNESS", "Adaptive Coach", "Tell the coach how you slept and what's weighing on you; it shapes today's plan.", GreenPrimary, onBack) {
        AdaptiveCoachCard(viewModel, state)
    }

@Composable
fun WalkTrackingScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) =
    DetailScreen("⚙️ FITNESS", "Auto tracking", "How HolySteps notices your walks on its own.", GreenPrimary, onBack) {
        AutoTrackCard(viewModel, state)
    }

@Composable
fun HeadachesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) =
    DetailScreen("🌸 CYCLE", "Headaches & your cycle", "Log headaches to see if they line up with your period.", PinkCycle, onBack) {
        MenstrualMigraineCard(state, onLog = { viewModel.logHeadache(it) }, onDelete = { viewModel.deleteHeadache(it) })
    }
