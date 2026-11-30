package com.petsalud.app

import com.petsalud.app.domain.CalculadoraAvisos
import com.petsalud.app.domain.DatosAplicacion
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.TipoAviso
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.textoCartilla
import com.petsalud.app.domain.validarAplicacion
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CartillaAvisosTest {
    private val hoy = LocalDate.of(2026, 11, 19)
    private val luna = Mascota("m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 10, 1), false)
    private val michi = Mascota("m2", "Michi", Especie.GATO, Sexo.MACHO, LocalDate.of(2024, 10, 1), false)

    private fun ok() = DatosAplicacion(vacunaId = "perro_rabia", fecha = hoy.minusDays(10))

    // --- Validación de HU-04 ---

    @Test fun aplicacionCorrectaNoTieneErrores() {
        assertFalse(validarAplicacion(ok(), luna, emptyList(), hoy).hayErrores)
    }

    @Test fun faltanVacunaYFecha() {
        val e = validarAplicacion(DatosAplicacion(), luna, emptyList(), hoy)
        assertNotNull(e.vacuna); assertNotNull(e.fecha); assertNull(e.dosis)
    }

    @Test fun laFechaNoPuedeSerFuturaNiAnteriorAlNacimiento() {
        assertEquals("La fecha no puede ser futura", validarAplicacion(ok().copy(fecha = hoy.plusDays(1)), luna, emptyList(), hoy).fecha)
        assertNotNull(validarAplicacion(ok().copy(fecha = luna.nacimiento.minusDays(1)), luna, emptyList(), hoy).fecha)
        assertNull(validarAplicacion(ok().copy(fecha = luna.nacimiento), luna, emptyList(), hoy).fecha)
    }

    @Test fun noSePermiteUnaVacunaDeOtraEspecie() {
        assertNotNull(validarAplicacion(ok().copy(vacunaId = "gato_triple"), luna, emptyList(), hoy).vacuna)
        assertNotNull(validarAplicacion(ok().copy(vacunaId = "no_existe"), luna, emptyList(), hoy).vacuna)
    }

    @Test fun noSeRepiteLaMismaVacunaElMismoDia() {
        val previa = VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusDays(10))
        assertNotNull(validarAplicacion(ok(), luna, listOf(previa), hoy).fecha)
        // el mismo día en OTRA mascota no estorba
        val ajena = previa.copy(mascotaId = "otra")
        assertNull(validarAplicacion(ok(), luna, listOf(ajena), hoy).fecha)
    }

    @Test fun laDosisEsOpcionalPeroDebeSerNumeroValido() {
        assertNull(validarAplicacion(ok().copy(dosisTexto = ""), luna, emptyList(), hoy).dosis)
        assertNull(validarAplicacion(ok().copy(dosisTexto = " 2 "), luna, emptyList(), hoy).dosis)
        for (malo in listOf("0", "21", "-1", "x", "1.5")) {
            assertNotNull("'$malo'", validarAplicacion(ok().copy(dosisTexto = malo), luna, emptyList(), hoy).dosis)
        }
    }

    // --- Avisos (HU-08 / HU-10) ---

    @Test fun sinHistorialNoHayAvisosDeUnAdulto() {
        // Un adulto sin historial "requiere revisión": no se inventan fechas ni avisos.
        assertTrue(CalculadoraAvisos.calcular(listOf(luna), emptyList(), hoy, 15).isEmpty())
    }

    @Test fun cachorroPendienteGeneraAvisosPendientes() {
        val cachorro = luna.copy(nacimiento = hoy.minusWeeks(10))
        val avisos = CalculadoraAvisos.calcular(listOf(cachorro), emptyList(), hoy, 15)
        assertTrue(avisos.isNotEmpty())
        assertTrue(avisos.all { it.tipo == TipoAviso.PENDIENTE })
        assertEquals(avisos.sortedBy { it.fechaObjetivo }, avisos) // ordenados por fecha
    }

    @Test fun refuerzoQueVenceEnDiezDiasGeneraAvisoProximo() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(12).plusDays(10)))
        val avisos = CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15)
        val rabia = avisos.single { it.vacunaId == "perro_rabia" }
        assertEquals(TipoAviso.PROXIMA, rabia.tipo)
        assertEquals("Luna: vacuna próxima", rabia.titulo)
    }

    @Test fun laAnticipacionConfigurableCambiaQueSeConsideraProximo() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(12).plusDays(20)))
        assertTrue(CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15).none { it.vacunaId == "perro_rabia" })
        assertTrue(CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 30).any { it.vacunaId == "perro_rabia" })
    }

    @Test fun lasVacunasNoEsencialesNuncaAvisan() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_bordetella", hoy.minusMonths(12).minusDays(5)))
        assertTrue(CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15).none { it.vacunaId == "perro_bordetella" })
    }

    @Test fun cadaMascotaTieneSusPropiosAvisos() {
        val apps = listOf(
            VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(13)),
            VacunaAplicada("a2", "m2", "gato_rabia", hoy.minusMonths(13)),
        )
        val avisos = CalculadoraAvisos.calcular(listOf(luna, michi), apps, hoy, 15)
        assertEquals(setOf("Luna", "Michi"), avisos.map { it.mascotaNombre }.toSet())
    }

    @Test fun unAvisoNoSeRepiteSiNoCambia() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(13)))
        val avisos = CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15)
        val primera = CalculadoraAvisos.nuevos(avisos, emptySet())
        assertTrue(primera.isNotEmpty())
        val enviados = CalculadoraAvisos.registroActualizado(avisos, emptySet(), primera.map { it.clave }.toSet())
        assertTrue(CalculadoraAvisos.nuevos(avisos, enviados).isEmpty())
        // al día siguiente el aviso pendiente es el mismo (misma fecha objetivo): sigue sin repetirse
        val manana = CalculadoraAvisos.calcular(listOf(luna), apps, hoy.plusDays(1), 15)
        assertTrue(CalculadoraAvisos.nuevos(manana, enviados).isEmpty())
    }

    @Test fun alRegistrarLaDosisElAvisoViejoSeOlvidaYElNuevoEsNuevo() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(13)))
        val avisos = CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15)
        val enviados = CalculadoraAvisos.registroActualizado(avisos, emptySet(), avisos.map { it.clave }.toSet())
        // se aplica la dosis hoy: desaparece el aviso y el registro se limpia
        val apps2 = apps + VacunaAplicada("a2", "m1", "perro_rabia", hoy)
        val avisos2 = CalculadoraAvisos.calcular(listOf(luna), apps2, hoy, 15)
        assertTrue(avisos2.none { it.vacunaId == "perro_rabia" })
        assertTrue(CalculadoraAvisos.registroActualizado(avisos2, enviados, emptySet()).none { it.contains("perro_rabia") })
    }

    @Test fun elTextoDelAvisoIdentificaMascotaVacunaYFecha() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", hoy.minusMonths(13)))
        val a = CalculadoraAvisos.calcular(listOf(luna), apps, hoy, 15).single { it.vacunaId == "perro_rabia" }
        assertTrue(a.titulo.contains("Luna"))
        assertTrue(a.texto.contains("Antirrábica"))
        assertTrue(a.texto.contains("/"))
    }

    // --- Compartir ---

    @Test fun elTextoParaCompartirIncluyeDatosVacunasYAdvertencia() {
        val apps = listOf(VacunaAplicada("a1", "m1", "perro_rabia", LocalDate.of(2026, 1, 5), dosis = 2, clinica = "Clínica Huellas"))
        val estados = MotorVacunas.estados(luna, apps, hoy)
        val t = textoCartilla(luna, apps, estados, hoy)
        assertTrue(t.contains("Luna"))
        assertTrue(t.contains("Antirrábica – 05/01/2026 (dosis 2, Clínica Huellas)"))
        assertTrue(t.contains("Por revisar"))
        assertTrue(t.contains("No sustituye al médico veterinario"))
    }

    @Test fun sinRegistrosElTextoLoDiceSinInventarNada() {
        val t = textoCartilla(luna, emptyList(), MotorVacunas.estados(luna, emptyList(), hoy), hoy)
        assertTrue(t.contains("Sin registros"))
    }

    @Test fun elTextoNoMezclaLasDosisDeOtraMascota() {
        val ajena = VacunaAplicada("a9", "m2", "gato_rabia", LocalDate.of(2026, 2, 2))
        val t = textoCartilla(luna, listOf(ajena), MotorVacunas.estados(luna, listOf(ajena), hoy), hoy)
        assertFalse(t.contains("02/02/2026"))
    }
}
