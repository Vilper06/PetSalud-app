package com.petsalud.app.data.nube

import android.util.Log
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** Archivo de la app con los puntos de vacunación gratuita verificados en fuentes oficiales. */
const val ARCHIVO_CAMPANAS_OFICIALES = "campanas_oficiales.json"

/**
 * Campañas reales: las del archivo [ARCHIVO_CAMPANAS_OFICIALES] (funcionan sin internet) más las que el equipo
 * agregue en Firestore ([remota]). Si no hay ninguna vigente, la lista queda vacía: nunca se inventan datos.
 */
class CampanasOficiales(
    private val leer: () -> String,
    private val remota: FuenteCampanas? = null,
) : FuenteCampanas {
    override suspend fun activas(hoy: LocalDate): List<Campana> {
        val propias = try {
            campanasDeJson(leer())
        } catch (e: Exception) {
            // Un archivo ausente o roto no debe cerrar la app; se verá como "sin campañas".
            runCatching { Log.w("PetSalud", "Campañas oficiales: ${e.javaClass.simpleName}") } // en la JVM no hay Log
            emptyList()
        }
        val nube = try {
            remota?.activas(hoy).orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        return combinarCampanas(propias, nube, hoy)
    }
}

/** Une ambas listas sin repetir id (gana la de la nube, que es la más reciente) y quita las terminadas. */
fun combinarCampanas(propias: List<Campana>, nube: List<Campana>, hoy: LocalDate): List<Campana> =
    (nube + propias)
        .distinctBy { it.id }
        .filter { !it.fin.isBefore(hoy) }
        .sortedWith(compareBy({ it.inicio }, { it.nombre }))

/**
 * Lee `{"campanas": [ ... ]}` con los campos de [Campana]. Usa las mismas reglas que Firestore ([campanaDe]):
 * una entrada incompleta o mal escrita se ignora.
 */
fun campanasDeJson(texto: String): List<Campana> {
    val lista = Json.parseToJsonElement(texto).jsonObject["campanas"] as? JsonArray ?: return emptyList()
    return lista.mapNotNull { elemento ->
        val objeto = elemento as? JsonObject ?: return@mapNotNull null
        val id = (objeto["id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        campanaDe(id, objeto.mapValues { (_, v) -> valorDe(v) })
    }
}

private fun valorDe(elemento: JsonElement): Any? = when {
    elemento is JsonNull -> null
    elemento is JsonArray -> elemento.map { valorDe(it) }
    elemento is JsonPrimitive && elemento.isString -> elemento.content
    elemento is JsonPrimitive -> elemento.booleanOrNull ?: elemento.longOrNull ?: elemento.doubleOrNull
    else -> null
}
