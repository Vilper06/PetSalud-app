package com.petsalud.app

import com.petsalud.app.domain.CalculadoraAvisos
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.proximaVacuna
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordatoriosTest {
    private val hoy = LocalDate.of(2026, 11, 28)
    private val nacimiento = LocalDate.of(2024, 10, 1)

    private fun perro(id: String, nombre: String, recordatorios: Boolean = true, eliminada: Boolean = false) =
        Mascota(id, nombre, Especie.PERRO, Sexo.HEMBRA, nacimiento, false, recordatorios = recordatorios, eliminada = eliminada)

    // Rabia dosis el 1 dic 2025 → próxima el 1 dic 2026 (3 días): un aviso de vacuna próxima.
    private val aplicacionesConProxima = listOf(VacunaAplicada("a1", "luna", "perro_rabia", LocalDate.of(2025, 12, 1)))

    @Test fun conRecordatoriosActivosSeAvisa() {
        val avisos = CalculadoraAvisos.calcular(listOf(perro("luna", "Luna")), aplicacionesConProxima, hoy, 15)
        assertEquals(1, avisos.size)
    }

    @Test fun conRecordatoriosApagadosNoSeAvisa() {
        val avisos = CalculadoraAvisos.calcular(listOf(perro("luna", "Luna", recordatorios = false)), aplicacionesConProxima, hoy, 15)
        assertTrue(avisos.isEmpty())
    }

    @Test fun unaMascotaEliminadaNoSeAvisa() {
        val avisos = CalculadoraAvisos.calcular(listOf(perro("luna", "Luna", eliminada = true)), aplicacionesConProxima, hoy, 15)
        assertTrue(avisos.isEmpty())
    }

    @Test fun laProximaVacunaEsLaMasUrgente() {
        val mascotas = listOf(perro("ana", "Ana"), perro("beto", "Beto"))
        val aplicaciones = listOf(
            VacunaAplicada("a1", "ana", "perro_rabia", LocalDate.of(2025, 11, 16)), // vencida hace 12 días
            VacunaAplicada("a2", "beto", "perro_rabia", LocalDate.of(2025, 12, 1)), // próxima en 3 días
        )
        val evento: EventoAgenda = proximaVacuna(mascotas, aplicaciones, hoy)!!
        assertEquals("Ana", evento.mascotaNombre)
        assertEquals(Estado.PENDIENTE, evento.estado)
        assertEquals("Vencida hace 12 días", evento.detalle)
    }

    @Test fun sinMascotasNoHayProximaVacuna() {
        assertNull(proximaVacuna(emptyList(), emptyList(), hoy))
    }
}
