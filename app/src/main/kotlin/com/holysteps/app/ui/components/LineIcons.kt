package com.holysteps.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.holysteps.app.ui.theme.GoldText

/**
 * Line icons in place of emoji in the app's chrome (cards, buttons, headers): the data keeps its emoji (search
 * entries, notifications, share text), and the screen draws the matching Material outlined icon in gold or muted
 * text instead. Never a sparkle or "AI stars" icon (the owner's rule): ✨ maps to a plain sun.
 */
object LineIcons {
    /** The outlined icon for [emoji], or null when there is no good match. */
    fun forEmoji(emoji: String): ImageVector? = when (emoji.replace("️", "").trim()) {
        "🙏", "✝", "🤲", "🕯" -> Icons.Outlined.VolunteerActivism
        "📖", "📚", "📜" -> Icons.Outlined.MenuBook
        "🎧", "🎵", "🎶", "🎼" -> Icons.Outlined.Headphones
        "📓", "📝", "✍", "🖊" -> Icons.Outlined.EditNote
        "👣", "🚶", "🚶‍♀", "🚶‍♂", "👟", "🐢" -> Icons.Outlined.DirectionsWalk
        "🏃", "🏃‍♀", "🏃‍♂" -> Icons.Outlined.DirectionsRun
        "🥾", "⛰", "🏔" -> Icons.Outlined.Hiking
        "🌙", "😴", "🛌", "💤" -> Icons.Outlined.Bedtime
        "🌅", "🌄" -> Icons.Outlined.WbTwilight
        "☀", "🌞", "✨", "🌟", "⭐" -> Icons.Outlined.WbSunny
        "🌤", "⛅" -> Icons.Outlined.FilterDrama
        "☁", "🌧", "🌦", "⛈" -> Icons.Outlined.Cloud
        "💪", "🏋", "🏋‍♀", "🏋‍♂" -> Icons.Outlined.FitnessCenter
        "🌸", "🌹", "🌺", "🌷", "💐" -> Icons.Outlined.LocalFlorist
        "🌱", "🌿", "🍃" -> Icons.Outlined.Eco
        "📊" -> Icons.Outlined.BarChart
        "📈" -> Icons.Outlined.TrendingUp
        "🧠" -> Icons.Outlined.Psychology
        "🏆", "🥇", "🎖", "🏅" -> Icons.Outlined.EmojiEvents
        "🧘", "🧘‍♀", "🧘‍♂" -> Icons.Outlined.SelfImprovement
        "💬", "🗨" -> Icons.Outlined.Forum
        "💗", "❤", "💛", "🤍", "💞", "💕", "🫶", "💖", "🩷" -> Icons.Outlined.FavoriteBorder
        "🤝" -> Icons.Outlined.Handshake
        "🩺", "🫀" -> Icons.Outlined.MonitorHeart
        "🛡" -> Icons.Outlined.Shield
        "🕊", "🌬" -> Icons.Outlined.Air
        "🛋" -> Icons.Outlined.Weekend
        "⚡", "🔋" -> Icons.Outlined.Bolt
        "💧", "🚰" -> Icons.Outlined.WaterDrop
        "💊" -> Icons.Outlined.Medication
        "⛪" -> Icons.Outlined.Church
        "🧭" -> Icons.Outlined.Explore
        "🎙", "🎤" -> Icons.Outlined.Mic
        "🌡" -> Icons.Outlined.Thermostat
        "📱" -> Icons.Outlined.Smartphone
        "🎁" -> Icons.Outlined.CardGiftcard
        "🧸", "🍼", "👶" -> Icons.Outlined.ChildCare
        "🤰" -> Icons.Outlined.PregnantWoman
        "🌐" -> Icons.Outlined.Language
        "💡" -> Icons.Outlined.Lightbulb
        "📋", "✅", "☑" -> Icons.Outlined.Checklist
        "🌊" -> Icons.Outlined.Water
        "📅", "🗓" -> Icons.Outlined.CalendarMonth
        "🔥" -> Icons.Outlined.LocalFireDepartment
        "🎯" -> Icons.Outlined.TrackChanges
        "⏱", "⏰", "⌛" -> Icons.Outlined.Timer
        "📍" -> Icons.Outlined.Place
        "🗺" -> Icons.Outlined.Map
        "🍎", "🥗", "🍽" -> Icons.Outlined.Restaurant
        "👥", "👨‍👩‍👧", "👪" -> Icons.Outlined.Groups
        "🩹" -> Icons.Outlined.Healing
        "🔒", "🔐" -> Icons.Outlined.Lock
        "⚙" -> Icons.Outlined.Settings
        "❓", "❔" -> Icons.Outlined.HelpOutline
        "ℹ" -> Icons.Outlined.Info
        "🔔" -> Icons.Outlined.NotificationsNone
        "📏" -> Icons.Outlined.Straighten
        "🙈" -> Icons.Outlined.VisibilityOff
        "👤", "🧑", "👩", "👨" -> Icons.Outlined.PersonOutline
        "⌚" -> Icons.Outlined.Watch
        "🎂" -> Icons.Outlined.Cake
        "🗑" -> Icons.Outlined.DeleteOutline
        "💳", "💰" -> Icons.Outlined.CreditCard
        "📦" -> Icons.Outlined.Inventory
        "💻", "🖥" -> Icons.Outlined.Computer
        "🎉", "🙌", "🥳" -> Icons.Outlined.Celebration
        "🏠", "🏡" -> Icons.Outlined.Home
        "🌳", "🏞" -> Icons.Outlined.Park
        "📷", "📸" -> Icons.Outlined.PhotoCamera
        "🚗" -> Icons.Outlined.DirectionsCar
        "👑", "💎" -> Icons.Outlined.WorkspacePremium
        "😊", "🙂", "😌" -> Icons.Outlined.SentimentSatisfied
        "🩸" -> Icons.Outlined.WaterDrop
        "🫁" -> Icons.Outlined.Air
        "🪞" -> Icons.Outlined.Face
        "🧺" -> Icons.Outlined.Inventory
        "📵" -> Icons.Outlined.PhoneDisabled
        "🔑" -> Icons.Outlined.VpnKey
        "🎒" -> Icons.Outlined.School
        else -> null
    }

    /** The icon for a screen route (Home's four steps and shortcuts), or null. */
    fun forRoute(route: String): ImageVector? = when (route.substringBefore('?').substringBefore('/')) {
        "faith", "prayer_list", "pray_about", "breath_prayer" -> Icons.Outlined.VolunteerActivism
        "devotional", "bible", "bible_studies", "bible_walk" -> Icons.Outlined.MenuBook
        "journal", "sermon_notes" -> Icons.Outlined.EditNote
        "walk", "walk_live", "treadmill", "prayer_walk", "mindful_walk" -> Icons.Outlined.DirectionsWalk
        "checkin" -> Icons.Outlined.Mood
        "cycle", "period_days" -> Icons.Outlined.LocalFlorist
        "sleep" -> Icons.Outlined.Bedtime
        "audio", "music", "mind_tracks" -> Icons.Outlined.Headphones
        "coach", "program", "programs", "strength_log" -> Icons.Outlined.FitnessCenter
        "mens_health" -> Icons.Outlined.FitnessCenter
        "vitality" -> Icons.Outlined.Spa
        else -> null
    }
}

/**
 * The line icon for [emoji] (gold by default). Falls back to a small gold ring when the emoji has no match, so an
 * emoji never shows as an icon in the chrome.
 */
@Composable
fun EmojiLineIcon(emoji: String, modifier: Modifier = Modifier, tint: Color = GoldText, size: Dp = 18.dp, route: String? = null) {
    val icon = route?.let { LineIcons.forRoute(it) } ?: LineIcons.forEmoji(emoji)
    if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
    else Canvas(modifier.size(size)) {
        drawCircle(tint, radius = this.size.minDimension * 0.28f, style = androidx.compose.ui.graphics.drawscope.Stroke(this.size.minDimension * 0.09f))
    }
}

/** A cloud with rain under it, drawn from the outlined cloud (Material has no outlined rain cloud). */
@Composable
fun RainCloudIcon(tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size)) {
        Icon(Icons.Outlined.Cloud, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.82f).align(Alignment.TopCenter))
        Canvas(Modifier.size(size)) {
            val w = this.size.width; val h = this.size.height
            val sw = w * 0.07f
            listOf(0.34f, 0.52f, 0.70f).forEach { x ->
                drawLine(tint, Offset(w * x, h * 0.80f), Offset(w * (x - 0.06f), h * 0.96f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
    }
}
