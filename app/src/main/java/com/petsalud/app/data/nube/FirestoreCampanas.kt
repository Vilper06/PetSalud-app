package com.petsalud.app.data.nube

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.petsalud.app.domain.Especie
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Campañas de la colección "campanas" (solo lectura; el equipo las da de alta en la consola). Si no hay
 * ninguna vigente, o no se pueden leer, devuelve la lista vacía.
 */
class FirestoreCampanas(
    private val bd: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : FuenteCampanas {
    override suspend fun activas(hoy: LocalDate): List<Campana> {
        return try {
            withTimeout(10_000) { bd.collection("campanas").get().await() }
                .documents.mapNotNull { campanaDe(it.id, it.data.orEmpty()) }
                .filter { !it.fin.isBefore(hoy) }
        } catch (e: TimeoutCancellationException) {
            emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PetSalud", "Campañas: ${e.javaClass.simpleName}")
            emptyList()
        }
    }
}

/** Un documento de "campanas"; null si le falta algo obligatorio o está mal escrito. */
fun campanaDe(id: String, datos: Map<String, Any?>): Campana? {
    fun texto(clave: String) = (datos[clave] as? String)?.trim()?.takeIf { it.isNotEmpty() }
    fun numero(clave: String) = (datos[clave] as? Number)?.toDouble()
    fun fecha(clave: String) = texto(clave)?.let {
        try {
            LocalDate.parse(it)
        } catch (e: DateTimeParseException) {
            null
        }
    }
    val especies = (datos["especies"] as? List<*>).orEmpty()
        .mapNotNull { valor -> Especie.entries.firstOrNull { it.name.equals(valor as? String, ignoreCase = true) } }
        .toSet()
    val inicio = fecha("inicio") ?: return null
    val fin = fecha("fin") ?: return null
    val lat = numero("lat") ?: return null
    val lng = numero("lng") ?: return null
    if (especies.isEmpty() || fin.isBefore(inicio) || lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return Campana(
        id = id,
        nombre = texto("nombre") ?: return null,
        especies = especies,
        inicio = inicio,
        fin = fin,
        horario = texto("horario"),
        direccion = texto("direccion") ?: return null,
        lat = lat,
        lng = lng,
        requisitos = texto("requisitos"),
        responsable = texto("responsable") ?: return null,
        fuente = texto("fuente") ?: return null,
        // Sin la marca explícita no se considera verificada (y por tanto no se avisa).
        verificada = datos["verificada"] == true,
        actualizadoEn = (datos["actualizadoEn"] as? Number)?.toLong() ?: 0L,
    )
}
