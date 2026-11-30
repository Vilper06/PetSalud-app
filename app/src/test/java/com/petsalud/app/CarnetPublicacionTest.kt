package com.petsalud.app

import com.petsalud.app.domain.CarnetPublicoLocal
import com.petsalud.app.domain.DIAS_CADUCIDAD_CARNET
import com.petsalud.app.domain.DuenoCarnet
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.armarCarnet
import com.petsalud.app.domain.caducidadCarnet
import com.petsalud.app.domain.carnetCaducado
import com.petsalud.app.domain.datosPublicos
import com.petsalud.app.domain.esIdCarnetValido
import com.petsalud.app.domain.generarIdCarnet
import com.petsalud.app.domain.huellaCarnet
import com.petsalud.app.domain.publicacionVigente
import com.petsalud.app.domain.urlCarnet
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarnetPublicacionTest {
    private val hoy = LocalDate.of(2026, 11, 29)
    private val ahora = 1_800_000_000_000L
    private val dia = 24L * 60 * 60 * 1000
    private val luna = Mascota(
        "m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 10, 1), false,
        pesoKg = 24.0, raza = "Golden", microchip = "985112345678903", esterilizada = true,
        notas = "Alergia a la penicilina (dato privado)",
    )
    private val aplicaciones = listOf(VacunaAplicada("a1", "m1", "perro_rabia", LocalDate.of(2025, 11, 16), lote = "L-9", clinica = "Parque"))

    private fun carnet(dueno: DuenoCarnet? = null) = armarCarnet(luna, aplicaciones, dueno, hoy)

    // --- Id ---

    @Test fun elIdTieneAlMenos22CaracteresYEsUrlSafe() {
        val id = generarIdCarnet()
        assertTrue(id.length >= 22)
        assertTrue(esIdCarnetValido(id))
        assertTrue(id.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }

    @Test fun dosIdsSonDistintos() {
        assertNotEquals(generarIdCarnet(), generarIdCarnet())
    }

    @Test fun unIdInvalidoSeRechaza() {
        assertFalse(esIdCarnetValido("corto"))
        assertFalse(esIdCarnetValido("a".repeat(21)))
        assertFalse(esIdCarnetValido("a".repeat(22) + "+"))
        assertFalse(esIdCarnetValido("a".repeat(22) + "/"))
        assertFalse(esIdCarnetValido("a".repeat(22) + " "))
        assertTrue(esIdCarnetValido("a".repeat(22)))
    }

    // --- Caducidad ---

    @Test fun caducaA30Dias() {
        assertEquals(30L, DIAS_CADUCIDAD_CARNET)
        assertEquals(ahora + 30 * dia, caducidadCarnet(ahora))
    }

    @Test fun elCarnetCaducaExactamenteEnSuFechaYNoAntes() {
        val caduca = caducidadCarnet(ahora)
        assertFalse(carnetCaducado(caduca, caduca - 1))
        assertTrue(carnetCaducado(caduca, caduca))
        assertTrue(carnetCaducado(caduca, caduca + dia))
    }

    // --- URL ---

    @Test fun laUrlSaleDelProyectoYElId() {
        assertEquals("https://petsalud-prueba.web.app/c/abcDEF_123-xyzABCDEFGHIJKLMNOPQ", urlCarnet("petsalud-prueba", "abcDEF_123-xyzABCDEFGHIJKLMNOPQ"))
    }

    // --- Lo que se publica ---

    @Test fun sinDuenoSiNoSeIncluyo() {
        val publicado = datosPublicos(carnet(DuenoCarnet("Ana", "5512345678")), incluirDueno = false)
        assertFalse(publicado.containsKey("dueno"))
    }

    @Test fun conDuenoSoloSiSeIncluyoYTieneDueno() {
        val publicado = datosPublicos(carnet(DuenoCarnet("Ana", "5512345678")), incluirDueno = true)
        val dueno = publicado["dueno"] as Map<*, *>
        assertEquals("Ana", dueno["nombre"])
        assertEquals("5512345678", dueno["telefono"])
        // Incluir sin dueño en el carnet no inventa uno.
        assertFalse(datosPublicos(carnet(null), incluirDueno = true).containsKey("dueno"))
    }

    @Test fun lasNotasNuncaSePublican() {
        val texto = datosPublicos(carnet(DuenoCarnet("Ana", null)), incluirDueno = true).toString()
        assertFalse(texto.contains("Alergia"))
        assertFalse(texto.contains("notas"))
    }

    @Test fun lasFilasLlevanElIdDeLaVacunaYLaVersion() {
        val publicado = datosPublicos(carnet(), incluirDueno = false)
        assertEquals(1, publicado["version"])
        val filas = publicado["filas"] as List<*>
        val primera = filas.map { it as Map<*, *> }.first { it["vacunaId"] == "perro_rabia" }
        assertEquals("perro_rabia", primera["vacunaId"])
        assertEquals(LocalDate.of(2025, 11, 16).toEpochDay(), primera["fechaAplicacion"])
    }

    @Test fun laHuellaNoCambiaSiLosDatosSonLosMismosYCambiaConUnPeso() {
        val a = datosPublicos(carnet(), incluirDueno = false)
        assertEquals(huellaCarnet(a), huellaCarnet(datosPublicos(carnet(), incluirDueno = false)))
        val otroPeso = armarCarnet(luna.copy(pesoKg = 25.0), aplicaciones, null, hoy)
        assertNotEquals(huellaCarnet(a), huellaCarnet(datosPublicos(otroPeso, incluirDueno = false)))
    }

    @Test fun laHuellaEsUnSha256EnHexadecimal() {
        val huella = huellaCarnet(datosPublicos(carnet(), incluirDueno = false))
        assertEquals(64, huella.length)
        assertTrue(huella.all { it in '0'..'9' || it in 'a'..'f' })
    }

    // --- Caché local ---

    @Test fun elCacheSeCodificaYSeLeeIgual() {
        val local = CarnetPublicoLocal("abcdefghijklmnopqrstuv", ahora, "huella123")
        assertEquals(local, CarnetPublicoLocal.decodificar(local.codificar()))
    }

    @Test fun uncacheDanadoSeIgnora() {
        assertNull(CarnetPublicoLocal.decodificar(""))
        assertNull(CarnetPublicoLocal.decodificar("solo|dos"))
        assertNull(CarnetPublicoLocal.decodificar("corto|$ahora|huella"))
        assertNull(CarnetPublicoLocal.decodificar("abcdefghijklmnopqrstuv|no-es-numero|huella"))
        assertNull(CarnetPublicoLocal.decodificar("abcdefghijklmnopqrstuv|$ahora|"))
    }

    @Test fun laPublicacionSirveSoloSiLaHuellaCoincideYNoCaduco() {
        val local = CarnetPublicoLocal("abcdefghijklmnopqrstuv", caducidadCarnet(ahora), "h1")
        assertEquals(local, publicacionVigente(local, "h1", ahora))
        assertNull(publicacionVigente(local, "otra", ahora))
        assertNull(publicacionVigente(local, "h1", local.caduca))
        assertNull(publicacionVigente(null, "h1", ahora))
    }
}
