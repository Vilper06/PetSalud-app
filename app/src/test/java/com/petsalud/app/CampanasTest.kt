package com.petsalud.app

import com.petsalud.app.data.nube.Campana
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.campanasParaAvisar
import com.petsalud.app.domain.claveCampana
import com.petsalud.app.domain.distanciaKm
import com.petsalud.app.domain.registroCampanasVigentes
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampanasTest {
    // Dentro de la vigencia de la campaña de prueba (30 nov a 2 dic 2026).
    private val hoy = LocalDate.of(2026, 11, 30)
    // Del Valle, CDMX (ubicación de referencia) y una campaña a ~1 km de ahí.
    private val ubicacion = 19.3910 to -99.1660
    private val perro = Mascota("m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 10, 1), false)

    private fun campana(
        id: String = "c1",
        especies: Set<Especie> = setOf(Especie.PERRO),
        verificada: Boolean = true,
        lat: Double = 19.3960,
        lng: Double = -99.1660,
        inicio: LocalDate = LocalDate.of(2026, 11, 30),
        fin: LocalDate = LocalDate.of(2026, 12, 2),
        actualizadoEn: Long = 1L,
    ) = Campana(
        id = id, nombre = "Antirrábica en tu comunidad", especies = especies, inicio = inicio, fin = fin,
        horario = "09:00–14:00", direccion = "Parque central", lat = lat, lng = lng, requisitos = null,
        responsable = "Salud Animal", fuente = "prueba", verificada = verificada,
        actualizadoEn = actualizadoEn,
    )

    @Test fun laDistanciaEsCeroEnElMismoPunto() {
        assertEquals(0.0, distanciaKm(19.0, -99.0, 19.0, -99.0), 1e-9)
    }

    @Test fun ungradoDeLongitudEnElEcuadorSonUnos111Km() {
        assertEquals(111.19, distanciaKm(0.0, 0.0, 0.0, 1.0), 0.05)
    }

    @Test fun avisaDeUnaCampanaVerificadaCercanaYCompatible() {
        val resultado = campanasParaAvisar(listOf(campana()), listOf(perro), hoy, ubicacion, 5, emptySet())
        assertEquals(listOf("c1"), resultado.map { it.id })
    }

    @Test fun noAvisaSinUbicacion() {
        assertTrue(campanasParaAvisar(listOf(campana()), listOf(perro), hoy, null, 5, emptySet()).isEmpty())
    }

    @Test fun noAvisaDeCampanasNoVerificadas() {
        assertTrue(campanasParaAvisar(listOf(campana(verificada = false)), listOf(perro), hoy, ubicacion, 5, emptySet()).isEmpty())
    }

    @Test fun noAvisaDeEspeciesQueNoTienenMascota() {
        assertTrue(campanasParaAvisar(listOf(campana(especies = setOf(Especie.GATO))), listOf(perro), hoy, ubicacion, 5, emptySet()).isEmpty())
    }

    @Test fun respetaElRadio() {
        val lejos = campana(lat = 19.5, lng = -99.1660) // ~12 km al norte
        assertTrue(campanasParaAvisar(listOf(lejos), listOf(perro), hoy, ubicacion, 5, emptySet()).isEmpty())
        assertEquals(1, campanasParaAvisar(listOf(lejos), listOf(perro), hoy, ubicacion, 20, emptySet()).size)
    }

    @Test fun noAvisaFueraDeLasFechas() {
        assertTrue(campanasParaAvisar(listOf(campana()), listOf(perro), LocalDate.of(2026, 12, 3), ubicacion, 5, emptySet()).isEmpty())
        assertTrue(campanasParaAvisar(listOf(campana()), listOf(perro), LocalDate.of(2026, 11, 1), ubicacion, 5, emptySet()).isEmpty())
    }

    @Test fun noRepiteLaMismaCampanaSinCambios() {
        val c = campana(actualizadoEn = 7L)
        val avisadas = setOf(claveCampana(c))
        assertTrue(campanasParaAvisar(listOf(c), listOf(perro), hoy, ubicacion, 5, avisadas).isEmpty())
    }

    @Test fun avisaDeNuevoSiLaCampanaSeActualiza() {
        val avisadaAntes = setOf(claveCampana(campana(actualizadoEn = 7L)))
        val actualizada = campana(actualizadoEn = 8L)
        assertEquals(listOf("c1"), campanasParaAvisar(listOf(actualizada), listOf(perro), hoy, ubicacion, 5, avisadaAntes).map { it.id })
    }

    @Test fun unaMascotaEliminadaNoCuentaParaLaCompatibilidad() {
        val eliminada = perro.copy(eliminada = true)
        assertTrue(campanasParaAvisar(listOf(campana()), listOf(eliminada), hoy, ubicacion, 5, emptySet()).isEmpty())
    }

    @Test fun elRegistroSoloGuardaLasCampanasQueSiguenVigentes() {
        val vigente = campana(id = "vigente", actualizadoEn = 1L)
        val vieja = claveCampana(campana(id = "vieja", actualizadoEn = 1L))
        val registro = registroCampanasVigentes(setOf(claveCampana(vigente), vieja), listOf(vigente))
        assertEquals(setOf(claveCampana(vigente)), registro)
    }
}
