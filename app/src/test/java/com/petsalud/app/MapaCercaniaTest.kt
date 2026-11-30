package com.petsalud.app

import com.petsalud.app.data.mapa.Overpass
import com.petsalud.app.domain.CampanaCercana
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.PuntoMapa
import com.petsalud.app.domain.TipoMarcador
import com.petsalud.app.domain.Veterinaria
import com.petsalud.app.domain.campanasEnRadio
import com.petsalud.app.domain.estadoApertura
import com.petsalud.app.domain.kilometrosTexto
import com.petsalud.app.domain.minutosAProximados
import com.petsalud.app.domain.puntoDe
import com.petsalud.app.domain.textoViaje
import com.petsalud.app.data.nube.Campana
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas JVM de la lógica pura del mapa tipo viaje y de los espejos de Overpass. */
class MapaCercaniaTest {
    private val campana = Campana(
        id = "c1", nombre = "Antirrábica", lat = 19.43, lng = -99.13,
        inicio = LocalDate.of(2026, 11, 29), fin = LocalDate.of(2026, 12, 2),
        horario = "09:00-14:00", direccion = "Parque central", especies = setOf(Especie.PERRO),
        requisitos = null, responsable = "Salud Animal", fuente = "fuente oficial",
        verificada = true, actualizadoEn = 1L,
    )

    @Test
    fun `los minutos son orientativos y nunca inventados`() {
        assertEquals(12, minutosAProximados(1.0, false))   // 1 km a 5 km/h
        assertEquals(3, minutosAProximados(1.0, true))     // 1 km a 25 km/h
        assertEquals(1, minutosAProximados(0.01, true))
        assertNull(minutosAProximados(-1.0, false))
        assertNull(minutosAProximados(Double.NaN, true))
    }

    @Test
    fun `la tarjeta muestra distancia real y tiempos`() {
        assertEquals("1.0 km · ≈12 min a pie · ≈3 min en auto", textoViaje(1.0))
        assertEquals("850 m · ≈11 min a pie · ≈3 min en auto", textoViaje(0.85))
        assertNull(textoViaje(null))
        assertEquals("1.0 km", kilometrosTexto(1.0))
        assertEquals("850 m", kilometrosTexto(0.85))
    }

    @Test
    fun `el radio filtra campanas y conserva las que no tienen centro`() {
        val cerca = CampanaCercana(campana, 1.5)
        val lejos = CampanaCercana(campana.copy(id = "c2"), 8.0)
        val sinDistancia = CampanaCercana(campana.copy(id = "c3"), null)
        assertEquals(listOf(cerca, sinDistancia), campanasEnRadio(listOf(lejos, cerca, sinDistancia), 2))
        assertEquals(3, campanasEnRadio(listOf(lejos, cerca, sinDistancia), 10).size)
    }

    @Test
    fun `el horario solo afirma lo que entiende`() {
        val lunes = LocalDateTime.of(2026, 11, 30, 10, 0)
        assertEquals("Abierto", estadoApertura("Mo-Fr 09:00-18:00; PH off", lunes))
        assertEquals("Cerrado", estadoApertura("Mo-Fr 09:00-18:00; PH off", lunes.withHour(20)))
        assertEquals("Abierto las 24 horas", estadoApertura("24/7", lunes))
        assertNull(estadoApertura("PH off", lunes))
        assertNull(estadoApertura(null, lunes))
    }

    @Test
    fun `horarios reales de OpenStreetMap no hacen fallar ni mienten`() {
        val lunes = LocalDateTime.of(2026, 11, 30, 10, 0)
        assertEquals("Abierto", estadoApertura("00:00-24:00", lunes))
        assertEquals("Abierto", estadoApertura("Mo-Su 00:00-24:00", lunes.withHour(23)))
        assertEquals("Cerrado", estadoApertura("Mo-Fr 09:00-14:00,16:00-19:00", lunes.withHour(15)))
        assertEquals("Abierto", estadoApertura("Mo-Fr 09:00-14:00,16:00-19:00", lunes.withHour(17)))
        assertEquals("Cerrado", estadoApertura("Sa,Su 10:00-14:00", lunes))
        assertEquals("Cerrado", estadoApertura("Mo-Su 09:00-18:00; Mo off", lunes))
        // Cruza la medianoche: el lunes a la 1:00 sigue abierto lo del domingo.
        assertEquals("Abierto", estadoApertura("Su 20:00-02:00", lunes.withHour(1)))
        assertNull(estadoApertura("Mo-Fr 09:00-18:00+", lunes))
        assertNull(estadoApertura("Mo-Fr 09:00-18:00; Dec 25 off", lunes))
        assertNull(estadoApertura("previa cita", lunes))
        assertNull(estadoApertura("25:00-26:00", lunes))
    }

    @Test
    fun `los pines salen de coordenadas reales`() {
        val vet = Veterinaria("v1", "Clínica", 19.4, -99.1)
        assertEquals(
            PuntoMapa("v-v1", 19.4, -99.1, "Clínica", TipoMarcador.VETERINARIA),
            puntoDe(vet),
        )
        assertNull(puntoDe(vet.copy(lat = null)))
        assertEquals(TipoMarcador.CAMPAÑA, puntoDe(campana).tipo)
    }

    @Test
    fun `Overpass usa dos espejos publicos`() {
        assertEquals(2, Overpass.ESPEJOS.size)
        assertTrue(Overpass.ESPEJOS[0].contains("overpass-api.de"))
        assertTrue(Overpass.ESPEJOS[1].contains("overpass.kumi.systems"))
        assertFalse(Overpass.ESPEJOS[0] == Overpass.ESPEJOS[1])
    }
}
