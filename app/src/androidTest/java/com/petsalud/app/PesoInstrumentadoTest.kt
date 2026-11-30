package com.petsalud.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.petsalud.app.data.MascotasRepository
import com.petsalud.app.data.db.PetSaludDatabase
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Sexo
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** `cambiarPeso` con Room de verdad (en memoria): valida, redondea, borra y actualiza la marca de tiempo. */
@RunWith(AndroidJUnit4::class)
class PesoInstrumentadoTest {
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

    private fun luna(pesoTexto: String = "") = DatosMascota(
        nombre = "Luna", especie = Especie.PERRO, sexo = Sexo.HEMBRA,
        nacimiento = LocalDate.of(2024, 10, 1), pesoTexto = pesoTexto,
    )

    @Test fun cambiarPesoGuardaYRedondeaADosDecimales() = runBlocking {
        val m = repo.guardarMascota(luna(), aproximada = false)
        repo.cambiarPeso(m.id, 8.456)
        assertEquals(8.46, repo.observarMascota(m.id).first()!!.pesoKg!!, 0.0)
    }

    @Test fun cambiarPesoActualizaLaMarcaDeTiempoParaSincronizar() = runBlocking {
        val m = repo.guardarMascota(luna("8"), aproximada = false)
        val antes = repo.observarMascota(m.id).first()!!.actualizadoEn
        repo.cambiarPeso(m.id, 9.0)
        assertTrue(repo.observarMascota(m.id).first()!!.actualizadoEn > antes)
    }

    @Test fun cambiarPesoANullLoBorra() = runBlocking {
        val m = repo.guardarMascota(luna("8"), aproximada = false)
        repo.cambiarPeso(m.id, null)
        assertNull(repo.observarMascota(m.id).first()!!.pesoKg)
    }

    @Test fun cambiarPesoRechazaValoresFueraDeRango() = runBlocking {
        val m = repo.guardarMascota(luna("8"), aproximada = false)
        for (malo in listOf(0.0, -1.0, 100.5, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertTrue("$malo debería rechazarse", runCatching { repo.cambiarPeso(m.id, malo) }.isFailure)
        }
        // El peso anterior no cambió.
        assertEquals(8.0, repo.observarMascota(m.id).first()!!.pesoKg!!, 0.0)
    }

    @Test fun cambiarPesoDeUnaMascotaInexistenteNoHaceNada() = runBlocking {
        repo.cambiarPeso("no-existe", 5.0)
        assertTrue(repo.mascotas.first().isEmpty())
    }
}
