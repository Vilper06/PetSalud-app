package com.petsalud.app

import com.petsalud.app.domain.EdadCapturada
import com.petsalud.app.domain.edadDe
import com.petsalud.app.domain.fechaDesdeEdad
import com.petsalud.app.domain.mensajeErrorEdad
import com.petsalud.app.domain.parsearEdad
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EdadAproximadaTest {
    private val hoy = LocalDate.of(2026, 11, 28)

    @Test fun dosAniosYTresMesesDanLaFechaAproximada() {
        assertEquals(LocalDate.of(2024, 8, 28), fechaDesdeEdad(2, 3, hoy))
    }

    @Test fun soloMesesDaUnaFechaDeHaceMeses() {
        assertEquals(LocalDate.of(2026, 10, 28), fechaDesdeEdad(0, 1, hoy))
    }

    @Test fun elCampoVacioCuentaComoCero() {
        assertEquals(EdadCapturada(0, 0), parsearEdad("", ""))
        assertEquals(EdadCapturada(2, 0), parsearEdad("2", "  "))
        assertEquals(EdadCapturada(2, 3), parsearEdad(" 2 ", "3"))
    }

    @Test fun fueraDeRangoONoNumeroNoSeAcepta() {
        assertNull(parsearEdad("31", ""))
        assertNull(parsearEdad("", "12"))
        assertNull(parsearEdad("-1", "0"))
        assertNull(parsearEdad("a", ""))
        assertNull(parsearEdad("1", "1,5"))
    }

    @Test fun limitesValidos() {
        assertEquals(EdadCapturada(30, 11), parsearEdad("30", "11"))
    }

    @Test fun ceroAniosYCeroMesesEsError() {
        assertEquals("Escribe una edad de al menos 1 mes", mensajeErrorEdad("0", "0"))
        assertEquals("Escribe una edad de al menos 1 mes", mensajeErrorEdad("", ""))
    }

    @Test fun edadValidaNoTieneMensaje() {
        assertNull(mensajeErrorEdad("2", "11"))
        assertNull(mensajeErrorEdad("", "1"))
    }

    @Test fun edadFueraDeRangoTieneMensajeConLosLimites() {
        assertEquals("Escribe años de 0 a 30 y meses de 0 a 11", mensajeErrorEdad("31", "0"))
        assertEquals("Escribe años de 0 a 30 y meses de 0 a 11", mensajeErrorEdad("x", ""))
    }

    @Test fun edadDeLaFechaCalculadaRegresaLaMismaEdad() {
        assertEquals(EdadCapturada(1, 5), edadDe(fechaDesdeEdad(1, 5, hoy), hoy))
    }

    @Test fun edadDeUnaFechaFuturaEsCero() {
        assertEquals(EdadCapturada(0, 0), edadDe(hoy.plusDays(3), hoy))
    }
}
