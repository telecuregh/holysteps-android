package com.holysteps.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.components.HarmonyMark
import com.holysteps.app.ui.theme.*

private data class LanguageGateCopy(
    val title: String,
    val detail: String,
    val recommended: String,
    val continueLabel: String,
)

/** Copy follows the currently highlighted language, so a tap previews the choice before it is saved. */
private fun languageGateCopy(choice: I18n.Choice): LanguageGateCopy = when (choice) {
    I18n.Choice.DE -> LanguageGateCopy(
        "Wähle deine Sprache",
        "Einrichtung, Gesundheitsinformationen und Glaubensinhalte werden in dieser Sprache angezeigt. Du kannst sie später im Profil ändern.",
        "Für dein Gerät empfohlen",
        "Weiter",
    )
    I18n.Choice.ES_419, I18n.Choice.ES_ES -> LanguageGateCopy(
        "Elige tu idioma",
        "La configuración, la orientación de salud y el contenido de fe aparecerán en este idioma. Puedes cambiarlo después en tu perfil.",
        "Recomendado para tu dispositivo",
        "Continuar",
    )
    I18n.Choice.IT -> LanguageGateCopy(
        "Scegli la tua lingua",
        "La configurazione, le indicazioni sulla salute e i contenuti di fede saranno mostrati in questa lingua. Potrai cambiarla in seguito nel profilo.",
        "Consigliata per il tuo dispositivo",
        "Continua",
    )
    else -> LanguageGateCopy(
        "Choose your language",
        "Setup, wellness guidance, and faith content will use this language. You can change it later in Profile.",
        "Recommended for your device",
        "Continue",
    )
}

/**
 * The first interactive screen on a fresh install. The phone's best certified language is highlighted, but the person
 * must confirm it. A concrete choice keeps sensitive health and faith wording stable if the phone language changes.
 */
@Composable
fun FirstRunLanguageScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val suggested = remember { I18n.suggestedChoice() }
    var selected by rememberSaveable { mutableStateOf(suggested) }
    val choices = remember { I18n.selectableChoices.filter { it != I18n.Choice.SYSTEM } }
    val copy = languageGateCopy(selected)

    Column(
        Modifier.fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HarmonyMark(width = 140.dp)
        Spacer(Modifier.height(24.dp))
        androidx.compose.material3.Text(
            copy.title,
            color = TextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        androidx.compose.material3.Text(
            copy.detail,
            color = TextMuted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp, bottom = 22.dp),
        )
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            choices.forEach { choice ->
                val selectedNow = selected == choice
                Row(
                    Modifier.fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selectedNow) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                        .border(1.dp, if (selectedNow) PurplePrimary else NeutralOverlay(0.12f), RoundedCornerShape(16.dp))
                        .clickable(role = Role.RadioButton) { selected = choice }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selectedNow, onClick = { selected = choice })
                    androidx.compose.material3.Text(
                        choice.label,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (choice == suggested) {
                        androidx.compose.material3.Text(
                            copy.recommended,
                            color = PurpleText,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 112.dp),
                        )
                    }
                }
            }
        }
        Button(
            onClick = {
                I18n.setChoice(ctx, selected)
                (ctx as? Activity)?.recreate()
            },
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(top = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary),
        ) {
            androidx.compose.material3.Text(copy.continueLabel, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
