package com.petsalud.app.domain

/** Un registro que puede viajar entre el teléfono y la nube. */
interface Sincronizable {
    val id: String
    val actualizadoEn: Long

    /**
     * Marca de borrado ("lápida"): una mascota eliminada no se quita de la tabla, se marca, para que
     * la eliminación viaje a la nube y a los otros dispositivos en vez de que la mascota reaparezca.
     */
    val eliminada: Boolean get() = false
}

/** Las tres opciones que elige el usuario cuando hay datos en el teléfono y en la nube. */
enum class EstrategiaSync(val titulo: String) {
    COMBINAR("Combinar el teléfono con la nube"),
    REEMPLAZAR_LOCAL_CON_NUBE("Reemplazar lo del teléfono con la nube"),
    REEMPLAZAR_NUBE_CON_LOCAL("Reemplazar la nube con lo del teléfono"),
    ;

    /** Estas dos borran información de un lado, así que piden confirmación. */
    val borraDatos: Boolean get() = this != COMBINAR
}

/** Qué hay que hacer en cada lado para ejecutar una estrategia. */
data class PlanSync<T : Sincronizable>(
    val guardarEnLocal: List<T>,
    val borrarDeLocal: Set<String>,
    val subirANube: List<T>,
    val borrarDeNube: Set<String>,
) {
    val sinCambios: Boolean
        get() = guardarEnLocal.isEmpty() && borrarDeLocal.isEmpty() && subirANube.isEmpty() && borrarDeNube.isEmpty()
}

/** Cuántos registros hay de cada lado; se muestra en el aviso antes de elegir. */
data class ResumenSync(val enLocal: Int, val enNube: Int) {
    /** Solo hay que preguntar cuando existen datos en los dos lados. */
    val hayConflicto: Boolean get() = enLocal > 0 && enNube > 0
}

object PoliticaSync {
    /** Cuenta solo lo que el usuario ve: las eliminadas (lápidas) no cuentan. */
    fun resumen(local: List<Sincronizable>, nube: List<Sincronizable>) =
        ResumenSync(local.count { !it.eliminada }, nube.count { !it.eliminada })

    /**
     * Calcula el plan sin tocar nada (lógica pura, probada en la JVM).
     * - COMBINAR: unión por id; si un registro está en ambos lados gana el más reciente. No borra nada.
     * - REEMPLAZAR_LOCAL_CON_NUBE: el teléfono queda igual que la nube.
     * - REEMPLAZAR_NUBE_CON_LOCAL: la nube queda igual que el teléfono.
     */
    fun <T : Sincronizable> planificar(local: List<T>, nube: List<T>, estrategia: EstrategiaSync): PlanSync<T> {
        val localPorId = local.associateBy { it.id }
        val nubePorId = nube.associateBy { it.id }
        return when (estrategia) {
            EstrategiaSync.COMBINAR -> {
                val aLocal = nube.filter { n -> localPorId[n.id].let { it == null || n.actualizadoEn > it.actualizadoEn } }
                val aNube = local.filter { l -> nubePorId[l.id].let { it == null || l.actualizadoEn > it.actualizadoEn } }
                PlanSync(aLocal, emptySet(), aNube, emptySet())
            }
            EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE -> PlanSync(
                guardarEnLocal = nube.filter { n -> localPorId[n.id] != n },
                borrarDeLocal = localPorId.keys - nubePorId.keys,
                subirANube = emptyList(),
                borrarDeNube = emptySet(),
            )
            EstrategiaSync.REEMPLAZAR_NUBE_CON_LOCAL -> PlanSync(
                guardarEnLocal = emptyList(),
                borrarDeLocal = emptySet(),
                subirANube = local.filter { l -> nubePorId[l.id] != l },
                borrarDeNube = nubePorId.keys - localPorId.keys,
            )
        }
    }

    /** Cómo queda el teléfono después de ejecutar [plan]. */
    fun <T : Sincronizable> estadoLocalFinal(local: List<T>, plan: PlanSync<T>): List<T> =
        (local.filter { it.id !in plan.borrarDeLocal }.associateBy { it.id } + plan.guardarEnLocal.associateBy { it.id }).values.toList()

    /**
     * Las vacunas de una mascota eliminada se borran en los dos lados y nunca se vuelven a traer:
     * "eliminar" quita también la cartilla (HU-03 del documento de análisis).
     */
    fun depurarAplicaciones(
        plan: PlanSync<VacunaAplicada>,
        locales: List<VacunaAplicada>,
        remotas: List<VacunaAplicada>,
        mascotasEliminadas: Set<String>,
    ): PlanSync<VacunaAplicada> = plan.copy(
        guardarEnLocal = plan.guardarEnLocal.filter { it.mascotaId !in mascotasEliminadas },
        subirANube = plan.subirANube.filter { it.mascotaId !in mascotasEliminadas },
        borrarDeLocal = plan.borrarDeLocal + locales.filter { it.mascotaId in mascotasEliminadas }.map { it.id },
        borrarDeNube = plan.borrarDeNube + remotas.filter { it.mascotaId in mascotasEliminadas }.map { it.id },
    )
}
