package com.petsalud.app

import com.petsalud.app.domain.Catalogo
import com.petsalud.app.domain.CategoriaVacuna
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.ResumenEstado
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorVacunasTest {
    private val hoy = LocalDate.of(2026, 11, 19)
    private val multiple = Catalogo.porId("perro_multiple")!!
    private val rabia = Catalogo.porId("perro_rabia")!!
    private val bordetella = Catalogo.porId("perro_bordetella")!!

    private fun perro(nacimiento: LocalDate) =
        Mascota("m1", "Luna", Especie.PERRO, Sexo.HEMBRA, nacimiento, false)

    private fun dosis(vacunaId: String, fecha: LocalDate) =
        VacunaAplicada("a-$vacunaId-$fecha", "m1", vacunaId, fecha)

    // --- Catálogo ---

    @Test fun cadaVacunaTieneAlMenosUnaFuenteYEspecieValida() {
        assertTrue(Catalogo.vacunas.isNotEmpty())
        Catalogo.vacunas.forEach { assertTrue("${it.id} sin fuente", it.fuentes.isNotEmpty()) }
        assertEquals(setOf(Especie.PERRO, Especie.GATO), Catalogo.vacunas.map { it.especie }.toSet())
    }

    @Test fun losIdsDelCatalogoSonUnicos() {
        assertEquals(Catalogo.vacunas.size, Catalogo.vacunas.map { it.id }.toSet().size)
    }

    @Test fun laCartillaNuncaMezclaEspecies() {
        val gato = Mascota("g1", "Michi", Especie.GATO, Sexo.MACHO, hoy.minusWeeks(30), false)
        val estados = MotorVacunas.estados(gato, emptyList(), hoy)
        assertTrue(estados.all { it.vacuna.especie == Especie.GATO })
    }

    @Test fun laSerieInicialLlegaALas16SemanasOMas() {
        // WSAVA 2024: la última dosis de la serie de cachorro/gatito es a las 16 semanas o más.
        Catalogo.vacunas.filter { it.id.endsWith("multiple") || it.id.endsWith("triple") }.forEach {
            assertTrue(it.id, it.serieInicialSemanas.last() >= 16)
        }
    }

    // --- Cachorros sin historial ---

    @Test fun cachorroMuyPequenoTieneProximaLaPrimeraDosis() {
        val e = MotorVacunas.estadoDe(multiple, hoy.minusWeeks(5), emptyList(), hoy)
        assertEquals(Estado.PROXIMA, e.estado)
        assertEquals(hoy.minusWeeks(5).plusWeeks(8), e.fechaObjetivo)
    }

    @Test fun cachorroQueYaDebioEmpezarTienePendienteConAtraso() {
        val e = MotorVacunas.estadoDe(multiple, hoy.minusWeeks(10), emptyList(), hoy)
        assertEquals(Estado.PENDIENTE, e.estado)
        assertEquals(14, e.diasDeAtraso) // debió empezar a las 8 semanas; van 10
    }

    // --- Adultos ---

    @Test fun adultoSinHistorialRequiereRevisionYNoInventaFecha() {
        val e = MotorVacunas.estadoDe(multiple, hoy.minusYears(2), emptyList(), hoy)
        assertEquals(Estado.REQUIERE_REVISION, e.estado)
        assertNull(e.fechaObjetivo)
    }

    @Test fun adultoConRabiaReciente_estaAlDiaConSiguienteFecha() {
        val aplicada = hoy.minusMonths(3)
        val e = MotorVacunas.estadoDe(rabia, hoy.minusYears(3), listOf(aplicada), hoy)
        assertEquals(Estado.APLICADA, e.estado)
        assertEquals(aplicada.plusMonths(12), e.fechaObjetivo)
    }

    @Test fun refuerzoAnualPorVencerseEsProxima() {
        val aplicada = hoy.minusMonths(12).plusDays(10)
        val e = MotorVacunas.estadoDe(rabia, hoy.minusYears(3), listOf(aplicada), hoy)
        assertEquals(Estado.PROXIMA, e.estado)
    }

    @Test fun refuerzoAnualVencidoEsPendienteConDiasDeAtraso() {
        val aplicada = hoy.minusMonths(12).minusDays(20)
        val e = MotorVacunas.estadoDe(rabia, hoy.minusYears(3), listOf(aplicada), hoy)
        assertEquals(Estado.PENDIENTE, e.estado)
        assertEquals(20, e.diasDeAtraso)
    }

    @Test fun refuerzoQueTocaHoyYaEsPendiente() {
        val e = MotorVacunas.estadoDe(rabia, hoy.minusYears(3), listOf(hoy.minusMonths(12)), hoy)
        assertEquals(Estado.PENDIENTE, e.estado)
        assertEquals(0, e.diasDeAtraso)
    }

    // --- Serie inicial en curso ---

    @Test fun cachorroConPrimeraDosisSiguePendienteDeLaSegunda() {
        val nacimiento = hoy.minusWeeks(14)
        val primera = nacimiento.plusWeeks(8)
        val e = MotorVacunas.estadoDe(multiple, nacimiento, listOf(primera), hoy)
        // La segunda tocaba a las 12 semanas: ya pasó.
        assertEquals(Estado.PENDIENTE, e.estado)
        assertEquals(nacimiento.plusWeeks(12), e.fechaObjetivo)
    }

    @Test fun laSiguienteDosisRespetaElMargenMinimoEntreDosis() {
        val nacimiento = hoy.minusWeeks(12)
        val primera = hoy.minusDays(1) // aplicada ayer, cuando la segunda ya "tocaba" por edad
        val e = MotorVacunas.estadoDe(multiple, nacimiento, listOf(primera), hoy)
        assertEquals(primera.plusDays(14), e.fechaObjetivo)
    }

    // --- No esenciales ---

    @Test fun bordetellaSinDosisNoAplicaDeRutina() {
        val e = MotorVacunas.estadoDe(bordetella, hoy.minusYears(2), emptyList(), hoy)
        assertEquals(Estado.NO_APLICA, e.estado)
    }

    @Test fun bordetellaConDosisCuentaAnual() {
        val aplicada = hoy.minusMonths(2)
        val e = MotorVacunas.estadoDe(bordetella, hoy.minusYears(2), listOf(aplicada), hoy)
        assertEquals(Estado.APLICADA, e.estado)
        assertEquals(aplicada.plusMonths(12), e.fechaObjetivo)
    }

    // --- Resumen y próxima vacuna del perfil (HU-02) ---

    @Test fun mascotaAlDiaTieneResumenAlDiaYProximaFecha() {
        val m = perro(hoy.minusYears(2))
        val apps = listOf(dosis("perro_multiple", hoy.minusMonths(2)), dosis("perro_rabia", hoy.minusMonths(1)))
        val estados = MotorVacunas.estados(m, apps, hoy)
        assertEquals(ResumenEstado.AL_DIA, MotorVacunas.resumen(estados))
        val proxima = MotorVacunas.proxima(estados)
        assertNotNull(proxima)
        assertEquals("perro_multiple", proxima!!.vacuna.id) // vence antes que la rabia
    }

    @Test fun adultoSinHistorialRequiereRevisionYNoHayProxima() {
        val estados = MotorVacunas.estados(perro(hoy.minusYears(2)), emptyList(), hoy)
        assertEquals(ResumenEstado.REQUIERE_REVISION, MotorVacunas.resumen(estados))
        assertNull(MotorVacunas.proxima(estados))
    }

    @Test fun pendienteTienePrioridadSobreProxima() {
        val m = perro(hoy.minusYears(2))
        val apps = listOf(
            dosis("perro_multiple", hoy.minusMonths(20)), // vencida
            dosis("perro_rabia", hoy.minusMonths(1)),
        )
        assertEquals(ResumenEstado.PENDIENTE, MotorVacunas.resumen(MotorVacunas.estados(m, apps, hoy)))
    }

    @Test fun lasNoEsencialesNoCambianElResumen() {
        val m = perro(hoy.minusYears(2))
        val apps = listOf(dosis("perro_multiple", hoy.minusMonths(2)), dosis("perro_rabia", hoy.minusMonths(1)))
        val estados = MotorVacunas.estados(m, apps, hoy)
        assertTrue(estados.any { it.vacuna.categoria == CategoriaVacuna.RECOMENDADA && it.estado == Estado.NO_APLICA })
        assertEquals(ResumenEstado.AL_DIA, MotorVacunas.resumen(estados))
    }

    @Test fun lasDosisDeOtraMascotaNoCuentan() {
        val m = perro(hoy.minusYears(2))
        val ajena = VacunaAplicada("x", "otra", "perro_rabia", hoy.minusMonths(1))
        val rab = MotorVacunas.estados(m, listOf(ajena), hoy).first { it.vacuna.id == "perro_rabia" }
        assertEquals(Estado.REQUIERE_REVISION, rab.estado)
    }
}
