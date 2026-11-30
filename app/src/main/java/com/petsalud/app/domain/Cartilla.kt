package com.petsalud.app.domain

import java.time.LocalDate

/** Lo que el formulario de "Registrar vacuna aplicada" tiene capturado (HU-04). */
data class DatosAplicacion(
    val vacunaId: String? = null,
    val fecha: LocalDate? = null,
    val dosisTexto: String = "",
    val lote: String = "",
    val clinica: String = "",
    val observaciones: String = "",
)

data class ErroresAplicacion(
    val vacuna: String? = null,
    val fecha: String? = null,
    val dosis: String? = null,
    /** Reglas de entrada (Entrada) para lote, clínica y observaciones. */
    val lote: String? = null,
    val clinica: String? = null,
    val observaciones: String? = null,
) {
    val hayErrores: Boolean
        get() = listOf(vacuna, fecha, dosis, lote, clinica, observaciones).any { it != null }
}

/**
 * Reglas del PDF (HU-04): se elige una vacuna del catálogo de la especie, la fecha no puede ser
 * futura ni anterior al nacimiento, y registrar una dosis nunca reemplaza otra existente.
 */
fun validarAplicacion(
    datos: DatosAplicacion,
    mascota: Mascota,
    existentes: List<VacunaAplicada>,
    hoy: LocalDate,
): ErroresAplicacion {
    val vacuna = datos.vacunaId?.let { Catalogo.porId(it) }
    return ErroresAplicacion(
        vacuna = when {
            datos.vacunaId == null -> "Elige la vacuna"
            vacuna == null || vacuna.especie != mascota.especie -> "Esa vacuna no corresponde a ${mascota.especie.etiqueta.lowercase()}s"
            else -> null
        },
        fecha = when {
            datos.fecha == null -> "Elige la fecha de aplicación"
            datos.fecha.isAfter(hoy) -> "La fecha no puede ser futura"
            datos.fecha.isBefore(mascota.nacimiento) -> "La fecha no puede ser anterior al nacimiento"
            existentes.any { it.mascotaId == mascota.id && it.vacunaId == datos.vacunaId && it.fecha == datos.fecha } ->
                "Ya registraste esta vacuna en ese día"
            else -> null
        },
        dosis = datos.dosisTexto.trim().let { t ->
            if (t.isEmpty()) null else if (t.toIntOrNull()?.let { it in 1..20 } == true) null else "Escribe un número de dosis entre 1 y 20"
        },
        lote = Entrada.error(TipoCampo.LOTE, datos.lote),
        clinica = Entrada.error(TipoCampo.LUGAR, datos.clinica),
        observaciones = Entrada.error(TipoCampo.NOTAS, datos.observaciones),
    )
}

/** Texto plano para compartir la cartilla (mensajería, correo...). Es el nivel más sencillo de compartir. */
fun textoCartilla(
    mascota: Mascota,
    aplicaciones: List<VacunaAplicada>,
    estados: List<EstadoVacuna>,
    hoy: LocalDate,
): String = buildString {
    appendLine("Cartilla de vacunación – ${mascota.nombre}")
    appendLine("${mascota.especie.etiqueta} · ${mascota.sexo.etiqueta} · ${edadTexto(mascota.nacimiento, hoy, mascota.nacimientoAproximado)}")
    appendLine("Nacimiento: ${MotorVacunas.formatoFecha(mascota.nacimiento)}${if (mascota.nacimientoAproximado) " (aproximado)" else ""}")
    appendLine()
    appendLine("Vacunas aplicadas:")
    val propias = aplicaciones.filter { it.mascotaId == mascota.id }.sortedBy { it.fecha }
    if (propias.isEmpty()) {
        appendLine("• Sin registros")
    } else {
        propias.forEach { a ->
            val nombre = Catalogo.porId(a.vacunaId)?.nombre ?: a.vacunaId
            val extra = listOfNotNull(
                a.dosis?.let { "dosis $it" },
                a.lote?.takeIf { it.isNotBlank() }?.let { "lote $it" },
                a.clinica?.takeIf { it.isNotBlank() },
            ).joinToString(", ")
            appendLine("• $nombre – ${MotorVacunas.formatoFecha(a.fecha)}${if (extra.isNotEmpty()) " ($extra)" else ""}")
        }
    }
    val porHacer = estados.filter { it.vacuna.categoria == CategoriaVacuna.ESENCIAL && it.estado != Estado.APLICADA && it.estado != Estado.NO_APLICA }
    if (porHacer.isNotEmpty()) {
        appendLine()
        appendLine("Por revisar:")
        porHacer.forEach { appendLine("• ${it.vacuna.nombre}: ${it.mensaje}") }
    }
    appendLine()
    append(Catalogo.ADVERTENCIA)
}
