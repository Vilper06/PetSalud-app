package com.petsalud.app

import com.petsalud.app.domain.PartesObservaciones
import com.petsalud.app.domain.separarObservaciones
import com.petsalud.app.domain.unirObservaciones
import org.junit.Assert.assertEquals
import org.junit.Test

class ObservacionesTest {
    @Test fun idaYVueltaSinPerderNada() {
        val partes = PartesObservaciones("Nobivac", "volver en un año · sin baño", true)
        assertEquals(partes, separarObservaciones(unirObservaciones(partes)))
    }

    @Test fun elTextoLibreSeConservaComoIndicacion() {
        assertEquals(PartesObservaciones(indicacion = "todo bien"), separarObservaciones("todo bien"))
        assertEquals(PartesObservaciones(), separarObservaciones(null))
        assertEquals("", unirObservaciones(PartesObservaciones()))
    }
}
