package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.HolyStepsTheme

// Synthetic Home-only snapshots. The tab labels are a design fixture, outside ReviewHome.
private enum class Sample { Fresh, Eligible, Running, Wellness, Woman, Man, Teen, PermissionOff }

@Composable
private fun HomeSample(sample: Sample, hour: Int) {
    val date = "2026-12-21"
    val now = java.time.Instant.parse("2026-12-21T08:00:00Z").toEpochMilli()
    val end = now + 4 * WebStore.DAY_MS
    val new = sample == Sample.Fresh || sample == Sample.Eligible
    val user = when (sample) {
        Sample.Fresh, Sample.Eligible -> UserProfile()
        Sample.Running -> UserProfile(name = "Sam", trialUsedAt = now - 3 * WebStore.DAY_MS,
            planEnds = PlanEnds(end, end, end, end))
        Sample.Wellness -> UserProfile(name = "Alex", contentMode = ContentMode.WELLNESS)
        Sample.Woman -> UserProfile(name = "Ama", gender = UserGender.FEMALE, isPremium = true)
        Sample.Man -> UserProfile(name = "Ben", gender = UserGender.MALE, adminGrantedPremium = true)
        Sample.Teen -> UserProfile(name = "Jo")
        Sample.PermissionOff -> UserProfile(name = "Sam")
    }
    val state = AppState(user = user, trialChecked = sample == Sample.Eligible,
        todaySteps = if (new || sample == Sample.PermissionOff) 0 else 2430,
        walkStreakDays = if (new) 0 else 3, stepPermissionGranted = sample != Sample.PermissionOff,
        bibleReadingDay = if (sample == Sample.Woman) 3 else 1,
        dailyVerse = DailyVerse("We walk by faith, not by sight.", "2 Corinthians 5:7"))
    HolyStepsTheme {
        Box(Modifier.fillMaxSize().background(Color(0xFF151728))) {
            ReviewHome(state, hour, now, date, sample == Sample.Teen) {}
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xFF222538)).padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Home", if (user.contentMode.isFaith) "Faith" else "Mind", "Fitness", "Wellness", "Profile")
                    .forEach { Text(it, color = if (it == "Home") Color(0xFFF0C574) else Color.White, fontSize = 12.sp) }
            }
        }
    }
}

@Preview(name = "Fresh install · Home only", widthDp = 360, heightDp = 1450)
@Composable private fun FreshHome() = HomeSample(Sample.Fresh, 8)

@Preview(name = "Trial not started", widthDp = 360, heightDp = 1500)
@Composable private fun EligibleHome() = HomeSample(Sample.Eligible, 8)

@Preview(name = "Trial running", widthDp = 360, heightDp = 1450)
@Composable private fun RunningHome() = HomeSample(Sample.Running, 13)

@Preview(name = "Wellness", widthDp = 360, heightDp = 1450)
@Composable private fun WellnessHome() = HomeSample(Sample.Wellness, 19)

@Preview(name = "Woman · paid", widthDp = 360, heightDp = 1540)
@Composable private fun WomanHome() = HomeSample(Sample.Woman, 8)

@Preview(name = "Man · admin", widthDp = 360, heightDp = 1450)
@Composable private fun ManHome() = HomeSample(Sample.Man, 20)

@Preview(name = "Teen · concept only", widthDp = 360, heightDp = 1450)
@Composable private fun TeenHomeSample() = HomeSample(Sample.Teen, 14)

@Preview(name = "Step permission off", widthDp = 320, heightDp = 1550)
@Composable private fun PermissionOffHome() = HomeSample(Sample.PermissionOff, 8)
