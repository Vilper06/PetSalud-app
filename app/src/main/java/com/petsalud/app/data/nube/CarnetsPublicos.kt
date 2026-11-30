package com.petsalud.app.data.nube

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.petsalud.app.contenedor
import com.petsalud.app.domain.CarnetPublicoLocal
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.caducidadCarnet
import com.petsalud.app.domain.datosPublicos
import com.petsalud.app.domain.generarIdCarnet
import com.petsalud.app.domain.huellaCarnet
import com.petsalud.app.domain.publicacionVigente
import com.petsalud.app.domain.urlCarnet
import java.util.Date
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/** Colección de Firestore de los carnets publicados (lectura pública por id; ver firestore.rules). */
const val COLECCION_CARNETS = "carnets"

/** Tiempo máximo de espera de Firestore. Sin red, la escritura queda en cola y aquí se da por fallida. */
private const val ESPERA_MS = 15_000L

/**
 * Publica el carnet en `carnets/{id}` para que el QR abra una página web.
 *
 * - El id es aleatorio y largo ([generarIdCarnet]); el carnet caduca a los 30 días ([caducidadCarnet]).
 * - Se publica con la sesión actual o, si no hay, con una sesión anónima ([FirebaseCuenta.uidParaPublicar]).
 * - Sin Firebase configurado, sin red o con la escritura rechazada, devuelve `Result.failure`: la UI muestra el QR de texto.
 * - El dueño solo se publica si [incluirDueno] es verdadero. Las notas nunca se publican.
 */
class CarnetsPublicos(private val contexto: Context) {

    /** La URL del carnet publicado ahora, con un id nuevo. */
    suspend fun publicar(
        carnet: DatosCarnet,
        incluirDueno: Boolean = false,
        ahora: Long = System.currentTimeMillis(),
    ): Result<String> = runCatching { publicarId(carnet, incluirDueno, ahora).url }

    /**
     * La URL para el QR. Reutiliza la publicación guardada de la mascota si sigue vigente y los datos no cambiaron
     * (misma huella); si no, publica otra y retira la anterior (sin esperar por ello).
     */
    suspend fun urlPara(
        carnet: DatosCarnet,
        incluirDueno: Boolean = false,
        ahora: Long = System.currentTimeMillis(),
    ): Result<String> = runCatching {
        val huella = huellaCarnet(datosPublicos(carnet, incluirDueno))
        val mascotaId = carnet.mascota.id
        val ajustes = contexto.contenedor.ajustes
        val previa = ajustes.carnetPublicoGuardado(mascotaId)
        publicacionVigente(previa, huella, ahora)?.let { vigente ->
            return@runCatching urlCarnet(projectId(), vigente.id)
        }
        val nuevo = publicarId(carnet, incluirDueno, ahora)
        ajustes.guardarCarnetPublico(mascotaId, CarnetPublicoLocal(nuevo.id, nuevo.caduca, huella))
        previa?.let { runCatching { retirar(it.id) } }
        nuevo.url
    }

    /** Retira un carnet publicado: lo borra de Firestore (solo lo puede hacer quien lo creó). */
    suspend fun retirar(id: String): Result<Unit> = runCatching {
        withTimeout(ESPERA_MS) {
            FirebaseFirestore.getInstance().collection(COLECCION_CARNETS).document(id).delete().await()
        }
        Unit
    }

    private suspend fun publicarId(carnet: DatosCarnet, incluirDueno: Boolean, ahora: Long): CarnetPublicado {
        val proyecto = projectId()
        val uid = uidParaPublicar()
        val id = generarIdCarnet()
        val caduca = caducidadCarnet(ahora)
        val documento = datosPublicos(carnet, incluirDueno) + mapOf(
            "creadoPor" to uid,
            "caduca" to Timestamp(Date(caduca)),
        )
        withTimeout(ESPERA_MS) {
            FirebaseFirestore.getInstance().collection(COLECCION_CARNETS).document(id).set(documento).await()
        }
        return CarnetPublicado(id = id, url = urlCarnet(proyecto, id), caduca = caduca)
    }

    /** El id del proyecto de Firebase: de él sale el dominio `<proyecto>.web.app`. */
    private fun projectId(): String =
        FirebaseApp.getInstance().options.projectId?.takeIf { it.isNotBlank() }
            ?: throw ErrorNube("Falta el identificador del proyecto de Firebase.")

    private suspend fun uidParaPublicar(): String {
        val cuenta = contexto.contenedor.cuenta as? FirebaseCuenta
            ?: throw ErrorNube("La publicación en línea necesita Firebase configurado.")
        return cuenta.uidParaPublicar()
    }
}

/** Un carnet publicado: su id, la URL del QR y la caducidad. */
data class CarnetPublicado(val id: String, val url: String, val caduca: Long)
