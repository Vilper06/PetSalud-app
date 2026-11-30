package com.petsalud.app

import com.petsalud.app.data.nube.Campana
import com.petsalud.app.data.nube.CampanasOficiales
import com.petsalud.app.data.nube.FuenteCampanas
import com.petsalud.app.data.nube.campanasDeJson
import com.petsalud.app.data.nube.combinarCampanas
import com.petsalud.app.domain.Especie
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampanasOficialesTest {
    private val hoy = LocalDate.of(2026, 11, 29)
    // Las pruebas JVM corren con el directorio del módulo como directorio de trabajo.
    private val archivo = File("src/main/assets/campanas_oficiales.json").readText()

    private fun campana(id: String, nombre: String = id, fin: LocalDate = hoy.plusDays(1)) = Campana(
        id, nombre, setOf(Especie.PERRO), hoy.minusDays(1), fin, null, "d", 19.0, -99.0, null, "r", "f", true, 1,
    )

    private fun remota(vararg lista: Campana) = object : FuenteCampanas {
        override suspend fun activas(hoy: LocalDate) = lista.toList()
    }

    @Test fun todasLasDelArchivoSeLeenYCitanUnaFuenteOficial() {
        val lista = campanasDeJson(archivo)
        // Si una entrada estuviera mal escrita se ignoraría: el conteo lo delata.
        assertEquals(Regex("\"id\"\\s*:").findAll(archivo).count(), lista.size)
        assertTrue(lista.isNotEmpty())
        assertEquals(lista.size, lista.map { it.id }.distinct().size)
        lista.forEach { c ->
            assertTrue(c.id, c.verificada)
            val sitio = c.fuente.removePrefix("https://").substringBefore('/')
            assertTrue(c.fuente, c.fuente.startsWith("https://") && (sitio.endsWith(".gob.mx") || sitio == "gob.mx"))
            // Dentro de CDMX y su zona metropolitana, y vigente al verificarse.
            assertTrue(c.id, c.lat in 19.0..19.8 && c.lng in -99.8..-98.9)
            assertFalse(c.id, c.fin.isBefore(hoy))
            assertFalse(c.nombre, c.nombre.contains("ejemplo", ignoreCase = true))
        }
        assertTrue(Regex("\"verificadoEl\"\\s*:\\s*\"\\d{4}-\\d{2}-\\d{2}\"").containsMatchIn(archivo))
    }

    @Test fun unaEntradaIncompletaSeIgnora() {
        val json = """{"campanas":[
          {"id":"a","nombre":"A","especies":["GATO"],"inicio":"2026-01-01","fin":"2027-01-01","horario":null,
           "direccion":"d","lat":19.4,"lng":-99,"responsable":"r","fuente":"f","verificada":true,"actualizadoEn":5},
          {"id":"b","nombre":"B"}, {"nombre":"sin id"}, 7]}"""
        val a = campanasDeJson(json).single()
        assertEquals(null, a.horario)
        assertEquals(-99.0, a.lng, 0.0)
        assertEquals(5L, a.actualizadoEn)
        assertTrue(a.verificada)
        assertTrue(campanasDeJson("{}").isEmpty())
    }

    @Test fun alCombinarGanaLaNubeYSeQuitanLasTerminadas() {
        val lista = combinarCampanas(
            propias = listOf(campana("1", "archivo"), campana("2"), campana("vieja", fin = hoy.minusDays(1))),
            nube = listOf(campana("1", "nube"), campana("3")),
            hoy = hoy,
        )
        assertEquals(setOf("1", "2", "3"), lista.map { it.id }.toSet())
        assertEquals("nube", lista.first { it.id == "1" }.nombre)
    }

    @Test fun sinNubeOConElArchivoRotoNoSeInventaNada() = runBlocking {
        assertEquals(campanasDeJson(archivo).size, CampanasOficiales({ archivo }).activas(hoy).size)
        assertTrue(CampanasOficiales({ "{\"campanas\":[]}" }).activas(hoy).isEmpty())
        assertEquals(listOf("x"), CampanasOficiales({ throw IOException("no está") }, remota(campana("x"))).activas(hoy).map { it.id })
        // Pasada la vigencia dejan de mostrarse hasta volver a verificarlas.
        assertTrue(CampanasOficiales({ archivo }).activas(LocalDate.of(2028, 1, 1)).isEmpty())
    }
}
