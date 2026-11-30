package com.petsalud.app

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.petsalud.app.data.db.Migracion1a2
import com.petsalud.app.data.db.Migracion2a3
import com.petsalud.app.data.db.Migracion3a4
import com.petsalud.app.data.db.PetSaludDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Las migraciones 1 -> 2 (lápida de borrado) y 2 -> 3 (raza y notas) no pierden mascotas ni vacunas. */
@RunWith(AndroidJUnit4::class)
class MigracionTest {
    @get:Rule
    val ayudante = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), PetSaludDatabase::class.java)

    @Test fun migrar1a2ConservaLosDatosYMarcaLasMascotasComoNoEliminadas() {
        ayudante.createDatabase("migracion-test", 1).apply {
            execSQL(
                "INSERT INTO mascotas (id, nombre, especie, sexo, nacimientoDia, nacimientoAproximado, pesoKg, fotoUri, actualizadoEn) " +
                    "VALUES ('m1', 'Luna', 'PERRO', 'HEMBRA', 20000, 0, 8.5, NULL, 1000)",
            )
            execSQL(
                "INSERT INTO vacunas_aplicadas (id, mascotaId, vacunaId, fechaDia, dosis, lote, clinica, comprobanteUri, observaciones, actualizadoEn) " +
                    "VALUES ('a1', 'm1', 'perro_rabia', 20500, 1, NULL, NULL, NULL, NULL, 1000)",
            )
            close()
        }

        val db = ayudante.runMigrationsAndValidate("migracion-test", 2, true, Migracion1a2)

        db.query("SELECT nombre, pesoKg, eliminada FROM mascotas WHERE id = 'm1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Luna", it.getString(0))
            assertEquals(8.5, it.getDouble(1), 0.0)
            assertEquals(0, it.getInt(2))
        }
        db.query("SELECT COUNT(*) FROM vacunas_aplicadas").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    @Test fun migrar2a3ConservaLosDatosYDejaRazaYNotasEnNull() {
        ayudante.createDatabase("migracion-test-2a3", 2).apply {
            execSQL(
                "INSERT INTO mascotas (id, nombre, especie, sexo, nacimientoDia, nacimientoAproximado, pesoKg, fotoUri, actualizadoEn, eliminada) " +
                    "VALUES ('m1', 'Luna', 'PERRO', 'HEMBRA', 20000, 0, 8.5, NULL, 1000, 0)",
            )
            execSQL(
                "INSERT INTO vacunas_aplicadas (id, mascotaId, vacunaId, fechaDia, dosis, lote, clinica, comprobanteUri, observaciones, actualizadoEn) " +
                    "VALUES ('a1', 'm1', 'perro_rabia', 20500, 1, NULL, NULL, NULL, NULL, 1000)",
            )
            close()
        }

        val db = ayudante.runMigrationsAndValidate("migracion-test-2a3", 3, true, Migracion2a3)

        db.query("SELECT nombre, pesoKg, raza, notas FROM mascotas WHERE id = 'm1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Luna", it.getString(0))
            assertEquals(8.5, it.getDouble(1), 0.0)
            assertTrue("raza debe ser null", it.isNull(2))
            assertTrue("notas debe ser null", it.isNull(3))
        }
        db.query("SELECT COUNT(*) FROM vacunas_aplicadas").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    @Test fun migrar3a4ConservaLosDatosYDejaMicrochipRecordatoriosYTrazabilidad() {
        ayudante.createDatabase("migracion-test-3a4", 3).apply {
            execSQL(
                "INSERT INTO mascotas (id, nombre, especie, sexo, nacimientoDia, nacimientoAproximado, pesoKg, fotoUri, actualizadoEn, eliminada, raza, notas) " +
                    "VALUES ('m1', 'Luna', 'PERRO', 'HEMBRA', 20000, 0, 8.5, NULL, 1000, 0, 'Mestiza', NULL)",
            )
            execSQL(
                "INSERT INTO vacunas_aplicadas (id, mascotaId, vacunaId, fechaDia, dosis, lote, clinica, comprobanteUri, observaciones, actualizadoEn) " +
                    "VALUES ('a1', 'm1', 'perro_rabia', 20500, 1, 'L-9', 'Parque', NULL, NULL, 1000)",
            )
            close()
        }

        val db = ayudante.runMigrationsAndValidate("migracion-test-3a4", 4, true, Migracion3a4)

        // Los datos de la v3 siguen igual.
        db.query("SELECT nombre, pesoKg, raza FROM mascotas WHERE id = 'm1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Luna", it.getString(0))
            assertEquals(8.5, it.getDouble(1), 0.0)
            assertEquals("Mestiza", it.getString(2))
        }
        db.query("SELECT lote, clinica FROM vacunas_aplicadas WHERE id = 'a1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("L-9", it.getString(0))
            assertEquals("Parque", it.getString(1))
        }
        // Los campos nuevos: sin microchip ni esterilizada, recordatorios activos y sin fechas de trazabilidad.
        db.query("SELECT microchip, esterilizada, recordatorios FROM mascotas WHERE id = 'm1'").use {
            assertTrue(it.moveToFirst())
            assertTrue("microchip debe ser null", it.isNull(0))
            assertTrue("esterilizada debe ser null", it.isNull(1))
            assertEquals(1, it.getInt(2))
        }
        db.query("SELECT creadaEn, corregidaEn FROM vacunas_aplicadas WHERE id = 'a1'").use {
            assertTrue(it.moveToFirst())
            assertTrue("creadaEn debe ser null", it.isNull(0))
            assertTrue("corregidaEn debe ser null", it.isNull(1))
        }
    }
}
