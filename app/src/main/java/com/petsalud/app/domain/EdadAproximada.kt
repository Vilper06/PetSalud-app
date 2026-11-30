package com.petsalud.app.domain

import java.time.LocalDate
import java.time.Period

// Lógica pura (sin Android). HU-01: "Edad aproximada" se captura en años y meses y se convierte en una
// fecha de nacimiento aproximada (nacimientoAproximado = true). No hay campo nuevo en la base de datos.

const val ANIOS_EDAD_MAX = 30
const val MESES_EDAD_MAX = 11

/** Edad capturada en el formulario: años y meses cumplidos. */
data class EdadCapturada(val anios: Int, val meses: Int)

/**
 * Convierte los dos campos de texto del formulario. Un campo vacío cuenta como 0.
 * Devuelve null si algún campo no es un entero o está fuera de rango (años 0..30, meses 0..11).
 */
fun parsearEdad(aniosTexto: String, mesesTexto: String): EdadCapturada? {
    val anios = if (aniosTexto.isBlank()) 0 else aniosTexto.trim().toIntOrNull() ?: return null
    val meses = if (mesesTexto.isBlank()) 0 else mesesTexto.trim().toIntOrNull() ?: return null
    if (anios !in 0..ANIOS_EDAD_MAX || meses !in 0..MESES_EDAD_MAX) return null
    return EdadCapturada(anios, meses)
}

/** Mensaje para el formulario, o null si la edad es válida (al menos 1 mes). */
fun mensajeErrorEdad(aniosTexto: String, mesesTexto: String): String? {
    val edad = parsearEdad(aniosTexto, mesesTexto)
        ?: return "Escribe años de 0 a $ANIOS_EDAD_MAX y meses de 0 a $MESES_EDAD_MAX"
    return if (edad.anios == 0 && edad.meses == 0) "Escribe una edad de al menos 1 mes" else null
}

/** Fecha de nacimiento aproximada: la fecha en que la mascota cumplió [anios] años y [meses] meses a [hoy]. */
fun fechaDesdeEdad(anios: Int, meses: Int, hoy: LocalDate): LocalDate =
    hoy.minusYears(anios.toLong()).minusMonths(meses.toLong())

/** Años y meses cumplidos a [hoy], para precargar el formulario al editar una edad aproximada. */
fun edadDe(nacimiento: LocalDate, hoy: LocalDate): EdadCapturada {
    val periodo = Period.between(nacimiento, hoy)
    return EdadCapturada(maxOf(0, periodo.years), maxOf(0, periodo.months))
}
