package com.petsalud.app

import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.MICROCHIP_MAX
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.errorMicrochip
import com.petsalud.app.domain.validarMascota
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrochipTest {
    private val hoy = LocalDate.of(2026, 11, 29)

    private fun completa(microchip: String) = DatosMascota(
        nombre = "Luna", especie = Especie.PERRO, sexo = Sexo.HEMBRA,
        nacimiento = LocalDate.of(2024, 10, 1), microchip = microchip,
    )

    @Test fun microchipVacioEsValido() {
        assertNull(errorMicrochip(""))
        assertNull(errorMicrochip("   "))
        assertFalse(validarMascota(completa(""), hoy).hayErrores)
    }

    @Test fun microchipDeHastaElLimiteEsValido() {
        assertNull(errorMicrochip("A".repeat(MICROCHIP_MAX)))
        assertNull(errorMicrochip("1234567890ABCDEFGHIJKLM"))
    }

    @Test fun microchipDeUnCaracterDeMasEsErrorEnEspanol() {
        val mensaje = errorMicrochip("A".repeat(MICROCHIP_MAX + 1))
        assertEquals("El microchip puede tener hasta 23 caracteres", mensaje)
        assertEquals(mensaje, validarMascota(completa("A".repeat(MICROCHIP_MAX + 1)), hoy).microchip)
        assertTrue(validarMascota(completa("A".repeat(MICROCHIP_MAX + 1)), hoy).hayErrores)
    }

    @Test fun soloLetrasYNumeros() {
        for (malo in listOf("123-456", "ABC 123", "ñandú12", "12.34", "#1234")) {
            assertEquals("'$malo' debería ser inválido", "El microchip solo lleva letras y números, sin espacios ni guiones", errorMicrochip(malo))
        }
        assertNull(errorMicrochip("abc123XYZ"))
    }

    @Test fun losEspaciosDeLosExtremosNoCuentan() {
        assertNull(errorMicrochip("  " + "A".repeat(MICROCHIP_MAX) + "  "))
    }
}
