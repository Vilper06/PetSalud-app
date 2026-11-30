package com.petsalud.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Un seguimiento de una mascota para Calendario, Inicio, Notificaciones y el widget.
 * [esRefuerzoAlDia] es true solo para el próximo refuerzo de una vacuna que hoy está al día:
 * solo lo genera [agendaCalendario], para que el Calendario muestre esa fecha futura.
 */
data class EventoAgenda(
    val mascotaId: String,
    val mascotaNombre: String,
    val especie: Especie,
    val vacunaNombre: String,
    /** Fecha objetivo del motor; null = "Consulta con tu veterinario". */
    val fecha: LocalDate?,
    val estado: Estado,
    /** Mensaje corto ya en español (p. ej. "Vencida hace 12 días", "En 10 días"). */
    val detalle: String,
    val esRefuerzoAlDia: Boolean = false,
)

/**
 * Eventos urgentes de todas las mascotas (Inicio, Notificaciones y widget), ordenados por urgencia y
 * fecha. Sin APLICADA ni NO_APLICA. Usa el motor de vacunas: nunca inventa fechas (sin historial, el
 * evento no tiene fecha).
 */
fun agenda(
    mascotas: List<Mascota>,
    aplicaciones: List<VacunaAplicada>,
    hoy: LocalDate,
): List<EventoAgenda> = eventosOrdenados(mascotas, aplicaciones, hoy, conRefuerzos = false)

/**
 * Eventos para el Calendario: lo mismo que [agenda], más el próximo refuerzo de cada vacuna al día
 * ("Próximo refuerzo", con [EventoAgenda.esRefuerzoAlDia] en true). Así una vacuna aplicada hoy con
 * refuerzo el año que viene aparece en su fecha. Las vacunas sin fecha de refuerzo no generan evento.
 */
fun agendaCalendario(
    mascotas: List<Mascota>,
    aplicaciones: List<VacunaAplicada>,
    hoy: LocalDate,
): List<EventoAgenda> = eventosOrdenados(mascotas, aplicaciones, hoy, conRefuerzos = true)

/** Eventos con fecha dentro de [mes], por fecha. Los que no tienen fecha no entran. */
fun eventosDeMes(eventos: List<EventoAgenda>, mes: YearMonth): List<EventoAgenda> = eventos
    .filter { e -> e.fecha != null && YearMonth.from(e.fecha) == mes }
    .sortedBy { it.fecha }

/** Eventos con fecha anterior al primer día de [mes]: se muestran como "Antes de <mes>". */
fun eventosAntesDe(eventos: List<EventoAgenda>, mes: YearMonth): List<EventoAgenda> = eventos
    .filter { e -> e.fecha != null && e.fecha.isBefore(mes.atDay(1)) }
    .sortedBy { it.fecha }

/** Eventos sin fecha: "Consulta con tu veterinario". */
fun eventosSinFecha(eventos: List<EventoAgenda>): List<EventoAgenda> = eventos.filter { it.fecha == null }

/** Visible en el paquete para probar con un catálogo a medida; la app usa el catálogo de la especie. */
internal fun eventosOrdenados(
    mascotas: List<Mascota>,
    aplicaciones: List<VacunaAplicada>,
    hoy: LocalDate,
    conRefuerzos: Boolean,
    catalogo: (Mascota) -> List<VacunaCatalogo> = { Catalogo.porEspecie(it.especie) },
): List<EventoAgenda> = mascotas
    .flatMap { mascota ->
        MotorVacunas.estados(mascota, aplicaciones, hoy, catalogo = catalogo(mascota))
            .mapNotNull { it.aEvento(mascota, hoy, conRefuerzos) }
    }
    .sortedWith(
        compareBy<EventoAgenda>(
            { urgenciaDe(it, hoy).orden },
            { it.fecha ?: LocalDate.MAX },
            { it.mascotaNombre },
        ),
    )

private fun EstadoVacuna.aEvento(mascota: Mascota, hoy: LocalDate, conRefuerzos: Boolean): EventoAgenda? {
    val detalle = when (estado) {
        Estado.PENDIENTE ->
            if (diasDeAtraso > 0) "Vencida hace ${dias(diasDeAtraso)}" else "Toca hoy"
        Estado.PROXIMA -> {
            val objetivo = fechaObjetivo ?: return null
            val faltan = ChronoUnit.DAYS.between(hoy, objetivo).toInt()
            if (faltan <= 0) "Toca hoy" else "En ${dias(faltan)}"
        }
        Estado.REQUIERE_REVISION -> "Consulta con tu veterinario"
        Estado.APLICADA -> {
            if (!conRefuerzos || fechaObjetivo == null) return null
            "Próximo refuerzo"
        }
        Estado.NO_APLICA -> return null
    }
    return EventoAgenda(
        mascotaId = mascota.id,
        mascotaNombre = mascota.nombre,
        especie = mascota.especie,
        vacunaNombre = vacuna.nombre,
        fecha = if (estado == Estado.REQUIERE_REVISION) null else fechaObjetivo,
        estado = estado,
        detalle = detalle,
        esRefuerzoAlDia = estado == Estado.APLICADA,
    )
}

private fun dias(n: Int): String = if (n == 1) "1 día" else "$n días"
