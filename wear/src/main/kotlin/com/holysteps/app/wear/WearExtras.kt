package com.holysteps.app.wear

import com.holysteps.app.wear.Prayers.Line

/**
 * Every line of the watch's Breathe and Workout screens, in English and Spanish. Faith lines have a neutral twin and are
 * used only when the phone's Faith in Fitness is Full ([WearFaith.faith]); otherwise the screens carry no faith words.
 */
object WearExtras {
    val BREATHE = Line("Breathe", "Respirar")
    val WORKOUT = Line("Workout", "Ejercicio")
    val DONE = Line("Done", "Listo")

    // ── Breathe ─────────────────────────────────────────────────────────────────────────────────────────────────
    val BREATHE_INTRO = Line("Two minutes. Close your eyes and feel each breath.", "Dos minutos. Cierra los ojos y siente cada respiración.")
    val CALMING = Line("Calming breath", "Respiración calmante")
    val BOX = Line("Box breathing", "Respiración en caja")
    val SLEEP_478 = Line("4-7-8 for sleep", "4-7-8 para dormir")
    val PACED = Line("Paced, 6 a minute", "Pausada, 6 por minuto")
    val SHOW_HEART = Line("Show my heart rate", "Mostrar mi pulso")
    val BREATHE_IN = Line("Breathe in", "Inhala")
    val HOLD = Line("Hold", "Mantén")
    val BREATHE_OUT = Line("Breathe out", "Exhala")
    val GET_READY = Line("Get ready", "Prepárate")
    private val FINISHED_FAITH = Line("Amen 🙏", "Amén 🙏")
    private val FINISHED = Line("Well done", "Bien hecho")
    fun finished(faith: Boolean, lang: String) = (if (faith) FINISHED_FAITH else FINISHED).of(lang)
    fun heartRate(from: Int, to: Int, lang: String) = if (lang == "es") "Pulso $from → $to" else "Heart rate $from → $to"
    fun round(n: Int, of: Int, lang: String) = if (lang == "es") "Ronda $n de $of" else "Round $n of $of"

    // ── Workout ─────────────────────────────────────────────────────────────────────────────────────────────────
    val WORKOUT_INTRO = Line("Feel each move start. No need to look.", "Siente el inicio de cada movimiento. No hace falta mirar.")
    val WORKOUT_CAUTION = Line(
        "Skip any move that hurts. If you are pregnant or have joint or bone problems, check with your doctor first.",
        "Salta cualquier movimiento que duela. Si estás embarazada o tienes problemas de articulaciones o huesos, consulta antes a tu médico.")
    val QUICK_STRENGTH = Line("Quick strength", "Fuerza rápida")
    val QUICK_STRENGTH_SUM = Line("About 7 minutes. No equipment, low impact.", "Unos 7 minutos. Sin equipo, de bajo impacto.")
    val EASY_STRETCH = Line("Easy stretch", "Estiramiento suave")
    val EASY_STRETCH_SUM = Line("About 4 minutes. Slow and gentle.", "Unos 4 minutos. Lento y suave.")
    val REST = Line("Rest", "Descanso")
    val REST_CUE = Line("Breathe. Shake it out. Next one's coming.", "Respira. Sacúdete. Ya viene el siguiente.")
    val MARCH = Line("March in place", "Marcha en el sitio")
    val MARCH_CUE = Line("Drive your knees up and swing your arms. Warm, not winded.", "Sube las rodillas y balancea los brazos. Entra en calor sin quedarte sin aire.")
    val SQUATS = Line("Squats", "Sentadillas")
    val SQUATS_CUE = Line("Sit back like into a chair, chest tall, easy pace.", "Siéntate hacia atrás como en una silla, pecho arriba, a ritmo suave.")
    val PUSHUPS = Line("Push-ups", "Flexiones")
    val PUSHUPS_CUE = Line("Knees down is perfectly fine. Keep one straight line from head to knees.", "Con las rodillas apoyadas está perfecto. Mantén una línea recta de la cabeza a las rodillas.")
    val BRIDGE = Line("Glute bridge", "Puente de glúteos")
    val BRIDGE_CUE = Line("Lie back, feet flat, lift your hips and squeeze. Lower slowly.", "Acuéstate, pies apoyados, sube la cadera y aprieta. Baja despacio.")
    val PLANK = Line("Plank", "Plancha")
    val PLANK_CUE = Line("Forearms down, one straight line. Knees down if you need to.", "Antebrazos apoyados, una línea recta. Apoya las rodillas si lo necesitas.")
    val FOLD = Line("Forward fold", "Flexión hacia delante")
    val FOLD_CUE = Line("Soft knees. Let your head hang heavy.", "Rodillas suaves. Deja que la cabeza cuelgue.")
    val SLOW_WALK = Line("Slow walk in place", "Caminata lenta en el sitio")
    val SLOW_WALK_CUE = Line("Let your breathing settle.", "Deja que tu respiración se calme.")
    val STRETCH_LEFT = Line("Stretch, left", "Estiramiento, izquierda")
    val STRETCH_LEFT_CUE = Line("Lunge, left hand down, right arm reaches to the sky. Open through your chest.", "Zancada, mano izquierda abajo, el brazo derecho hacia el cielo. Abre el pecho.")
    val STRETCH_RIGHT = Line("Stretch, right", "Estiramiento, derecha")
    val STRETCH_RIGHT_CUE = Line("Switch sides.", "Cambia de lado.")
    val BREATHS = Line("Three deep breaths", "Tres respiraciones profundas")
    private val BREATHS_CUE_FAITH = Line("In through the nose, long slow exhale. Thank God for this body.", "Inhala por la nariz y exhala largo y lento. Da gracias a Dios por este cuerpo.")
    private val BREATHS_CUE = Line("In through the nose, long slow exhale. Notice how your body feels.", "Inhala por la nariz y exhala largo y lento. Nota cómo se siente tu cuerpo.")
    fun breathsCue(faith: Boolean) = if (faith) BREATHS_CUE_FAITH else BREATHS_CUE
    val WELL_DONE = Line("Well done 🙌", "Bien hecho 🙌")
    val GO = Line("Go", "Seguir")
    val PAUSE = Line("Pause", "Pausa")
    val SKIP = Line("Skip", "Saltar")

    /** Every line both screens can show with faith off, for the neutral-words test. */
    fun neutralLines(): List<Line> = listOf(
        BREATHE, WORKOUT, DONE, BREATHE_INTRO, CALMING, BOX, SLEEP_478, PACED, SHOW_HEART, BREATHE_IN, HOLD, BREATHE_OUT,
        GET_READY, FINISHED, WORKOUT_INTRO, WORKOUT_CAUTION, QUICK_STRENGTH, QUICK_STRENGTH_SUM, EASY_STRETCH, EASY_STRETCH_SUM,
        REST, REST_CUE, MARCH, MARCH_CUE, SQUATS, SQUATS_CUE, PUSHUPS, PUSHUPS_CUE, BRIDGE, BRIDGE_CUE, PLANK, PLANK_CUE, FOLD,
        FOLD_CUE, SLOW_WALK, SLOW_WALK_CUE, STRETCH_LEFT, STRETCH_LEFT_CUE, STRETCH_RIGHT, STRETCH_RIGHT_CUE, BREATHS,
        breathsCue(false), WELL_DONE, GO, PAUSE, SKIP,
    )
}
