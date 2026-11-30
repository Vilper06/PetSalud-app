package com.petsalud.app

import com.petsalud.app.domain.HORA_AVISOS_POR_DEFECTO
import com.petsalud.app.domain.claveCita
import com.petsalud.app.domain.retrasoAvisoCita
import com.petsalud.app.domain.retrasoHastaHora
import com.petsalud.app.domain.textoCuando
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordatoriosHoraCitaTest {
    private val hoy = LocalDate.of(2026, 11, 29)
    private val nueve = LocalTime.of(9, 0)
    private fun a(hora: String) = LocalDateTime.of(hoy, LocalTime.parse(hora))

    private val unaHora = 60 * 60 * 1000L

    // --- Hora de los avisos ---

    @Test fun laHoraPorDefectoEsLas9() {
        assertEquals(nueve, HORA_AVISOS_POR_DEFECTO)
    }

    @Test fun antesDeLaHoraFaltaLoQueFalta() {
        assertEquals(unaHora, retrasoHastaHora(a("08:00"), nueve))
        assertEquals(30_000L, retrasoHastaHora(a("08:59:30"), nueve))
    }

    @Test fun despuesDeLaHoraEsMananaAUnaHoraDistinta() {
        // Son las 10:00 y el aviso es a las 9:00: faltan 23 h (mañana a las 9:00).
        assertEquals(23 * unaHora, retrasoHastaHora(a("10:00"), nueve))
    }

    @Test fun aLaHoraExactaCuentaComoPasadaYTocaMananaYNoEnCero() {
        assertEquals(24 * unaHora, retrasoHastaHora(a("09:00"), nueve))
    }

    @Test fun laHoraPuedeTenerMinutos() {
        assertEquals(90 * 60 * 1000L, retrasoHastaHora(a("08:00"), LocalTime.of(9, 30)))
    }

    // --- Recordatorio de cita ---

    @Test fun elAvisoSaleUnaHoraAntesDeLaCita() {
        assertEquals(2 * unaHora, retrasoAvisoCita(a("13:00"), a("10:00")))
    }

    @Test fun siYaFaltanMenosQueLaAnticipacionSaleEnseguida() {
        assertEquals(0L, retrasoAvisoCita(a("10:30"), a("10:00")))
        assertEquals(0L, retrasoAvisoCita(a("10:00:30"), a("10:00")))
    }

    @Test fun unaCitaQueYaPasoNoSeProgramaNiLaQueEsAhora() {
        assertNull(retrasoAvisoCita(a("09:00"), a("10:00")))
        assertNull(retrasoAvisoCita(a("10:00"), a("10:00")))
    }

    @Test fun textoCuandoDiceHoyMananaOLaFecha() {
        assertEquals("Hoy a las 10:30", textoCuando(a("10:30"), hoy))
        assertEquals("Mañana a las 09:00", textoCuando(LocalDateTime.of(2026, 11, 30, 9, 0), hoy))
        assertEquals("el 3 de diciembre a las 10:30", textoCuando(LocalDateTime.of(2026, 12, 3, 10, 30), hoy))
    }

    @Test fun laClaveDeLaCitaEsEstableYDependeDeLosDatos() {
        val cuando = a("10:30")
        assertEquals(claveCita("luna", cuando, "Chequeo"), claveCita("luna", cuando, "  Chequeo "))
        assertNotEquals(claveCita("luna", cuando, "Chequeo"), claveCita("mia", cuando, "Chequeo"))
        assertNotEquals(claveCita("luna", cuando, "Chequeo"), claveCita("luna", a("11:30"), "Chequeo"))
        assertNotEquals(claveCita("luna", cuando, "Chequeo"), claveCita("luna", cuando, "Vacuna"))
    }

    @Test fun unaCitaSinMascotaTieneSuPropiaClave() {
        assertEquals("cita|-|2026-11-29T10:30|Chequeo", claveCita(null, a("10:30"), "Chequeo"))
    }
}
