package com.holysteps.app.ui.screens

import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.HomeBlock
import com.holysteps.app.data.sealedPrefs
import com.holysteps.app.i18n.tr

@Composable
internal fun homeBlocks(faith: Boolean): List<HomeBlock> {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.sealedPrefs("home_layout") }
    val mode = if (faith) "faith" else "wellness"
    fun read() = HomeBlock.read(prefs.getString(mode, null), faith)
    var blocks by remember(prefs, mode) { mutableStateOf(read()) }
    DisposableEffect(prefs, mode) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == mode || key == null) blocks = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return blocks
}

@Composable
internal fun EditHomeButton(faith: Boolean, focused: Boolean = false) {
    val ctx = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Tune, null)
        Spacer(Modifier.width(8.dp))
        Text(homeLabel("Edit Home"))
    }
    if (!editing) return
    val mode = if (faith) "faith" else "wellness"
    val prefs = remember(ctx) { ctx.sealedPrefs("home_layout") }
    var raw by rememberSaveable(mode) { mutableStateOf(prefs.getString(mode, "").orEmpty()) }
    val shown = HomeBlock.read(raw, faith)
    fun update(items: List<HomeBlock>) { raw = items.joinToString(",") { it.name } }
    Dialog(onDismissRequest = { editing = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.padding(12.dp).widthIn(max = 500.dp).fillMaxWidth().fillMaxHeight(.92f),
            shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(homeLabel("Edit Home"), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (focused) Text(homeLabel("Choose All tabs in Profile to see Home."))
                    Text(homeLabel("Choose and reorder your cards."))
                    if (shown.all { it in listOf(HomeBlock.SHORTCUTS, HomeBlock.RINGS, HomeBlock.SEASON) }) {
                        Text(homeLabel("These cards can be hidden until there’s activity or a seasonal walk."))
                    } else if (faith) Text(homeLabel("Seasonal walks appear when available."),
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    Text(homeLabel("On Home"), style = MaterialTheme.typography.titleMedium)
                    shown.forEachIndexed { index, item ->
                        key(item) {
                            val name = homeLabel(item.title)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name, modifier = Modifier.weight(1f))
                                IconButton(enabled = index > 0, onClick = { update(HomeBlock.move(shown,index,-1)) }) {
                                    Icon(Icons.Default.KeyboardArrowUp, homeLabel("Move up") + " " + name)
                                }
                                IconButton(enabled = index < shown.lastIndex, onClick = { update(HomeBlock.move(shown,index,1)) }) {
                                    Icon(Icons.Default.KeyboardArrowDown, homeLabel("Move down") + " " + name)
                                }
                                IconButton(enabled = shown.size > 1, onClick = { update(shown - item) }) {
                                    Icon(Icons.Default.RemoveCircleOutline, homeLabel("Remove") + " " + name)
                                }
                            }
                        }
                    }
                    val hidden = HomeBlock.available(faith) - shown.toSet()
                    if (hidden.isNotEmpty()) Text(homeLabel("Add to Home"), style = MaterialTheme.typography.titleMedium)
                    hidden.forEach { item ->
                        Row(Modifier.fillMaxWidth().clickable { update(shown + item) }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, homeLabel("Add"))
                            Spacer(Modifier.width(12.dp))
                            Text(homeLabel(item.title))
                        }
                    }
                    TextButton(onClick = { update(HomeBlock.defaults) }) { Text(homeLabel("Restore defaults")) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editing = false }) { Text(homeLabel("Cancel")) }
                    Button(onClick = {
                        prefs.edit().putString(mode, shown.joinToString(",") { it.name }).apply()
                        editing = false
                    }) { Text(homeLabel("Save")) }
                }
            }
        }
    }
}

private fun homeLabel(key: String): String {
    val lang = com.holysteps.app.i18n.I18n.language.substringBefore('-')
    fun localized(de: String, es: String, it: String) = when (lang) {
        "de" -> de
        "es" -> es
        "it" -> it
        else -> tr(key)
    }
    return when (key) {
        "These cards can be hidden until there’s activity or a seasonal walk." -> localized("Diese Karten können bis zu einer Aktivität oder einem saisonalen Spaziergang ausgeblendet bleiben.", "Estas tarjetas pueden quedar ocultas hasta que haya actividad o una caminata de temporada.", "Queste schede possono restare nascoste fino a quando non ci sono attività o una camminata stagionale.")
        "Edit Home" -> localized("Startseite bearbeiten", "Editar inicio", "Modifica Home")
        "Choose All tabs in Profile to see Home." -> localized("Wähle im Profil „Alle Tabs“, um die Startseite zu sehen.", "Elige Todas las pestañas en Perfil para ver Inicio.", "Scegli Tutte le schede nel Profilo per vedere la Home.")
        "Choose and reorder your cards." -> localized("Wähle deine Karten und ihre Reihenfolge.", "Elige y ordena tus tarjetas.", "Scegli e riordina le schede.")
        "Seasonal walks appear when available." -> localized("Saisonale Spaziergänge erscheinen, wenn sie verfügbar sind.", "Las caminatas de temporada aparecen cuando están disponibles.", "Le camminate stagionali appaiono quando disponibili.")
        "On Home" -> localized("Auf der Startseite", "En Inicio", "Nella Home")
        "Move up" -> localized("Nach oben", "Subir", "Sposta su")
        "Move down" -> localized("Nach unten", "Bajar", "Sposta giù")
        "Add to Home" -> localized("Zur Startseite hinzufügen", "Agregar a Inicio", "Aggiungi alla Home")
        "Restore defaults" -> localized("Standard wiederherstellen", "Restaurar valores predeterminados", "Ripristina impostazioni iniziali")
        "Progress rings" -> localized("Fortschrittsringe", "Anillos de progreso", "Anelli dei progressi")
        "Seasonal walk" -> localized("Saisonaler Spaziergang", "Caminata de temporada", "Camminata stagionale")
        "Your usual" -> localized("Häufig genutzt", "Lo que más usas", "Le tue attività abituali")
        "Your day so far" -> localized("Dein Tag bisher", "Tu día hasta ahora", "La tua giornata finora")
        else -> tr(key)
    }
}
