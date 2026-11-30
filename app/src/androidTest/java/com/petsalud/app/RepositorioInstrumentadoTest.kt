package com.petsalud.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.petsalud.app.data.MascotasRepository
import com.petsalud.app.data.db.PetSaludDatabase
import com.petsalud.app.domain.DatosAplicacion
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.PoliticaSync
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Room de verdad (SQLite del dispositivo) pero en memoria: nunca toca petsalud.db. */
@RunWith(AndroidJUnit4::class)
class RepositorioInstrumentadoTest {
    private lateinit var db: PetSaludDatabase
    private lateinit var repo: MascotasRepository
    private var reloj = 1_000L
    private var contador = 0

    @Before fun abrir() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(contexto, PetSaludDatabase::class.java).allowMainThreadQueries().build()
        repo = MascotasRepository(db, reloj = { reloj++ }, nuevoId = { "id-${contador++}" })
    }

    @After fun cerrar() = db.close()

    private fun luna() = DatosMascota(
        nombre = "  Luna ", especie = Especie.PERRO, sexo = Sexo.HEMBRA,
        nacimiento = LocalDate.of(2024, 10, 1), pesoTexto = "8,5",
    )

    @Test fun guardarYLeerConservaTodosLosCampos() = runBlocking {
        val m = repo.guardarMascota(luna(), aproximada = true)
        val leida = repo.observarMascota(m.id).first()!!
        assertEquals("Luna", leida.nombre) // se recorta el espacio
        assertEquals(Especie.PERRO, leida.especie)
        assertEquals(Sexo.HEMBRA, leida.sexo)
        assertEquals(LocalDate.of(2024, 10, 1), leida.nacimiento)
        assertTrue(leida.nacimientoAproximado)
        assertEquals(8.5, leida.pesoKg!!, 0.0)
        assertEquals(1_000L, leida.actualizadoEn)
    }

    @Test fun editarConservaElIdYActualizaLaMarcaDeTiempo() = runBlocking {
        val original = repo.guardarMascota(luna(), aproximada = false)
        val editada = repo.guardarMascota(luna().copy(nombre = "Lunita"), aproximada = false, id = original.id)
        assertEquals(original.id, editada.id)
        assertEquals(1, repo.mascotas.first().size)
        assertEquals("Lunita", repo.observarMascota(original.id).first()!!.nombre)
        assertTrue(editada.actualizadoEn > original.actualizadoEn)
    }

    @Test fun pesoVacioQuedaNulo() = runBlocking {
        val m = repo.guardarMascota(luna().copy(pesoTexto = ""), aproximada = false)
        assertNull(repo.observarMascota(m.id).first()!!.pesoKg)
    }

    @Test fun razaYNotasSeRecortanVaciasQuedanNulasYSeBorranAlEliminar() = runBlocking {
        val m = repo.guardarMascota(luna().copy(raza = "  Criollo ", notas = "   "), aproximada = false)
        assertEquals("Criollo", repo.observarMascota(m.id).first()!!.raza)
        assertNull(repo.observarMascota(m.id).first()!!.notas)
        repo.guardarMascota(luna().copy(raza = "Criollo", notas = " Alergia "), aproximada = false, id = m.id)
        assertEquals("Alergia", repo.observarMascota(m.id).first()!!.notas)
        repo.eliminarMascota(m.id)
        val lapida = db.mascotaDao().obtenerTodas().single()
        assertTrue(lapida.eliminada)
        assertNull(lapida.raza)
        assertNull(lapida.notas)
    }

    @Test fun laListaVaOrdenadaPorNombreSinImportarMayusculas() = runBlocking {
        repo.guardarMascota(luna().copy(nombre = "zeus"), false)
        repo.guardarMascota(luna().copy(nombre = "Ana"), false)
        repo.guardarMascota(luna().copy(nombre = "beto"), false)
        assertEquals(listOf("Ana", "beto", "zeus"), repo.mascotas.first().map { it.nombre })
    }

    @Test fun noGuardaDatosIncompletos() = runBlocking {
        val resultado = runCatching { repo.guardarMascota(DatosMascota(nombre = "X"), false) }
        assertTrue(resultado.isFailure)
        assertTrue(repo.mascotas.first().isEmpty())
    }

    @Test fun borrarLaMascotaBorraSusVacunasEnCascada() = runBlocking {
        val m = repo.guardarMascota(luna(), false)
        repo.registrarAplicacion(VacunaAplicada("a1", m.id, "perro_rabia", LocalDate.of(2026, 1, 1)))
        assertEquals(1, repo.observarAplicaciones(m.id).first().size)
        db.mascotaDao().borrar(listOf(m.id))
        assertTrue(repo.todasLasAplicaciones().isEmpty())
    }

    @Test fun noSePuedeRegistrarUnaVacunaDeUnaMascotaQueNoExiste() {
        val resultado = runCatching {
            runBlocking { repo.registrarAplicacion(VacunaAplicada("a1", "no-existe", "perro_rabia", LocalDate.of(2026, 1, 1))) }
        }
        assertTrue("la llave foránea debe rechazarla", resultado.isFailure)
    }

    @Test fun reemplazarLocalConNubeSeAplicaEnUnaTransaccion() = runBlocking {
        val luna = repo.guardarMascota(luna(), false)
        repo.registrarAplicacion(VacunaAplicada("a1", luna.id, "perro_rabia", LocalDate.of(2026, 1, 1)))
        val max = luna.copy(id = "nube-max", nombre = "Max", actualizadoEn = 50)

        val planMascotas = PoliticaSync.planificar(repo.todasLasMascotas(), listOf(max), EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE)
        val planAplic = PoliticaSync.planificar(repo.todasLasAplicaciones(), emptyList<VacunaAplicada>(), EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE)
        repo.aplicarPlanLocal(planMascotas, planAplic)

        assertEquals(listOf("Max"), repo.mascotas.first().map { it.nombre })
        assertTrue(repo.todasLasAplicaciones().isEmpty())
    }

    @Test fun combinarConservaLoLocalYAgregaLoDeLaNube() = runBlocking {
        val luna = repo.guardarMascota(luna(), false)
        val max = luna.copy(id = "nube-max", nombre = "Max", actualizadoEn = 50)
        val plan = PoliticaSync.planificar(repo.todasLasMascotas(), listOf(max), EstrategiaSync.COMBINAR)
        repo.aplicarPlanLocal(plan, PoliticaSync.planificar(emptyList<VacunaAplicada>(), emptyList(), EstrategiaSync.COMBINAR))
        assertEquals(setOf("Luna", "Max"), repo.mascotas.first().map { it.nombre }.toSet())
        assertFalse(plan.subirANube.isEmpty())
    }

    @Test fun laFotoLocalSobreviveCuandoLaNubeTraeLaMismaMascotaSinFoto() = runBlocking {
        val luna = repo.guardarMascota(luna(), false)
        db.mascotaDao().guardar(
            db.mascotaDao().obtener(luna.id)!!.copy(fotoUri = "content://foto/luna"),
        )
        val desdeNube = luna.copy(nombre = "Luna (nube)", fotoUri = null, actualizadoEn = 5_000)
        val plan = PoliticaSync.planificar(repo.todasLasMascotas(), listOf(desdeNube), EstrategiaSync.COMBINAR)
        repo.aplicarPlanLocal(plan, PoliticaSync.planificar(emptyList<VacunaAplicada>(), emptyList(), EstrategiaSync.COMBINAR))

        val resultado = repo.observarMascota(luna.id).first()!!
        assertEquals("Luna (nube)", resultado.nombre)
        assertEquals("content://foto/luna", resultado.fotoUri)
    }

    @Test fun registrarAplicacionNuevaGuardaCamposYDejaNulosLosVacios() = runBlocking {
        val m = repo.guardarMascota(luna(), false)
        val guardada = repo.registrarAplicacionNueva(
            m.id,
            DatosAplicacion(vacunaId = "perro_rabia", fecha = LocalDate.of(2026, 10, 20), dosisTexto = " 2 ", lote = "  ", clinica = "Huellas", observaciones = ""),
        )
        val leida = repo.observarAplicaciones(m.id).first().single()
        assertEquals(guardada.id, leida.id)
        assertEquals(2, leida.dosis)
        assertNull(leida.lote)
        assertNull(leida.observaciones)
        assertEquals("Huellas", leida.clinica)
        assertEquals(LocalDate.of(2026, 10, 20), leida.fecha)
    }

    // --- Eliminar mascota ---

    @Test fun eliminarOcultaLaMascotaYBorraSuCartilla() = runBlocking {
        val m = repo.guardarMascota(luna(), false)
        val otra = repo.guardarMascota(luna().copy(nombre = "Max"), false)
        repo.registrarAplicacion(VacunaAplicada("a1", m.id, "perro_rabia", LocalDate.of(2026, 1, 1)))
        repo.registrarAplicacion(VacunaAplicada("a2", otra.id, "perro_rabia", LocalDate.of(2026, 1, 1)))

        repo.eliminarMascota(m.id)

        assertEquals(listOf("Max"), repo.mascotas.first().map { it.nombre })
        assertNull(repo.observarMascota(m.id).first())
        assertTrue(repo.observarAplicaciones(m.id).first().isEmpty())
        assertEquals(1, repo.observarAplicaciones(otra.id).first().size) // la cartilla de Max no se toca
    }

    @Test fun laMascotaEliminadaQuedaComoLapidaSinDatosPersonalesParaSincronizar() = runBlocking {
        val m = repo.guardarMascota(luna(), false)
        repo.eliminarMascota(m.id)
        val lapida = repo.todasLasMascotas().single()
        assertTrue(lapida.eliminada)
        assertEquals("", lapida.nombre)
        assertNull(lapida.pesoKg)
        assertNull(lapida.fotoUri)
        assertTrue(lapida.actualizadoEn > m.actualizadoEn)
    }

    @Test fun eliminarBorraLaFotoDelAlmacenamiento() = runBlocking {
        val borradas = mutableListOf<String>()
        val repoConFotos = MascotasRepository(db, reloj = { reloj++ }, nuevoId = { "id-${contador++}" }, borrarFoto = { borradas += it })
        val m = repoConFotos.guardarMascota(luna(), false, foto = "/ruta/foto.jpg")
        repoConFotos.eliminarMascota(m.id)
        assertEquals(listOf("/ruta/foto.jpg"), borradas)
    }

    @Test fun eliminarUnaMascotaQueNoExisteNoHaceNada() = runBlocking {
        repo.eliminarMascota("no-existe")
        assertTrue(repo.todasLasMascotas().isEmpty())
    }

    @Test fun laLapidaDeLaNubeEliminaLaMascotaLocalAlSincronizar() = runBlocking {
        val m = repo.guardarMascota(luna(), false)
        val lapidaNube = m.copy(nombre = "", eliminada = true, actualizadoEn = m.actualizadoEn + 100)
        val plan = PoliticaSync.planificar(repo.todasLasMascotas(), listOf(lapidaNube), EstrategiaSync.COMBINAR)
        repo.aplicarPlanLocal(plan, PoliticaSync.planificar(emptyList<VacunaAplicada>(), emptyList(), EstrategiaSync.COMBINAR))
        assertTrue(repo.mascotas.first().isEmpty())
    }
}
