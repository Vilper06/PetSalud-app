package com.petsalud.app

import com.petsalud.app.domain.DatosAplicacion
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.validarAplicacion
import com.petsalud.app.domain.validarMascota
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionesEntradaTest {
    private val hoy = LocalDate.of(2026, 11, 29)
    private val luna = Mascota("m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 10, 1), false)

    private fun mascota(
        nombre: String = "Luna",
        raza: String = "",
        notas: String = "",
        microchip: String = "",
    ) = DatosMascota(
        nombre = nombre, especie = Especie.PERRO, sexo = Sexo.HEMBRA,
        nacimiento = LocalDate.of(2024, 10, 1), raza = raza, notas = notas, microchip = microchip,
    )

    private fun aplicacion(lote: String = "", clinica: String = "", observaciones: String = "") = DatosAplicacion(
        vacunaId = "perro_rabia", fecha = LocalDate.of(2025, 11, 16), dosisTexto = "1",
        lote = lote, clinica = clinica, observaciones = observaciones,
    )

    // --- Mascota: nombre, raza y notas con las reglas de Entrada ---

    @Test fun elNombreConLetrasAcentosYApostrofoEsValido() {
        assertNull(validarMascota(mascota("Peluche Ñandú"), hoy).nombre)
        assertNull(validarMascota(mascota("D'Artagnan-Luna"), hoy).nombre)
    }

    @Test fun elNombreConArrobaDigitoOEmojiNoEsValido() {
        assertNotNull(validarMascota(mascota("Luna@"), hoy).nombre)
        assertNotNull(validarMascota(mascota("Luna 2"), hoy).nombre)
        assertNotNull(validarMascota(mascota("Luna🐶"), hoy).nombre)
        assertTrue(validarMascota(mascota("Luna!"), hoy).hayErrores)
    }

    @Test fun laRazaSoloLetrasEspaciosYGuion() {
        assertNull(validarMascota(mascota(raza = "Pastor-Alemán"), hoy).raza)
        assertNotNull(validarMascota(mascota(raza = "Mestizo2"), hoy).raza)
        assertNotNull(validarMascota(mascota(raza = "Mix@"), hoy).raza)
    }

    @Test fun lasNotasAceptanPuntuacionPeroNoEmojisNiArroba() {
        assertNull(validarMascota(mascota(notas = "Toma 1/2 tableta (mañana). ¡Cuidado!"), hoy).notas)
        assertNotNull(validarMascota(mascota(notas = "Hola 😀"), hoy).notas)
        assertNotNull(validarMascota(mascota(notas = "correo@casa"), hoy).notas)
    }

    @Test fun elMicrochipSigueSiendoAlfanumerico() {
        assertNull(validarMascota(mascota(microchip = "985112AB"), hoy).microchip)
        assertNotNull(validarMascota(mascota(microchip = "98-5"), hoy).microchip)
    }

    @Test fun unaMascotaValidaNoTieneErrores() {
        assertFalse(validarMascota(mascota("Luna", "Golden", "Sin alergias conocidas.", "985112345678903"), hoy).hayErrores)
    }

    // --- Aplicación: lote, clínica y observaciones ---

    @Test fun unLoteValidoPasa() {
        assertNull(validarAplicacion(aplicacion(lote = "L-2026/A1"), luna, emptyList(), hoy).lote)
    }

    @Test fun unLoteConEspacioOSimboloNoPasa() {
        assertNotNull(validarAplicacion(aplicacion(lote = "L 2026"), luna, emptyList(), hoy).lote)
        assertNotNull(validarAplicacion(aplicacion(lote = "L#1"), luna, emptyList(), hoy).lote)
    }

    @Test fun laClinicaAceptaDireccionesYRechazaArroba() {
        assertNull(validarAplicacion(aplicacion(clinica = "Av. del Parque 124 #3"), luna, emptyList(), hoy).clinica)
        assertNotNull(validarAplicacion(aplicacion(clinica = "Vet@Sur"), luna, emptyList(), hoy).clinica)
    }

    @Test fun lasObservacionesRechazanEmojis() {
        assertNull(validarAplicacion(aplicacion(observaciones = "Sin reacciones."), luna, emptyList(), hoy).observaciones)
        assertNotNull(validarAplicacion(aplicacion(observaciones = "Bien 🐶"), luna, emptyList(), hoy).observaciones)
    }

    @Test fun unErrorDeLoteCuentaComoErrorDeLaAplicacion() {
        val errores = validarAplicacion(aplicacion(lote = "L 2026"), luna, emptyList(), hoy)
        assertTrue(errores.hayErrores)
        assertFalse(validarAplicacion(aplicacion(lote = "L-2026"), luna, emptyList(), hoy).hayErrores)
    }
}
