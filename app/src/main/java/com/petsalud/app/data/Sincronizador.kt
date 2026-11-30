package com.petsalud.app.data

import com.petsalud.app.data.nube.NubeDatos
import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.PoliticaSync
import com.petsalud.app.domain.ResumenSync
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Une el teléfono (Room) con la nube. La decisión de QUÉ hacer vive en [PoliticaSync] (pura y
 * probada); esta clase solo lee ambos lados, pide el plan y lo ejecuta.
 */
class Sincronizador(
    private val repositorio: MascotasRepository,
    private val nube: NubeDatos,
) {
    /** Evita que dos sincronizaciones (p. ej. dos guardados seguidos) se pisen entre sí. */
    private val candado = Mutex()

    /** Cuántas mascotas hay en cada lado, para decidir si hay que preguntar al usuario. */
    suspend fun resumen(uid: String): ResumenSync {
        val remoto = nube.leer(uid)
        return PoliticaSync.resumen(repositorio.todasLasMascotas(), remoto.mascotas)
    }

    suspend fun ejecutar(uid: String, estrategia: EstrategiaSync) = candado.withLock {
        val localM = repositorio.todasLasMascotas()
        val localA = repositorio.todasLasAplicaciones()
        val remoto = nube.leer(uid)

        val planM = PoliticaSync.planificar(localM, remoto.mascotas, estrategia)
        val mascotasFinales = PoliticaSync.estadoLocalFinal(localM, planM)
        var planA = PoliticaSync.planificar(localA, remoto.aplicaciones, estrategia)

        // Las dosis de mascotas eliminadas se borran en los dos lados y no se traen de vuelta.
        val eliminadas = mascotasFinales.filter { it.eliminada }.map { it.id }.toSet()
        planA = PoliticaSync.depurarAplicaciones(planA, localA, remoto.aplicaciones, eliminadas)

        // Una dosis solo puede existir junto a su mascota (llave foránea): se descartan las huérfanas.
        val idsLocalesFinales = mascotasFinales.map { it.id }.toSet()
        planA = planA.copy(guardarEnLocal = planA.guardarEnLocal.filter { it.mascotaId in idsLocalesFinales })

        // Primero la nube: si falla (sin internet) no se toca nada del teléfono y los dos lados siguen coherentes.
        nube.aplicar(uid, planM, planA)
        repositorio.aplicarPlanLocal(planM, planA)
    }
}
