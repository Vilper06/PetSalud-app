package com.petsalud.app

import com.petsalud.app.data.mapa.Overpass
import com.petsalud.app.data.mapa.parsearOverpass
import com.petsalud.app.data.nube.Campana
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.campanasVisibles
import com.petsalud.app.domain.contextoAsistente
import com.petsalud.app.domain.enlaceWhatsApp
import com.petsalud.app.domain.horarioEnEspanol
import com.petsalud.app.domain.numeroWhatsApp
import com.petsalud.app.domain.respuestaQueLeToca
import com.petsalud.app.domain.telefonoPrincipal
import java.io.IOException
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LugaresTest {
    private val hoy = LocalDate.of(2026, 11, 29)
    private val luna = Mascota("m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 3, 14), false, notas = "secreto")

    @Test fun elNumeroDeWhatsAppLlevaCodigoDePais() {
        assertEquals("525512345678", numeroWhatsApp("55 1234 5678"))
        assertEquals("525512345678", numeroWhatsApp("+52 55 1234 5678; 55 0000 0000"))
        assertNull(numeroWhatsApp("1234"))
        assertNull(numeroWhatsApp(null))
        assertEquals("55 1", telefonoPrincipal("55 1; 22"))
        assertNull(telefonoPrincipal("sin dato"))
    }

    @Test fun elEnlaceCodificaElTexto() {
        assertEquals("https://wa.me/525512345678?text=%C2%BFTienen%20vacuna%3F", enlaceWhatsApp("5512345678", "¿Tienen vacuna?"))
        assertTrue(enlaceWhatsApp(null, "hola").startsWith("https://wa.me/?text="))
    }

    @Test fun overpassLeeNodosYViasYOrdenaPorDistancia() {
        val json = """{"elements":[
          {"type":"way","id":2,"center":{"lat":19.40,"lon":-99.17},"tags":{"amenity":"veterinary"}},
          {"type":"node","id":1,"lat":19.386,"lon":-99.17,"tags":{"name":"Vet Uno","phone":"+52 55 1111 2222",
            "addr:street":"Calle A","addr:housenumber":"3","addr:postcode":"03100"}}]}"""
        val lista = parsearOverpass(json, 19.385, -99.17)
        assertEquals(listOf("Vet Uno", "Veterinaria (sin nombre)"), lista.map { it.nombre })
        assertEquals("Calle A 3, 03100", lista[0].direccion)
        assertEquals("+52 55 1111 2222", lista[0].telefono)
        assertNull(lista[1].telefono)
        assertTrue(lista[0].distanciaKm!! < lista[1].distanciaKm!!)
    }

    @Test fun unaRespuestaRotaEsUnErrorDeRed() {
        assertThrows(IOException::class.java) { parsearOverpass("<html>502</html>", 0.0, 0.0) }
        assertThrows(IOException::class.java) { parsearOverpass("{}", 0.0, 0.0) }
    }

    @Test fun laConsultaPideVeterinariasPorRadio() {
        assertEquals(
            "[out:json][timeout:25];nwr[\"amenity\"=\"veterinary\"](around:5000,19.385,-99.170);out center tags 60;",
            Overpass.consulta("19.385", "-99.170", 5000),
        )
    }

    @Test fun lasCampanasSeFiltranPorEspecieYVigencia() {
        fun campana(id: String, especie: Especie, fin: LocalDate, lat: Double) = Campana(
            id, id, setOf(especie), hoy.minusDays(1), fin, null, "dir", lat, -99.17, null, "r", "f", true, 1,
        )
        val lista = listOf(
            campana("lejos", Especie.PERRO, hoy.plusDays(2), 19.50),
            campana("cerca", Especie.PERRO, hoy, 19.386),
            campana("gato", Especie.GATO, hoy.plusDays(2), 19.386),
            campana("vencida", Especie.PERRO, hoy.minusDays(1), 19.386),
        )
        assertEquals(listOf("cerca", "lejos"), campanasVisibles(lista, Especie.PERRO, 19.385 to -99.17, hoy).map { it.campana.id })
        assertNull(campanasVisibles(lista, null, null, hoy).first().distanciaKm)
    }

    @Test fun elContextoDelAsistenteNoLlevaDatosLibres() {
        val c = contextoAsistente(listOf(luna), emptyList(), hoy).single()
        assertEquals(32, c.edadMeses)
        assertTrue(c.estados.isNotEmpty())
        assertTrue("secreto" !in c.toString())
    }

    @Test fun sinIaTambienSeRespondeQueVacunaToca() {
        assertTrue(respuestaQueLeToca(luna, emptyList(), hoy).contains("Antirrábica"))
    }

    @Test fun elHorarioSeMuestraEnEspanol() {
        assertEquals("Lun-Vie 09:00-19:00 · festivos cerrado", horarioEnEspanol("Mo-Fr 09:00-19:00; PH off"))
        assertEquals("Abierto las 24 horas", horarioEnEspanol("24/7"))
    }
}
