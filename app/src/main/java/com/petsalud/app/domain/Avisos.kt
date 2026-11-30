package com.petsalud.app.domain

import java.time.LocalDate

enum class TipoAviso { PENDIENTE, PROXIMA }

/** Un recordatorio listo para mostrarse (HU-08 por fecha y HU-10 porque le falta una vacuna). */
data class Aviso(
    val mascotaId: String,
    val mascotaNombre: String,
    val vacunaId: String,
    val vacunaNombre: String,
    val tipo: TipoAviso,
    val fechaObjetivo: LocalDate,
) {
    /** Identifica el aviso para no repetirlo: cambia si cambia la fecha o el tipo. */
    val clave: String get() = "$mascotaId|$vacunaId|$fechaObjetivo|${tipo.name}"

    val titulo: String
        get() = if (tipo == TipoAviso.PENDIENTE) "$mascotaNombre: vacuna pendiente" else "$mascotaNombre: vacuna próxima"

    val texto: String
        get() = "$vacunaNombre · " + if (tipo == TipoAviso.PENDIENTE) {
            "ya toca desde el ${MotorVacunas.formatoFecha(fechaObjetivo)}"
        } else {
            "toca el ${MotorVacunas.formatoFecha(fechaObjetivo)}"
        }
}

object CalculadoraAvisos {
    /**
     * Avisos vigentes hoy: solo vacunas esenciales pendientes o próximas. Solo de las mascotas que no están
     * eliminadas y tienen los recordatorios activos (HU-08).
     */
    fun calcular(
        mascotas: List<Mascota>,
        aplicaciones: List<VacunaAplicada>,
        hoy: LocalDate,
        diasAnticipacion: Int,
    ): List<Aviso> = mascotas.filter { it.recordatorios && !it.eliminada }.flatMap { m ->
        MotorVacunas.estados(m, aplicaciones, hoy, diasAnticipacion)
            .filter { it.vacuna.categoria == CategoriaVacuna.ESENCIAL && it.fechaObjetivo != null }
            .mapNotNull { e ->
                val tipo = when (e.estado) {
                    Estado.PENDIENTE -> TipoAviso.PENDIENTE
                    Estado.PROXIMA -> TipoAviso.PROXIMA
                    else -> return@mapNotNull null
                }
                Aviso(m.id, m.nombre, e.vacuna.id, e.vacuna.nombre, tipo, e.fechaObjetivo!!)
            }
    }.sortedWith(compareBy({ it.fechaObjetivo }, { it.mascotaNombre }))

    /** Los que todavía no se han mostrado: nunca se envía dos veces el mismo aviso sin cambios. */
    fun nuevos(avisos: List<Aviso>, yaEnviados: Set<String>): List<Aviso> = avisos.filter { it.clave !in yaEnviados }

    /**
     * Registro de avisos ya enviados después de una pasada: se conservan solo los que siguen
     * vigentes (así no crece sin límite) y se suman los que se acaban de enviar.
     */
    fun registroActualizado(avisos: List<Aviso>, yaEnviados: Set<String>, enviadosAhora: Set<String>): Set<String> {
        val vigentes = avisos.map { it.clave }.toSet()
        return yaEnviados.filter { it in vigentes }.toSet() + enviadosAhora
    }
}
