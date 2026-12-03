package it.scadenzario.ui.screens

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val ITALIANO: Locale = Locale.ITALIAN
private val FORMATO_BREVE = DateTimeFormatter.ofPattern("EEE d MMM", ITALIANO)

fun euro(centesimi: Long): String = String.format(ITALIANO, "%,.2f €", centesimi / 100.0)

fun dataLeggibile(data: LocalDate, oggi: LocalDate = LocalDate.now()): String {
    val giorni = ChronoUnit.DAYS.between(oggi, data)
    val relativo = when {
        giorni < -1 -> "scaduta da ${-giorni} giorni"
        giorni == -1L -> "scaduta ieri"
        giorni == 0L -> "oggi"
        giorni == 1L -> "domani"
        giorni < 30 -> "tra $giorni giorni"
        else -> null
    }
    val assoluto = data.format(FORMATO_BREVE)
    return if (relativo != null) "$assoluto · $relativo" else assoluto
}
