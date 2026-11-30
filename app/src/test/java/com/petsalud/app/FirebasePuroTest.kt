package com.petsalud.app

import com.petsalud.app.data.nube.Funciones
import com.petsalud.app.data.nube.accionDe
import com.petsalud.app.data.nube.campanaDe
import com.petsalud.app.data.nube.historialParaModelo
import com.petsalud.app.data.nube.instruccionDelSistema
import com.petsalud.app.data.nube.sesionReciente
import com.petsalud.app.domain.AccionPropuesta
import com.petsalud.app.domain.ContextoMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.MensajeAsistente
import com.petsalud.app.domain.Rol
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebasePuroTest {
    private val ahora = LocalDateTime.of(2026, 11, 29, 10, 0)
    private val luna = ContextoMascota("m1", "Luna", Especie.PERRO, 32, listOf("Antirrábica: Pendiente"))
    private val michi = ContextoMascota("m2", "Michi", Especie.GATO, 10, emptyList())

    @Test fun agendarValidaMascotaYFecha() {
        val a = accionDe(Funciones.AGENDAR, mapOf("mascotaId" to "m2", "fechaHora" to "2026-12-05T10:30"), listOf(luna, michi), ahora)
        a as AccionPropuesta.AgendarCita
        assertEquals("m2", a.mascotaId)
        assertEquals(LocalDateTime.of(2026, 12, 5, 10, 30), a.cuando)
        assertEquals("Chequeo", a.motivo)
        val mala = accionDe(Funciones.AGENDAR, mapOf("mascotaId" to "inventada", "fechaHora" to "mañana"), listOf(luna, michi), ahora)
        mala as AccionPropuesta.AgendarCita
        assertNull(mala.mascotaId)
        assertNull(mala.cuando)
        val pasada = accionDe(Funciones.AGENDAR, mapOf("fechaHora" to "2020-01-01T10:00"), listOf(luna), ahora) as AccionPropuesta.AgendarCita
        assertNull(pasada.cuando)
        assertEquals("m1", pasada.mascotaId)
    }

    @Test fun preguntarNuncaTomaTelefonoDelModelo() {
        val a = accionDe(Funciones.PREGUNTAR, mapOf("vacuna" to "Antirrábica", "telefono" to "5500000000"), listOf(luna), ahora)
        a as AccionPropuesta.PreguntarDisponibilidad
        assertNull(a.telefono)
        assertEquals(Especie.PERRO, a.especie)
        assertNull(accionDe(Funciones.PREGUNTAR, emptyMap(), listOf(luna), ahora))
    }

    @Test fun seDescartaLoQueNoExiste() {
        assertNull(accionDe("borrarTodo", emptyMap(), listOf(luna), ahora))
        assertNull(accionDe(Funciones.CARTILLA, mapOf("mascotaId" to "x"), listOf(luna, michi), ahora))
        assertEquals(AccionPropuesta.VerCartilla("m2"), accionDe(Funciones.CARTILLA, mapOf("mascotaId" to "michi"), listOf(luna, michi), ahora))
        assertEquals(AccionPropuesta.BuscarVeterinarias(null), accionDe(Funciones.VETERINARIAS, mapOf("consulta" to "  "), emptyList(), ahora))
    }

    @Test fun elHistorialEmpiezaPorElUsuarioYAlterna() {
        val m = listOf(
            MensajeAsistente(Rol.ASISTENTE, "suelto"),
            MensajeAsistente(Rol.USUARIO, "a"),
            MensajeAsistente(Rol.ASISTENTE, "b"),
            MensajeAsistente(Rol.ASISTENTE, "c"),
            MensajeAsistente(Rol.ASISTENTE, ""),
            MensajeAsistente(Rol.USUARIO, "pregunta nueva"),
        )
        assertEquals(listOf(Rol.USUARIO to "a", Rol.ASISTENTE to "b\nc"), historialParaModelo(m))
        assertTrue(historialParaModelo(listOf(MensajeAsistente(Rol.USUARIO, "sola"))).isEmpty())
    }

    @Test fun laInstruccionLlevaSoloElContextoDeLaMascota() {
        val texto = instruccionDelSistema(listOf(luna), LocalDate.of(2026, 11, 29))
        assertTrue("nombre=Luna" in texto && "Antirrábica: Pendiente" in texto)
        assertTrue("no sustituye al veterinario" in texto)
    }

    @Test fun lasCampanasMalEscritasSeIgnoran() {
        val bien = mapOf(
            "nombre" to "C", "especies" to listOf("perro"), "inicio" to "2026-12-05", "fin" to "2026-12-06",
            "direccion" to "D", "lat" to 19.4, "lng" to -99L, "responsable" to "R", "fuente" to "F",
        )
        val c = campanaDe("1", bien)!!
        assertEquals(setOf(Especie.PERRO), c.especies)
        assertFalse(c.verificada)
        assertNull(campanaDe("2", bien - "fuente"))
        assertNull(campanaDe("3", bien + ("inicio" to "5 de diciembre")))
        assertNull(campanaDe("4", bien + ("fin" to "2026-12-01")))
        assertNull(campanaDe("5", bien + ("especies" to listOf("hurón"))))
    }

    @Test fun eliminarExigeSesionReciente() {
        assertTrue(sesionReciente(1_000, 1_300))
        assertFalse(sesionReciente(1_000, 1_301))
    }
}
