package com.petsalud.app

import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.PlanSync
import com.petsalud.app.domain.PoliticaSync
import com.petsalud.app.domain.Sincronizable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SincronizacionTest {
    private data class Reg(override val id: String, override val actualizadoEn: Long, val dato: String = "") : Sincronizable

    private val luna = Reg("luna", 10, "local")
    private val max = Reg("max", 10, "nube")

    @Test fun combinarUneLosDosLadosSinBorrarNada() {
        val plan = PoliticaSync.planificar(listOf(luna), listOf(max), EstrategiaSync.COMBINAR)
        assertEquals(listOf(max), plan.guardarEnLocal)
        assertEquals(listOf(luna), plan.subirANube)
        assertTrue(plan.borrarDeLocal.isEmpty())
        assertTrue(plan.borrarDeNube.isEmpty())
    }

    @Test fun combinarConElMismoIdGanaElMasReciente() {
        val local = Reg("a", 5, "viejo")
        val nube = Reg("a", 9, "nuevo")
        val plan = PoliticaSync.planificar(listOf(local), listOf(nube), EstrategiaSync.COMBINAR)
        assertEquals(listOf(nube), plan.guardarEnLocal)
        assertTrue(plan.subirANube.isEmpty())

        val inverso = PoliticaSync.planificar(listOf(nube), listOf(local), EstrategiaSync.COMBINAR)
        assertTrue(inverso.guardarEnLocal.isEmpty())
        assertEquals(listOf(nube), inverso.subirANube)
    }

    @Test fun combinarRegistrosIgualesNoHaceNada() {
        val plan = PoliticaSync.planificar(listOf(luna), listOf(luna), EstrategiaSync.COMBINAR)
        assertTrue(plan.sinCambios)
    }

    @Test fun combinarEsIdempotente() {
        val p1 = PoliticaSync.planificar(listOf(luna), listOf(max), EstrategiaSync.COMBINAR)
        val local2 = listOf(luna) + p1.guardarEnLocal
        val nube2 = listOf(max) + p1.subirANube
        assertTrue(PoliticaSync.planificar(local2, nube2, EstrategiaSync.COMBINAR).sinCambios)
    }

    @Test fun reemplazarLocalConNubeDejaElTelefonoIgualQueLaNube() {
        val plan = PoliticaSync.planificar(listOf(luna), listOf(max), EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE)
        assertEquals(listOf(max), plan.guardarEnLocal)
        assertEquals(setOf("luna"), plan.borrarDeLocal)
        assertTrue(plan.subirANube.isEmpty() && plan.borrarDeNube.isEmpty())
    }

    @Test fun reemplazarNubeConLocalDejaLaNubeIgualQueElTelefono() {
        val plan = PoliticaSync.planificar(listOf(luna), listOf(max), EstrategiaSync.REEMPLAZAR_NUBE_CON_LOCAL)
        assertEquals(listOf(luna), plan.subirANube)
        assertEquals(setOf("max"), plan.borrarDeNube)
        assertTrue(plan.guardarEnLocal.isEmpty() && plan.borrarDeLocal.isEmpty())
    }

    @Test fun reemplazarConLadoVacioBorraTodoElOtro() {
        val plan = PoliticaSync.planificar(listOf(luna), emptyList(), EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE)
        assertEquals(setOf("luna"), plan.borrarDeLocal)
    }

    @Test fun soloPreguntaCuandoHayDatosEnAmbosLados() {
        assertTrue(PoliticaSync.resumen(listOf(luna), listOf(max)).hayConflicto)
        assertFalse(PoliticaSync.resumen(listOf(luna), emptyList()).hayConflicto)
        assertFalse(PoliticaSync.resumen(emptyList<Reg>(), listOf(max)).hayConflicto)
    }

    @Test fun soloLasEstrategiasQueBorranPidenConfirmacion() {
        assertFalse(EstrategiaSync.COMBINAR.borraDatos)
        assertTrue(EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE.borraDatos)
        assertTrue(EstrategiaSync.REEMPLAZAR_NUBE_CON_LOCAL.borraDatos)
    }
}

/** Eliminación de mascotas: la lápida viaja y las dosis se depuran en los dos lados. */
class SincronizacionEliminacionTest {
    private val hoy = java.time.LocalDate.of(2026, 11, 19)

    private fun mascota(id: String, ts: Long, eliminada: Boolean = false) = com.petsalud.app.domain.Mascota(
        id, if (eliminada) "" else id, com.petsalud.app.domain.Especie.PERRO, com.petsalud.app.domain.Sexo.HEMBRA,
        hoy.minusYears(1), false, actualizadoEn = ts, eliminada = eliminada,
    )

    private fun dosis(id: String, mascotaId: String) =
        com.petsalud.app.domain.VacunaAplicada(id, mascotaId, "perro_rabia", hoy.minusDays(30), actualizadoEn = 1)

    @Test fun laLapidaMasRecienteGanaYSeSubeALaNube() {
        val local = listOf(mascota("luna", ts = 20, eliminada = true))
        val nube = listOf(mascota("luna", ts = 10))
        val plan = PoliticaSync.planificar(local, nube, EstrategiaSync.COMBINAR)
        assertTrue(plan.guardarEnLocal.isEmpty())
        assertEquals(listOf("luna"), plan.subirANube.map { it.id })
        assertTrue(plan.subirANube.single().eliminada)
    }

    @Test fun unaLapidaDeLaNubeBorraLaMascotaDeEsteTelefono() {
        val local = listOf(mascota("luna", ts = 10))
        val nube = listOf(mascota("luna", ts = 20, eliminada = true))
        val plan = PoliticaSync.planificar(local, nube, EstrategiaSync.COMBINAR)
        assertTrue(plan.guardarEnLocal.single().eliminada)
    }

    @Test fun lasDosisDeUnaMascotaEliminadaSeBorranEnAmbosLadosYNoSeTraen() {
        val planVacio = PlanSync<com.petsalud.app.domain.VacunaAplicada>(emptyList(), emptySet(), emptyList(), emptySet())
        val locales = listOf(dosis("d1", "luna"), dosis("d2", "max"))
        val remotas = listOf(dosis("d3", "luna"), dosis("d4", "max"))
        val plan = planVacio.copy(guardarEnLocal = listOf(remotas[0], remotas[1]), subirANube = listOf(locales[0]))
        val depurado = PoliticaSync.depurarAplicaciones(plan, locales, remotas, setOf("luna"))
        assertEquals(listOf("d4"), depurado.guardarEnLocal.map { it.id })
        assertTrue(depurado.subirANube.isEmpty())
        assertEquals(setOf("d1"), depurado.borrarDeLocal)
        assertEquals(setOf("d3"), depurado.borrarDeNube)
    }

    @Test fun elResumenNoCuentaLasMascotasEliminadas() {
        val local = listOf(mascota("luna", 1, eliminada = true), mascota("max", 1))
        val nube = listOf(mascota("zeus", 1, eliminada = true))
        val r = PoliticaSync.resumen(local, nube)
        assertEquals(1, r.enLocal)
        assertEquals(0, r.enNube)
        assertFalse(r.hayConflicto) // solo hay datos visibles de un lado: no se pregunta
    }

    @Test fun estadoLocalFinalAplicaElPlan() {
        val local = listOf(mascota("a", 1), mascota("b", 1))
        val nube = listOf(mascota("b", 5, eliminada = true), mascota("c", 1))
        val plan = PoliticaSync.planificar(local, nube, EstrategiaSync.COMBINAR)
        val final = PoliticaSync.estadoLocalFinal(local, plan).associateBy { it.id }
        assertEquals(setOf("a", "b", "c"), final.keys)
        assertTrue(final.getValue("b").eliminada)
    }

    @Test fun reemplazarLocalConNubeYaNoTraeDosisDeEliminadas() {
        val localM = listOf(mascota("luna", 1))
        val nubeM = listOf(mascota("luna", 9, eliminada = true))
        val planM = PoliticaSync.planificar(localM, nubeM, EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE)
        val eliminadas = PoliticaSync.estadoLocalFinal(localM, planM).filter { it.eliminada }.map { it.id }.toSet()
        assertEquals(setOf("luna"), eliminadas)
    }
}
