package com.petsalud.app.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Lógica pura (sin Android) de los recordatorios: hora de los avisos diarios y recordatorios de cita.

/** Hora por defecto de los avisos diarios de vacunas: 9:00. */
val HORA_AVISOS_POR_DEFECTO: LocalTime = LocalTime.of(9, 0)

/** Minutos antes de la cita en que se avisa. */
const val ANTICIPACION_CITA_MINUTOS = 60L

/**
 * Milisegundos hasta la próxima vez que son las [hora]: hoy si todavía no llega, si no mañana.
 * Justo a la hora exacta cuenta como ya pasada (el siguiente aviso es mañana).
 */
fun retrasoHastaHora(ahora: LocalDateTime, hora: LocalTime): Long {
    var proxima = ahora.toLocalDate().atTime(hora)
    if (!proxima.isAfter(ahora)) proxima = proxima.plusDays(1)
    return Duration.between(ahora, proxima).toMillis()
}

/**
 * Milisegundos hasta el aviso de una cita, o null si ya no se puede avisar (la cita ya pasó).
 * Si el aviso ya debía salir (faltan menos minutos que la anticipación), devuelve 0: se avisa enseguida.
 */
fun retrasoAvisoCita(
    cuando: LocalDateTime,
    ahora: LocalDateTime,
    anticipacionMinutos: Long = ANTICIPACION_CITA_MINUTOS,
): Long? {
    if (!cuando.isAfter(ahora)) return null
    val ms = Duration.between(ahora, cuando.minusMinutes(anticipacionMinutos)).toMillis()
    return if (ms <= 0) 0L else ms
}

/** Frase de la notificación: "Hoy a las 10:30", "Mañana a las 9:00" o "el 3 de diciembre a las 10:30". */
fun textoCuando(cuando: LocalDateTime, hoy: LocalDate): String {
    val hora = cuando.format(DateTimeFormatter.ofPattern("HH:mm"))
    val dia = when (cuando.toLocalDate()) {
        hoy -> "Hoy"
        hoy.plusDays(1) -> "Mañana"
        else -> "el ${cuando.format(DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-MX")))}"
    }
    return "$dia a las $hora"
}

/** Clave estable de una cita: sirve de nombre del trabajo para poder cancelarla y de id de la notificación. */
fun claveCita(mascotaId: String?, cuando: LocalDateTime, motivo: String): String =
    "cita|${mascotaId ?: "-"}|$cuando|${motivo.trim()}"
