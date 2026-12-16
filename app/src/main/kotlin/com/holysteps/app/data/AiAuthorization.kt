package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * The signed AI authorizations (IN-APP-STRINGS A5a `auth.ai.chat.v3`, A5b `auth.ai.journal.v3`), in English and
 * Spanish. No provider name, no retention days, no country. AI Chat asks for A5a before the first message is sent and
 * again after it ends (one year); it can be revoked in Profile → Privacy. The signature (name or initials) and dates
 * stay on this phone only.
 *
 * A5b is kept for parity with iOS: on Android, journal reflections are written on the phone and no journal entry is
 * ever sent (AiDisclosure.ON_PHONE), so its screen is not shown.
 */
object AiAuthorization {
    const val CHAT = "auth.ai.chat.v3"
    const val JOURNAL = "auth.ai.journal.v3"
    private const val FILE = "hs_ai_auth"

    data class Text(val title: String, val body: String, val signLabel: String, val sign: String, val notNow: String)

    private const val CHAT_BODY_EN =
        "AI Chat is an AI system, not a person, a pastor, a counselor or a doctor. Its answers can be wrong. It is for adults 18 and older with a paid plan.\n\n" +
        "Who shares it: AMDAN HOLDINGS LLC (HolySteps).\n\n" +
        "Who receives it: our AI service provider, which generates the answers. Your message passes through our server, and HolySteps doesn't keep a copy.\n\n" +
        "What is sent: only the words you type in AI Chat and the recent replies in the same chat. We remove email addresses, phone numbers and links first, and we never send your name, profile, logs, steps, wearable data or location. Don't type details about your periods, fertility, pregnancy or sex life. HolySteps blocks messages that look like they do.\n\n" +
        "How it may be used: to generate the answer. The provider may keep your messages for a limited time under its terms, to monitor for abuse of its service. Your chat history stays on your phone.\n\n" +
        "{transferLine}" +
        "Ends: {expiry} (one year from today). Then AI Chat asks you again.\n\n" +
        "Your rights: You don't have to sign this to use HolySteps. You can revoke it at any time in Profile → Privacy → My authorizations. Messages already sent can't be called back. You have the right to a copy of this authorization."

    private const val CHAT_BODY_ES =
        "El Chat con IA es un sistema de IA, no una persona, un pastor, un consejero ni un médico. Sus respuestas pueden tener errores. Es para personas adultas de 18 años o más con un plan de pago.\n\n" +
        "Quién los comparte: AMDAN HOLDINGS LLC (HolySteps).\n\n" +
        "Quién los recibe: nuestro proveedor de servicios de IA, que genera las respuestas. Tu mensaje pasa por nuestro servidor, y HolySteps no guarda ninguna copia.\n\n" +
        "Qué se envía: solo las palabras que escribes en el Chat con IA y las respuestas recientes del mismo chat. Antes quitamos correos, números de teléfono y enlaces, y nunca enviamos tu nombre, tu perfil, tus registros, tus pasos, los datos de tu reloj o anillo ni tu ubicación. No escribas detalles sobre tus periodos, fertilidad, embarazo o vida sexual. HolySteps bloquea los mensajes que parezcan tratar de eso.\n\n" +
        "Cómo se puede usar: para generar la respuesta. El proveedor puede guardar tus mensajes durante un tiempo limitado, según sus condiciones, para vigilar el abuso de su servicio. Tu historial de chat se queda en tu teléfono.\n\n" +
        "{transferLine}" +
        "Termina: el {expiry} (un año a partir de hoy). Después, el Chat con IA te lo vuelve a preguntar.\n\n" +
        "Tus derechos: No tienes que firmar esto para usar HolySteps. Puedes revocarla cuando quieras en Perfil → Privacidad → Mis autorizaciones. Los mensajes ya enviados no se pueden recuperar. Tienes derecho a una copia de esta autorización."

    private const val JOURNAL_BODY_EN =
        "What is sent: the text of each journal entry you save, from the Faith or Wellness journal only, so our AI service provider can write a short reflection. Entries from the Cycle, Pregnancy, Postpartum and Body & energy areas, prayer entries and Freedom are never sent. HolySteps also skips any entry that looks like it's about your cycle, fertility, pregnancy or sex life, and tells you it did.\n\n" +
        "Who receives it, how it may be used, and how long it is kept: the same as AI Chat. Our AI service provider may use it only to write the reflection. The provider may keep it for a limited time under its terms, to monitor for abuse of its service.\n\n" +
        "{transferLine}" +
        "Ends: {expiry} (one year from today).\n\n" +
        "Your rights: You don't have to sign this to use the journal. You can revoke it at any time in Profile → Privacy → My authorizations. You have the right to a copy of this authorization."

    private const val JOURNAL_BODY_ES =
        "Qué se envía: el texto de cada entrada que guardes, solo del diario de Fe o de Bienestar, para que nuestro proveedor de servicios de IA escriba una breve reflexión. Nunca se envían las entradas de las áreas de Ciclo, Embarazo, Posparto y Cuerpo y energía, las entradas de oración ni Freedom. HolySteps también omite cualquier entrada que parezca tratar de tu ciclo, fertilidad, embarazo o vida sexual, y te avisa.\n\n" +
        "Quién la recibe, cómo se puede usar y cuánto tiempo se guarda: igual que en el Chat con IA. Nuestro proveedor de servicios de IA solo puede usarla para escribir la reflexión. El proveedor puede guardarla durante un tiempo limitado, según sus condiciones, para vigilar el abuso de su servicio.\n\n" +
        "{transferLine}" +
        "Termina: el {expiry} (un año a partir de hoy).\n\n" +
        "Tus derechos: No tienes que firmar esto para usar el diario. Puedes revocarla cuando quieras en Perfil → Privacidad → Mis autorizaciones. Tienes derecho a una copia de esta autorización."

    /** Pure: the authorization [key] in English or Spanish, with [expiry] filled in. No transfer line outside the EU/UK. Tested. */
    fun text(key: String, spanish: Boolean, expiry: String, transferLine: String? = null): Text {
        val chat = key == CHAT
        val title = when {
            chat && spanish -> "Autorización para enviar tus mensajes del chat a nuestro proveedor de servicios de IA"
            chat -> "Authorization to send your chat messages to our AI service provider"
            spanish -> "Autorización para enviar entradas del diario a nuestro proveedor de servicios de IA para reflexiones"
            else -> "Authorization to send journal entries to our AI service provider for reflections"
        }
        val raw = when {
            chat && spanish -> CHAT_BODY_ES
            chat -> CHAT_BODY_EN
            spanish -> JOURNAL_BODY_ES
            else -> JOURNAL_BODY_EN
        }
        val body = raw.replace("{expiry}", expiry).replace("{transferLine}", transferLine?.takeIf { it.isNotBlank() }?.let { "$it\n\n" } ?: "")
        return if (spanish) Text(title, body, "Escribe tu nombre o iniciales para firmar", "Firmar autorización", "Ahora no")
        else Text(title, body, "Type your name or initials to sign", "Sign authorization", "Not now")
    }

    /** The texts in the app's language (Spanish packs → Spanish; everything else English, the signed version). */
    fun textNow(key: String, expiry: String): Text = text(key, com.holysteps.app.i18n.I18n.language.startsWith("es"), expiry)

    /** Pure: one year after [signedDay] (ISO date). */
    fun expiryOf(signedDay: String): String = runCatching { java.time.LocalDate.parse(signedDay).plusYears(1).toString() }.getOrDefault("")

    /** Pure: whether a signature from [signedDay] is still in force on [today]. Tested. */
    fun inForce(signedDay: String?, today: java.time.LocalDate): Boolean {
        val d = signedDay?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() } ?: return false
        return today.isBefore(d.plusYears(1))
    }

    private fun p(ctx: Context) = SealedPrefs.of(ctx, FILE)

    fun signedDay(ctx: Context, key: String): String? =
        runCatching { p(ctx).getString(key, null)?.let { JSONObject(it).optString("day") } }.getOrNull()?.takeIf { it.isNotBlank() }

    fun allowed(ctx: Context, key: String): Boolean = inForce(signedDay(ctx, key), java.time.LocalDate.now())

    /** Records the signature on this phone (never sent). False when nothing was typed. */
    fun sign(ctx: Context, key: String, signature: String): Boolean {
        val s = signature.trim()
        if (s.isEmpty()) return false
        p(ctx).edit().putString(key, JSONObject().put("sig", s.take(80)).put("day", java.time.LocalDate.now().toString())
            .put("lang", com.holysteps.app.i18n.I18n.language).toString()).commit()
        return true
    }

    fun revoke(ctx: Context, key: String) { p(ctx).edit().remove(key).commit() }
}
