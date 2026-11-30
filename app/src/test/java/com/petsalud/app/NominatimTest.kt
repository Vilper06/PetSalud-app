package com.petsalud.app

import com.petsalud.app.data.mapa.Nominatim
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas JVM del segundo intento de búsqueda: URL de México, parseo, caché y límite de 1 consulta/segundo. */
class NominatimTest {
    private val respuesta = """
        [{"lat":"19.432608","lon":"-99.133209","display_name":"Ciudad de México, México"}]
    """.trimIndent()

    @Test
    fun `la url pideMexico y lleva el formato acordado`() {
        val url = Nominatim.url("Del Valle  #12")
        assertTrue(url.startsWith("https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=mx&q="))
        assertTrue(url.contains("limit=1"))
        assertTrue(url.contains("Del+Valle"))
    }

    @Test
    fun `parsea el primer resultado con coordenadas reales`() {
        val lugar = Nominatim.parsear(respuesta)
        assertEquals(19.432608, lugar?.lat ?: 0.0, 0.000001)
        assertEquals(-99.133209, lugar?.lng ?: 0.0, 0.000001)
        assertEquals("Ciudad de México, México", lugar?.nombre)
        assertNull(Nominatim.parsear("[]"))
        assertNull(Nominatim.parsear("""[{"lat":"x","lon":"-99"}]"""))
    }

    @Test
    fun `una sola consulta por segundo y respuesta en caché`() = runBlocking {
        var llamadas = 0
        val esperas = mutableListOf<Long>()
        val n = Nominatim(
            descargar = { llamadas++; respuesta },
            reloj = { 10_000L },
            esperar = { esperas.add(it) },
        )
        assertEquals("Ciudad de México, México", n.buscar("CDMX")?.nombre)
        assertEquals("Ciudad de México, México", n.buscar("cdmx")?.nombre)
        assertEquals(1, llamadas) // la segunda salió de caché (sin consultar)
        assertTrue(esperas.isEmpty()) // primer consulta inmediata
    }

    @Test
    fun `el intervalo se espera antes de consultar de nuevo`() = runBlocking {
        var ahora = 20_000L
        val esperas = mutableListOf<Long>()
        val n = Nominatim(
            descargar = { respuesta },
            reloj = { ahora },
            esperar = { esperas.add(it); ahora += it },
        )
        n.buscar("primero")
        n.buscar("segundo")
        assertEquals(listOf(1_000L), esperas)
    }

    @Test
    fun `un error de red no inventa coordenadas`() = runBlocking {
        val n = Nominatim(descargar = { throw IOException("sin red") }, reloj = { 0L }, esperar = {})
        assertNull(n.buscar("lugar desconocido"))
        assertNull(n.buscar("   "))
    }
}
