package com.petsalud.app

import com.petsalud.app.avisos.Destinos
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinosTest {
    @Test fun soloAceptaLosDestinosQueLaAppConoce() {
        listOf(Destinos.CARTILLA, Destinos.REGISTRAR_VACUNA, Destinos.MOSTRAR_QR, Destinos.CAMPANA)
            .forEach { assertTrue(it, Destinos.destinoValido(it)) }
        assertFalse(Destinos.destinoValido(null))
        assertFalse(Destinos.destinoValido("borrar_todo"))
        assertFalse(Destinos.destinoValido("cartilla "))
    }

    @Test fun aceptaSoloIdsConLetrasDigitosGuionYGuionBajo() {
        assertTrue(Destinos.idValido("3f2c9a1e-7b4d-4e8f-9a0b-1c2d3e4f5a6b"))
        assertTrue(Destinos.idValido("cdmx-atencion-canina-luis-pasteur"))
        assertFalse(Destinos.idValido(null))
        assertFalse(Destinos.idValido(""))
        assertFalse(Destinos.idValido("../../etc"))
        assertFalse(Destinos.idValido("id con espacios"))
        assertFalse(Destinos.idValido("a".repeat(65)))
    }
}
