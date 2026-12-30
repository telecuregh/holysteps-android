package com.holysteps.app.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.holysteps.app.data.*
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.launch

/** Stock Play install errors outside the app do not always produce a callback.
 * The same help is available manually in App updates and during a required update. */
@Composable
internal fun PlayUpdateRecovery(ready: Boolean) {
    val required by PlayUpdates.required.collectAsState()
    val help by PlayUpdates.help.collectAsState()
    val locked by AppLock.locked.collectAsState()
    if ((!help && !required) || locked || AppLock.restoreOnly) return
    val context = LocalContext.current
    val session by Account.status.collectAsState()
    val age by TeenMode.band.collectAsState()
    val eligible = ready && age == AgeBand.ADULT && !KidsMode.active && KidsMode.savedKid(context) == null &&
        !TeenMode.under13Blocked(context) && !session.sessionEnded
    fun closeHelp() { PlayUpdates.help.value = false }
    AlertDialog(
        properties = DialogProperties(dismissOnClickOutside = false, securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = { if (help) closeHelp() },
        title = { Text(if (help) UpdateWords.get("help") else tr("Please update HolySteps")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!help) {
                    Text(UpdateWords.get("required"))
                    TextButton(onClick = { PlayUpdates.help.value = true }) { Text(UpdateWords.get("help")) }
                } else {
                    Text(UpdateWords.get("retry"))
                    if (eligible) key(session.username) {
                        UpdateFile(context, session)
                    } else {
                        Text(UpdateWords.get("stop"))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { AppUpdater.openPlayStore() }) { Text(tr("Open Google Play")) }
        },
        dismissButton = { if (help) TextButton(onClick = ::closeHelp) { Text(tr("Close")) } }
    )
}

// Only the active, unlocked profile may export. Never switch an account key
// or enable automatic backup to prepare a one-off update file.
@Composable
private fun UpdateFile(context: Context, original: Account.Status) {
    var code by remember { mutableStateOf<String?>(null) }
    var confirmCode by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun owner(value: String): Boolean {
        if (AppLock.locked.value || AppLock.restoreOnly || KidsMode.active || KidsMode.savedKid(context) != null ||
            TeenMode.band.value != AgeBand.ADULT || TeenMode.under13Blocked(context) ||
            Account.status.value != original || original.sessionEnded || Account.username(context) != original.username) return false
        val current = Backup.recoveryCode(context)
        return if (original.username != null) {
            original.signedIn && !original.needsPassword && !original.pendingUpload && current == value &&
                Account.ownsCode(context, value)
        } else current == null || current == value
    }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val savedCode = code
        code = null
        input = ""
        if (uri == null || savedCode == null || !owner(savedCode)) {
            busy = false
            note = "failed"
        } else scope.launch {
            val result = Backup.exportFile(context, uri, savedCode) { owner(savedCode) }
            note = when {
                result.isFailure || !owner(savedCode) -> "failed"
                PhoneProfiles.sharedPhone(context) -> "shared"
                else -> "verified"
            }
            busy = false
        }
    }

    Text(UpdateWords.get("limits"))
    if (note.isNotEmpty()) Text(UpdateWords.get(note))
    val active = code
    if (busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else if (active == null) {
        OutlinedButton(onClick = {
            val value = Backup.recoveryCode(context) ?: Vault.newRecoveryCode()
            if (owner(value)) {
                confirmCode = false
                code = value
                note = ""
            } else note = "stop"
        }) { Text(UpdateWords.get("save")) }
    } else if (!confirmCode) {
        Text(UpdateWords.get("key"))
        Text(Vault.grouped(active), style = MaterialTheme.typography.titleMedium)
        Button(onClick = { confirmCode = true }) { Text(UpdateWords.get("saved")) }
    } else {
        Text(UpdateWords.get("confirm"))
        TextButton(onClick = { input = ""; confirmCode = false }) { Text(UpdateWords.get("show")) }
        OutlinedTextField(value = input, onValueChange = { input = it.take(40) },
            label = { Text(tr("Recovery code")) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        Button(enabled = Vault.normalizeRecoveryCode(input) == active, onClick = {
            if (owner(active)) {
                busy = true
                input = ""
                runCatching { create.launch("HolySteps-update-" + System.currentTimeMillis() + ".hsb") }
                    .onFailure { busy = false; code = null; note = "failed" }
            } else { code = null; input = ""; note = "stop" }
        }) { Text(UpdateWords.get("choose")) }
    }
}

internal object UpdateWords {
    fun get(key: String): String {
        val lang = when (I18n.language.substringBefore('-')) { "es" -> 1; "de" -> 2; "it" -> 3; else -> 0 }
        return when (key) {
            "help" -> listOf("Trouble updating?", "¿Problemas al actualizar?", "Probleme beim Update?", "Problemi con l’aggiornamento?")
            "required" -> listOf("Update in Google Play to continue. Keep HolySteps installed.", "Actualiza en Google Play para continuar. Mantén HolySteps instalada.", "Bitte über Google Play aktualisieren. Lass HolySteps installiert.", "Aggiorna su Google Play per continuare. Lascia HolySteps installata.")
            "retry" -> listOf(
                "Keep HolySteps installed. Check free space and your connection, restart your phone and try Google Play again. Don’t clear HolySteps data.",
                "No desinstales HolySteps. Revisa el espacio y la conexión, reinicia el teléfono y vuelve a intentar en Google Play. No borres los datos de HolySteps.",
                "Lass HolySteps installiert. Prüfe Speicher und Verbindung, starte das Handy neu und versuche es erneut in Google Play. Lösche keine HolySteps-Daten.",
                "Non disinstallare HolySteps. Controlla spazio e connessione, riavvia il telefono e riprova su Google Play. Non cancellare i dati di HolySteps.")
            "limits" -> listOf(
                "Save this profile outside the app first. Uninstalling erases local data. Photos, personal music, some private records and other profiles are excluded. Keep the app if you need anything excluded.",
                "Guarda este perfil fuera de la app. Desinstalar borra los datos locales. No se incluyen fotos, música personal, algunos registros privados ni otros perfiles. Si los necesitas, conserva la app.",
                "Sichere dieses Profil außerhalb der App. Deinstallieren löscht lokale Daten. Fotos, eigene Musik, manche privaten Einträge und weitere Profile fehlen. Behalte die App, wenn du sie brauchst.",
                "Salva il profilo fuori dall’app. La disinstallazione cancella i dati locali. Foto, musica personale, alcuni dati privati e altri profili sono esclusi. Se ti servono, conserva l’app.")
            "save" -> listOf("Save and check a backup", "Guardar y verificar copia", "Sicherung speichern und prüfen", "Salva e verifica backup")
            "key" -> listOf(
                "Save this file’s code separately. Never share it. Choose a location you can access after reinstalling.",
                "Guarda el código por separado. No lo compartas. Elige una ubicación accesible tras reinstalar.",
                "Bewahre den Code separat auf. Teile ihn nie. Wähle einen nach der Neuinstallation zugänglichen Ort.",
                "Conserva il codice separatamente. Non condividerlo. Scegli un percorso accessibile dopo la reinstallazione.")
            "saved" -> listOf("I saved my code", "Guardé el código", "Code gesichert", "Ho salvato il codice")
            "confirm" -> listOf("Enter the code from your saved copy.", "Escribe el código que guardaste.", "Gib den gesicherten Code ein.", "Inserisci il codice salvato.")
            "show" -> listOf("Show code again", "Ver código de nuevo", "Code erneut anzeigen", "Mostra di nuovo il codice")
            "choose" -> listOf("Choose where to save", "Elegir dónde guardar", "Speicherort wählen", "Scegli dove salvare")
            "verified" -> listOf(
                "The saved file opened successfully. Check you can find it in Files and have the code and sign-in details. Only as a last resort, uninstall and reinstall from Google Play. Sign in to the same account, then choose Backup & restore → Restore from a file. Restoring replaces current data.",
                "El archivo guardado se abrió correctamente. Comprueba que tienes el archivo, el código y tus datos de acceso. Solo como último recurso, desinstala y reinstala desde Google Play. Inicia sesión con la misma cuenta y restaura desde el archivo en Copia de seguridad. Se reemplazan los datos actuales.",
                "Die Sicherung ließ sich öffnen. Prüfe Datei, Code und Zugangsdaten. Nur als letzten Ausweg deinstallieren und aus Google Play neu installieren. Mit demselben Konto anmelden und unter Sicherung aus der Datei wiederherstellen. Dabei werden aktuelle Daten ersetzt.",
                "Il file salvato si apre. Verifica file, codice e credenziali. Solo come ultima risorsa disinstalla e reinstalla da Google Play. Accedi allo stesso account e ripristina dal file in Backup e ripristino. I dati attuali saranno sostituiti.")
            "shared" -> listOf("This profile’s file opened. Other profiles may still be on this phone. Keep the app installed.", "La copia se abrió. Puede haber otros perfiles. No desinstales la app.", "Die Datei ließ sich öffnen. Es könnte weitere Profile geben. App installiert lassen.", "Il file si apre. Potrebbero esserci altri profili. Non disinstallare l’app.")
            "failed" -> listOf("Backup not verified. Keep the app installed and try another folder.", "Copia sin verificar. No desinstales la app. Prueba otra carpeta.", "Sicherung nicht bestätigt. Lass die App installiert und versuche einen anderen Ordner.", "Backup non verificato. Non disinstallare l’app. Prova un’altra cartella.")
            else -> listOf("No verified backup for this profile. Keep the app installed and contact support@holysteps.org.", "No hay copia verificada. No desinstales la app. Contacta con support@holysteps.org.", "Keine bestätigte Sicherung. App installiert lassen und support@holysteps.org kontaktieren.", "Nessun backup verificato. Non disinstallare l’app. Contatta support@holysteps.org.")
        }[lang]
    }
}
