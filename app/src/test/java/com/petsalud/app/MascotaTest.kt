package com.petsalud.app

import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.NOTAS_MAX
import com.petsalud.app.domain.RAZA_MAX
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.edadTexto
import com.petsalud.app.domain.parsearPeso
import com.petsalud.app.domain.validarMascota
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotaTest {
    private val hoy = LocalDate.of(2026, 11, 19)

    private fun completa() = DatosMascota(
        nombre = "Luna",
        especie = Especie.PERRO,
        sexo = Sexo.HEMBRA,
        nacimiento = LocalDate.of(2024, 10, 1),
        pesoTexto = "8",
    )

    // --- Validación de HU-01 ---

    @Test fun datosCompletosNoTienenErrores() {
        assertFalse(validarMascota(completa(), hoy).hayErrores)
    }

    @Test fun formularioVacioMarcaLosCuatroObligatorios() {
        val e = validarMascota(DatosMascota(), hoy)
        assertNotNull(e.nombre)
        assertNotNull(e.especie)
        assertNotNull(e.sexo)
        assertNotNull(e.nacimiento)
        assertNull("el peso es opcional", e.peso)
    }

    @Test fun nombreSoloConEspaciosEsInvalido() {
        assertNotNull(validarMascota(completa().copy(nombre = "   "), hoy).nombre)
    }

    @Test fun fechaFuturaEsInvalida() {
        val e = validarMascota(completa().copy(nacimiento = hoy.plusDays(1)), hoy)
        assertEquals("La fecha no puede ser futura", e.nacimiento)
    }

    @Test fun nacerHoyEsValido() {
        assertNull(validarMascota(completa().copy(nacimiento = hoy), hoy).nacimiento)
    }

    @Test fun pesoOpcionalVacioEsValido() {
        assertNull(validarMascota(completa().copy(pesoTexto = ""), hoy).peso)
    }

    @Test fun pesoNegativoCeroOTextoEsInvalido() {
        for (malo in listOf("-1", "0", "abc", "1e400", "150")) {
            assertNotNull("'$malo' debería ser inválido", validarMascota(completa().copy(pesoTexto = malo), hoy).peso)
        }
    }

    // --- Raza y notas (HU-01, opcionales) ---

    @Test fun razaYNotasVaciasSonValidas() {
        val e = validarMascota(completa().copy(raza = "", notas = ""), hoy)
        assertNull(e.raza)
        assertNull(e.notas)
        assertFalse(e.hayErrores)
    }

    @Test fun razaEnElLimiteEsValida() {
        assertNull(validarMascota(completa().copy(raza = "a".repeat(RAZA_MAX)), hoy).raza)
    }

    @Test fun razaUnCaracterDeMasEsError() {
        val e = validarMascota(completa().copy(raza = "a".repeat(RAZA_MAX + 1)), hoy)
        assertEquals("La raza puede tener hasta 40 caracteres", e.raza)
        assertTrue(e.hayErrores)
    }

    @Test fun notasEnElLimiteEsValidaYUnCaracterDeMasEsError() {
        assertNull(validarMascota(completa().copy(notas = "n".repeat(NOTAS_MAX)), hoy).notas)
        val e = validarMascota(completa().copy(notas = "n".repeat(NOTAS_MAX + 1)), hoy)
        assertEquals("Las notas pueden tener hasta 300 caracteres", e.notas)
        assertTrue(e.hayErrores)
    }

    @Test fun espaciosNoCuentanParaElLimite() {
        assertNull(validarMascota(completa().copy(raza = "  " + "a".repeat(RAZA_MAX) + "   "), hoy).raza)
        assertNotNull(validarMascota(completa().copy(raza = " " + "a".repeat(RAZA_MAX + 1) + " "), hoy).raza)
    }

    // --- Peso ---

    @Test fun pesoAceptaPuntoYComa() {
        assertEquals(8.5, parsearPeso("8.5")!!, 0.0)
        assertEquals(8.5, parsearPeso("8,5")!!, 0.0)
        assertEquals(8.0, parsearPeso(" 8 ")!!, 0.0)
    }

    @Test fun pesoSeRedondeaADosDecimales() {
        assertEquals(8.57, parsearPeso("8.5678")!!, 0.0)
    }

    // --- Edad ---

    @Test fun edadEnAnios() {
        assertEquals("2 años", edadTexto(LocalDate.of(2024, 10, 1), hoy))
        assertEquals("1 año", edadTexto(LocalDate.of(2025, 11, 19), hoy))
    }

    @Test fun edadEnMeses() {
        assertEquals("5 meses", edadTexto(LocalDate.of(2026, 6, 15), hoy))
        assertEquals("1 mes", edadTexto(LocalDate.of(2026, 10, 19), hoy))
    }

    @Test fun edadMenorAUnMes() {
        assertEquals("Menos de 1 mes", edadTexto(LocalDate.of(2026, 11, 1), hoy))
        assertEquals("Menos de 1 mes", edadTexto(hoy, hoy))
    }

    @Test fun edadAproximadaLlevaSimbolo() {
        assertTrue(edadTexto(LocalDate.of(2024, 10, 1), hoy, aproximada = true).startsWith("≈"))
    }

    @Test fun cumpleaniosExactoCuentaElAnioCompleto() {
        assertEquals("2 años", edadTexto(LocalDate.of(2024, 11, 19), hoy))
        assertEquals("1 año", edadTexto(LocalDate.of(2024, 11, 20), hoy))
    }
}
