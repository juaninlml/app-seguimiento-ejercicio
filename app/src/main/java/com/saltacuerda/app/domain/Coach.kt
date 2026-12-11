package com.saltacuerda.app.domain

/** Estilo de la voz que guía el entrenamiento. */
enum class VoiceStyle(val label: String, val description: String) {
    JAPANESE_ENGLISH("日本語 + English", "Ánimos en japonés e indicaciones en inglés británico"),
    SPANISH("Español", "Todo en español"),
}

/** Idiomas que usa la voz (etiquetas BCP-47). */
object Lang {
    const val JA = "ja-JP"
    const val EN_GB = "en-GB"
    const val ES = "es-MX"
}

/** Una frase con el idioma en que debe decirse. */
data class Line(val lang: String, val text: String)

private fun ja(text: String) = Line(Lang.JA, text)
private fun en(text: String) = Line(Lang.EN_GB, text)
private fun es(text: String) = Line(Lang.ES, text)

private val jaNumbers = listOf("ゼロ", "いち", "に", "さん")

fun Cue.lines(style: VoiceStyle, kcalSoFar: Int): List<Line> = when (style) {
    VoiceStyle.SPANISH -> listOf(es(speech(kcalSoFar)))
    VoiceStyle.JAPANESE_ENGLISH -> when (this) {
        is Cue.Prepare -> listOf(ja("準備はいい？"), en("Get ready. We start in ${WorkoutPlan.PREP_SEC} seconds."))
        is Cue.Countdown -> listOf(ja(jaNumbers.getOrElse(n) { "$n" }))
        is Cue.BlockStart -> if (block == 1) {
            listOf(ja("いくよ！"), en("Off you go! Block one of $totalBlocks."))
        } else {
            listOf(ja("がんばって！"), en("Back to it. Block $block of $totalBlocks."))
        }
        is Cue.OneMinuteLeft -> listOf(ja("あと少し！"), en("One minute until your rest."))
        is Cue.RestStart -> listOf(ja("休憩！"), en("Rest for ${restText(restSec)}. Breathe deeply."))
        is Cue.TenSecondsLeft -> listOf(ja("準備して！"), en("Ten seconds."))
        is Cue.Finished -> listOf(
            ja("お疲れ様でした！"),
            en("Workout complete. You burned about $kcalSoFar calories. Brilliant work!"),
        )
    }
}

private fun restText(sec: Int): String = when {
    sec % 60 == 0 && sec >= 120 -> "${sec / 60} minutes"
    sec == 60 -> "one minute"
    else -> "$sec seconds"
}

fun pauseLines(style: VoiceStyle): List<Line> = when (style) {
    VoiceStyle.SPANISH -> listOf(es("Pausa."))
    VoiceStyle.JAPANESE_ENGLISH -> listOf(ja("ちょっと待って"), en("Paused."))
}

fun resumeLines(style: VoiceStyle): List<Line> = when (style) {
    VoiceStyle.SPANISH -> listOf(es("Continuamos."))
    VoiceStyle.JAPANESE_ENGLISH -> listOf(ja("再開！"), en("Right, let's carry on."))
}

fun stoppedLines(style: VoiceStyle, kcal: Int): List<Line> = when (style) {
    VoiceStyle.SPANISH -> listOf(es("Entrenamiento terminado. Quemaste $kcal calorías."))
    VoiceStyle.JAPANESE_ENGLISH -> listOf(ja("お疲れ様！"), en("Workout finished. About $kcal calories burned. Well done."))
}
