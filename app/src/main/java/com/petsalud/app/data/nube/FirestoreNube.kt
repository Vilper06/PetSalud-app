package com.petsalud.app.data.nube

import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.PlanSync
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.LocalDate
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Copia del usuario en Cloud Firestore: usuarios/{uid}/mascotas/{id} y usuarios/{uid}/vacunas_aplicadas/{id}.
 * Firestore guarda además un caché local, así que leer y escribir funciona sin internet (ubicuidad);
 * las escrituras quedan en cola y se envían solas al volver la conexión.
 */
class FirestoreNube(private val bd: FirebaseFirestore = FirebaseFirestore.getInstance()) : NubeDatos {

    private fun mascotas(uid: String): CollectionReference = bd.collection("usuarios").document(uid).collection("mascotas")
    private fun aplicaciones(uid: String): CollectionReference = bd.collection("usuarios").document(uid).collection("vacunas_aplicadas")

    override suspend fun leer(uid: String): DatosNube = traducir {
        val m = mascotas(uid).get().await().documents.mapNotNull { it.aMascota() }
        val a = aplicaciones(uid).get().await().documents.mapNotNull { it.aAplicacion() }
        DatosNube(m, a)
    }

    override suspend fun aplicar(uid: String, mascotas: PlanSync<Mascota>, aplicaciones: PlanSync<VacunaAplicada>) {
        if (mascotas.subirANube.isEmpty() && mascotas.borrarDeNube.isEmpty() &&
            aplicaciones.subirANube.isEmpty() && aplicaciones.borrarDeNube.isEmpty()
        ) return
        // Un lote es atómico: o se aplica todo o nada. Un lote admite hasta 500 operaciones.
        val operaciones = mascotas.subirANube.size + mascotas.borrarDeNube.size +
            aplicaciones.subirANube.size + aplicaciones.borrarDeNube.size
        require(operaciones <= 500) { "Demasiados cambios para un solo lote" }
        traducir {
            val lote = bd.batch()
            aplicaciones.borrarDeNube.forEach { lote.delete(aplicaciones(uid).document(it)) }
            mascotas.borrarDeNube.forEach { lote.delete(mascotas(uid).document(it)) }
            mascotas.subirANube.forEach { lote.set(mascotas(uid).document(it.id), it.aMapa()) }
            aplicaciones.subirANube.forEach { lote.set(aplicaciones(uid).document(it.id), it.aMapa()) }
            // Sin conexión el lote queda en cola y la tarea no termina; por eso hay un tope de espera.
            withTimeout(TIEMPO_MAXIMO_MS) { lote.commit().await() }
        }
    }

    private suspend fun <T> traducir(bloque: suspend () -> T): T = try {
        bloque()
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        throw ErrorNube("Sin conexión: los cambios se enviarán cuando vuelva internet.", e)
    } catch (e: FirebaseNetworkException) {
        throw ErrorNube("Sin conexión. Revisa tu internet e inténtalo de nuevo.", e)
    } catch (e: FirebaseFirestoreException) {
        throw ErrorNube(
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "No tienes permiso para guardar en la nube. Revisa las reglas de Firestore."
            } else {
                "No se pudo sincronizar con la nube (${e.code})."
            },
            e,
        )
    }

    private companion object {
        const val TIEMPO_MAXIMO_MS = 15_000L
    }
}

private fun Mascota.aMapa(): Map<String, Any?> = mapOf(
    "nombre" to nombre,
    "especie" to especie.name,
    "sexo" to sexo.name,
    "nacimientoDia" to nacimiento.toEpochDay(),
    "nacimientoAproximado" to nacimientoAproximado,
    "pesoKg" to pesoKg,
    "raza" to raza,
    "notas" to notas,
    "microchip" to microchip,
    "esterilizada" to esterilizada,
    "recordatorios" to recordatorios,
    "actualizadoEn" to actualizadoEn,
    "eliminada" to eliminada,
)

private fun VacunaAplicada.aMapa(): Map<String, Any?> = mapOf(
    "mascotaId" to mascotaId,
    "vacunaId" to vacunaId,
    "fechaDia" to fecha.toEpochDay(),
    "dosis" to dosis?.toLong(),
    "lote" to lote,
    "clinica" to clinica,
    "observaciones" to observaciones,
    "creadaEn" to creadaEn,
    "corregidaEn" to corregidaEn,
    "actualizadoEn" to actualizadoEn,
)

/** Si un documento está dañado o incompleto se ignora en vez de romper toda la sincronización. */
private fun DocumentSnapshot.aMascota(): Mascota? = runCatching {
    Mascota(
        id = id,
        nombre = getString("nombre")!!,
        especie = Especie.valueOf(getString("especie")!!),
        sexo = Sexo.valueOf(getString("sexo")!!),
        nacimiento = LocalDate.ofEpochDay(getLong("nacimientoDia")!!),
        nacimientoAproximado = getBoolean("nacimientoAproximado") ?: false,
        pesoKg = getDouble("pesoKg"),
        // Documentos anteriores a la versión 3 no tienen estos campos: se leen como null.
        raza = getString("raza"),
        notas = getString("notas"),
        // Versión 4: si el documento es anterior, toma el valor por defecto (sin microchip, recordatorios activos).
        microchip = getString("microchip"),
        esterilizada = getBoolean("esterilizada"),
        recordatorios = getBoolean("recordatorios") ?: true,
        actualizadoEn = getLong("actualizadoEn") ?: 0L,
        eliminada = getBoolean("eliminada") ?: false,
    )
}.getOrNull()

private fun DocumentSnapshot.aAplicacion(): VacunaAplicada? = runCatching {
    VacunaAplicada(
        id = id,
        mascotaId = getString("mascotaId")!!,
        vacunaId = getString("vacunaId")!!,
        fecha = LocalDate.ofEpochDay(getLong("fechaDia")!!),
        dosis = getLong("dosis")?.toInt(),
        lote = getString("lote"),
        clinica = getString("clinica"),
        observaciones = getString("observaciones"),
        creadaEn = getLong("creadaEn"),
        corregidaEn = getLong("corregidaEn"),
        actualizadoEn = getLong("actualizadoEn") ?: 0L,
    )
}.getOrNull()
