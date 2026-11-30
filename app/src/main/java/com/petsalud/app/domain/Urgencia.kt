package com.petsalud.app.domain

import java.time.LocalDate

// Lógica pura (sin Android). Orden de Mis mascotas: vencida > pendiente > requiere revisión > próxima > al día.

/** Qué tan urgente es algo de la cartilla. [orden] menor = más urgente. */
enum class Urgencia(val orden: Int) {
    /** Ya toca y la fecha pasó: "Vencida hace N días". */
    VENCIDA(0),
    /** Toca hoy. */
    PENDIENTE(1),
    /** Sin historial suficiente: hay que consultar al veterinario. */
    REQUIERE_REVISION(2),
    /** Toca dentro de los próximos días. */
    PROXIMA(3),
    /** Nada pendiente según los registros. */
    AL_DIA(4),
}

/** Urgencia de un evento de la agenda en la fecha [hoy]. */
fun urgenciaDe(evento: EventoAgenda, hoy: LocalDate): Urgencia = when (evento.estado) {
    Estado.PENDIENTE ->
        if (evento.fecha != null && evento.fecha.isBefore(hoy)) Urgencia.VENCIDA else Urgencia.PENDIENTE
    Estado.REQUIERE_REVISION -> Urgencia.REQUIERE_REVISION
    Estado.PROXIMA -> Urgencia.PROXIMA
    Estado.APLICADA, Estado.NO_APLICA -> Urgencia.AL_DIA
}

/**
 * Estado de una mascota para su fila de Mis mascotas.
 * [linea] es el texto corto en español (sin ícono; la pantalla pone el ícono según la urgencia).
 * [evento] es el seguimiento que la origina, o null si está al día.
 */
data class ResumenMascota(
    val mascota: Mascota,
    val urgencia: Urgencia,
    val linea: String,
    val evento: EventoAgenda?,
)

/** Un resumen por mascota, de la más urgente a la menos urgente; a igualdad de urgencia, por nombre. */
fun resumenesMascotas(
    mascotas: List<Mascota>,
    aplicaciones: List<VacunaAplicada>,
    hoy: LocalDate,
): List<ResumenMascota> {
    // La agenda ya viene ordenada por urgencia: el primer evento de cada mascota es el que se muestra.
    val eventos = agenda(mascotas, aplicaciones, hoy)
    return mascotas
        .map { mascota ->
            val propio = eventos.firstOrNull { it.mascotaId == mascota.id }
            when {
                propio == null -> ResumenMascota(mascota, Urgencia.AL_DIA, "Al día · según registros", null)
                propio.estado == Estado.REQUIERE_REVISION ->
                    ResumenMascota(mascota, Urgencia.REQUIERE_REVISION, "Sin registro · requiere revisión", propio)
                else ->
                    ResumenMascota(mascota, urgenciaDe(propio, hoy), "${propio.vacunaNombre} · ${propio.detalle}", propio)
            }
        }
        .sortedWith(compareBy({ it.urgencia.orden }, { it.mascota.nombre.lowercase() }))
}

/**
 * La mascota, vacuna y fecha más urgentes (widget "Próxima vacuna"): el primer evento de la agenda,
 * que ya viene ordenado por urgencia y fecha. Null si no hay nada pendiente.
 */
fun proximaVacuna(
    mascotas: List<Mascota>,
    aplicaciones: List<VacunaAplicada>,
    hoy: LocalDate,
): EventoAgenda? = agenda(mascotas, aplicaciones, hoy).firstOrNull()
