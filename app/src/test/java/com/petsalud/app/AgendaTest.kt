package com.petsalud.app

import com.petsalud.app.domain.CategoriaVacuna
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.Urgencia
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.VacunaCatalogo
import com.petsalud.app.domain.agenda
import com.petsalud.app.domain.agendaCalendario
import com.petsalud.app.domain.eventosAntesDe
import com.petsalud.app.domain.eventosDeMes
import com.petsalud.app.domain.eventosOrdenados
import com.petsalud.app.domain.eventosSinFecha
import com.petsalud.app.domain.resumenesMascotas
import com.petsalud.app.domain.urgenciaDe
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaTest {
    private val hoy = LocalDate.of(2026, 11, 28)
    // Perro adulto (más de 26 semanas): sigue el refuerzo periódico desde su última dosis.
    private val nacimiento = LocalDate.of(2024, 10, 1)

    private fun perro(id: String, nombre: String) = Mascota(id, nombre, Especie.PERRO, Sexo.HEMBRA, nacimiento, false)

    private fun dosis(mascotaId: String, vacunaId: String, fecha: LocalDate) =
        VacunaAplicada("$mascotaId-$vacunaId-$fecha", mascotaId, vacunaId, fecha)

    @Test fun sinMascotasNoHayEventos() {
        assertTrue(agenda(emptyList(), emptyList(), hoy).isEmpty())
    }

    @Test fun sinRegistrosUnAdultoNecesitaRevisarLasEsencialesSinFecha() {
        val eventos = agenda(listOf(perro("a", "Ana")), emptyList(), hoy)
        // Múltiple y rabia son esenciales; leptospirosis y bordetella no son de rutina: no generan evento.
        assertEquals(2, eventos.size)
        eventos.forEach {
            assertEquals(Estado.REQUIERE_REVISION, it.estado)
            assertNull(it.fecha)
            assertEquals("Consulta con tu veterinario", it.detalle)
        }
    }

    @Test fun unaDosisVencidaDiceCuantosDiasYVaPrimero() {
        // Rabia con refuerzo anual: la dosis del 16 nov 2025 vence el 16 nov 2026 → 12 días de atraso.
        val eventos = agenda(
            listOf(perro("a", "Ana")),
            listOf(dosis("a", "perro_rabia", LocalDate.of(2025, 11, 16))),
            hoy,
        )
        val primero = eventos.first()
        assertEquals(Estado.PENDIENTE, primero.estado)
        assertEquals(LocalDate.of(2026, 11, 16), primero.fecha)
        assertEquals("Vencida hace 12 días", primero.detalle)
        assertEquals(Urgencia.VENCIDA, urgenciaDe(primero, hoy))
    }

    @Test fun unDiaDeAtrasoEnSingular() {
        val eventos = agenda(
            listOf(perro("a", "Ana")),
            listOf(dosis("a", "perro_rabia", LocalDate.of(2025, 11, 27))),
            hoy,
        )
        assertEquals("Vencida hace 1 día", eventos.first { it.estado == Estado.PENDIENTE }.detalle)
    }

    @Test fun laProximaDiceEnCuantosDias() {
        // Rabia: dosis el 1 dic 2025 → próxima el 1 dic 2026, a 3 días de hoy.
        val eventos = agenda(
            listOf(perro("c", "Cata")),
            listOf(
                dosis("c", "perro_rabia", LocalDate.of(2025, 12, 1)),
                dosis("c", "perro_multiple", LocalDate.of(2026, 11, 1)),
            ),
            hoy,
        )
        val proxima = eventos.single()
        assertEquals(Estado.PROXIMA, proxima.estado)
        assertEquals(LocalDate.of(2026, 12, 1), proxima.fecha)
        assertEquals("En 3 días", proxima.detalle)
        assertEquals(Urgencia.PROXIMA, urgenciaDe(proxima, hoy))
    }

    @Test fun unaMascotaAlDiaNoTieneEventos() {
        // Múltiple dosis el 1 nov 2026 (siguiente en 2027) y rabia dosis el 1 jun 2026 (siguiente en 2027).
        val mascotas = listOf(perro("d", "Dani"))
        val aplicaciones = listOf(
            dosis("d", "perro_multiple", LocalDate.of(2026, 11, 1)),
            dosis("d", "perro_rabia", LocalDate.of(2026, 6, 1)),
        )
        assertTrue(agenda(mascotas, aplicaciones, hoy).isEmpty())
        val resumen = resumenesMascotas(mascotas, aplicaciones, hoy).single()
        assertEquals(Urgencia.AL_DIA, resumen.urgencia)
        assertNull(resumen.evento)
        assertEquals("Al día · según registros", resumen.linea)
    }

    @Test fun elOrdenPorUrgenciaVaDeVencidaAAlDia() {
        // Ana: vencida (rabia). Beto y Cata: sin historial (requiere revisión; Cata además tiene próxima).
        // Dani: solo próxima. Desempate por nombre dentro de la misma urgencia.
        val mascotas = listOf(
            perro("dani", "Dani"),
            perro("beto", "Beto"),
            perro("cata", "Cata"),
            perro("ana", "Ana"),
        )
        val aplicaciones = listOf(
            dosis("ana", "perro_rabia", LocalDate.of(2025, 11, 16)),
            dosis("cata", "perro_rabia", LocalDate.of(2025, 12, 1)),
            dosis("dani", "perro_rabia", LocalDate.of(2025, 12, 1)),
            dosis("dani", "perro_multiple", LocalDate.of(2026, 11, 1)),
        )
        val resumenes = resumenesMascotas(mascotas, aplicaciones, hoy)
        assertEquals(listOf("Ana", "Beto", "Cata", "Dani"), resumenes.map { it.mascota.nombre })
        assertEquals(
            listOf(Urgencia.VENCIDA, Urgencia.REQUIERE_REVISION, Urgencia.REQUIERE_REVISION, Urgencia.PROXIMA),
            resumenes.map { it.urgencia },
        )
        // La agenda también va por urgencia: la vencida primero.
        assertEquals(Urgencia.VENCIDA, urgenciaDe(agenda(mascotas, aplicaciones, hoy).first(), hoy))
    }

    @Test fun laLineaDeLaMascotaNombraLaVacunaYSuDetalle() {
        val resumen = resumenesMascotas(
            listOf(perro("a", "Ana")),
            listOf(dosis("a", "perro_rabia", LocalDate.of(2025, 11, 16))),
            hoy,
        ).single()
        assertTrue(resumen.linea.endsWith("· Vencida hace 12 días"))
    }

    @Test fun urgenciaPendienteDeHoyNoEsVencida() {
        val evento = EventoAgenda("a", "Ana", Especie.PERRO, "Rabia", hoy, Estado.PENDIENTE, "Toca hoy")
        assertEquals(Urgencia.PENDIENTE, urgenciaDe(evento, hoy))
    }

    @Test fun separaVencidasDelMesActualYSinFecha() {
        val mascotas = listOf(perro("ana", "Ana"), perro("cata", "Cata"))
        val aplicaciones = listOf(
            dosis("ana", "perro_rabia", LocalDate.of(2025, 11, 16)), // vence 16 nov 2026
            dosis("cata", "perro_rabia", LocalDate.of(2025, 12, 1)), // próxima 1 dic 2026
        )
        val eventos = agenda(mascotas, aplicaciones, hoy)
        val diciembre = YearMonth.of(2026, 12)

        val antes = eventosAntesDe(eventos, diciembre)
        assertEquals(listOf("Ana"), antes.map { it.mascotaNombre })
        assertEquals(listOf("Cata"), eventosDeMes(eventos, diciembre).map { it.mascotaNombre })
        // Múltiple sin historial no tiene fecha: va a "sin fecha", no a ningún mes.
        assertTrue(eventosSinFecha(eventos).isNotEmpty())
        assertTrue(eventosSinFecha(eventos).all { it.fecha == null })
    }

    @Test fun elCalendarioNoMuestraEventosDeOtroMes() {
        val eventos = agenda(
            listOf(perro("cata", "Cata")),
            listOf(dosis("cata", "perro_rabia", LocalDate.of(2025, 12, 1))),
            hoy,
        )
        assertTrue(eventosDeMes(eventos, YearMonth.of(2027, 1)).isEmpty())
    }

    @Test fun aplicadaEl29Nov2026DaElRefuerzoEl29Nov2027EnElCalendario() {
        val hoy29 = LocalDate.of(2026, 11, 29)
        val mascotas = listOf(perro("a", "Ana"))
        val aplicaciones = listOf(dosis("a", "perro_rabia", hoy29))

        val calendario = agendaCalendario(mascotas, aplicaciones, hoy29)
        val refuerzo = eventosDeMes(calendario, YearMonth.of(2027, 11)).single { it.vacunaNombre == "Antirrábica" }
        assertEquals(LocalDate.of(2027, 11, 29), refuerzo.fecha)
        assertEquals(Estado.APLICADA, refuerzo.estado)
        assertEquals("Próximo refuerzo", refuerzo.detalle)
        assertTrue(refuerzo.esRefuerzoAlDia)
        assertEquals(Urgencia.AL_DIA, urgenciaDe(refuerzo, hoy29))
    }

    @Test fun elRefuerzoAlDiaNoSaleEnLaAgendaUrgente() {
        val hoy29 = LocalDate.of(2026, 11, 29)
        val mascotas = listOf(perro("a", "Ana"))
        val aplicaciones = listOf(dosis("a", "perro_rabia", hoy29))

        assertTrue(agenda(mascotas, aplicaciones, hoy29).none { it.vacunaNombre == "Antirrábica" })
        assertTrue(eventosDeMes(agenda(mascotas, aplicaciones, hoy29), YearMonth.of(2027, 11)).isEmpty())
    }

    @Test fun unRefuerzoSinFechaNoGeneraEventoEnElCalendario() {
        // Vacuna con serie inicial y sin refuerzo periódico: al completarla, no hay próxima fecha.
        val soloSerie = VacunaCatalogo(
            id = "prueba_serie",
            nombre = "Serie de prueba",
            protegeContra = "Prueba",
            especie = Especie.PERRO,
            categoria = CategoriaVacuna.ESENCIAL,
            serieInicialSemanas = listOf(8),
            fuentes = emptyList(),
        )
        val hoy29 = LocalDate.of(2026, 11, 29)
        val mascotas = listOf(perro("a", "Ana"))
        val aplicaciones = listOf(dosis("a", "prueba_serie", LocalDate.of(2025, 1, 15)))

        val eventos = eventosOrdenados(mascotas, aplicaciones, hoy29, conRefuerzos = true) { listOf(soloSerie) }
        assertTrue(eventos.isEmpty())
    }

    @Test fun lasVacunasAnualesDanUnRefuerzoCadaAnoMientrasSeRegistran() {
        // Cada año se aplica la antirrábica el 29 de noviembre: el refuerzo cae el mismo día del año siguiente.
        val mascotas = listOf(perro("a", "Ana"))
        val aplicaciones = mutableListOf<VacunaAplicada>()
        for (anio in 2026..2029) {
            val dia = LocalDate.of(anio, 11, 29)
            aplicaciones += dosis("a", "perro_rabia", dia)
            val calendario = agendaCalendario(mascotas, aplicaciones, dia)
            val rabias = calendario.filter { it.vacunaNombre == "Antirrábica" }
            assertEquals(1, rabias.size)
            assertEquals(LocalDate.of(anio + 1, 11, 29), rabias.single().fecha)
            // Ningún refuerzo de años anteriores debe seguir apareciendo.
            assertTrue(eventosDeMes(calendario, YearMonth.of(anio, 11)).none { it.vacunaNombre == "Antirrábica" })
        }
    }

    @Test fun elRefuerzoSeVuelveUrgenteCuandoEntraEnSuVentanaSinDuplicarse() {
        val aplicada = LocalDate.of(2026, 11, 29)
        val hoy = LocalDate.of(2027, 11, 20) // a 9 días del refuerzo: ya es "Próxima"
        val mascotas = listOf(perro("a", "Ana"))
        val aplicaciones = listOf(dosis("a", "perro_rabia", aplicada))

        val rabia = agendaCalendario(mascotas, aplicaciones, hoy).filter { it.vacunaNombre == "Antirrábica" }
        assertEquals(1, rabia.size)
        assertEquals(Estado.PROXIMA, rabia.single().estado)
        assertFalse(rabia.single().esRefuerzoAlDia)
        assertEquals("En 9 días", rabia.single().detalle)
    }
}
