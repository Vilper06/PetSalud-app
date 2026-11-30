package com.petsalud.app.data.mapa

import com.petsalud.app.domain.Veterinaria
import com.petsalud.app.domain.distanciaKm
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Veterinarias reales de OpenStreetMap por la API Overpass (gratis, licencia ODbL).
 * Los servidores públicos son lentos y compartidos: se consultan solo al pedirlo, con dos espejos y caché 24 h.
 */
class Overpass(private val carpeta: File, private val servidores: List<String> = ESPEJOS) {

    /** [deCache] indica que no se consultó la red; [vencida], que la red falló y se usa una copia vieja. */
    data class Resultado(val lista: List<Veterinaria>, val deCache: Boolean = false, val vencida: Boolean = false)

    suspend fun buscar(lat: Double, lng: Double, radioMetros: Int): Resultado = withContext(Dispatchers.IO) {
        // Redondear a 3 decimales (~100 m): no se envía la posición exacta y la caché sirve más veces.
        val la = redondear(lat)
        val lo = redondear(lng)
        val archivo = File(carpeta.apply { mkdirs() }, "vet_${la}_${lo}_$radioMetros.json")
        val copia = if (archivo.exists()) archivo.readText() else null
        if (copia != null && System.currentTimeMillis() - archivo.lastModified() < DIA_MS) {
            return@withContext Resultado(parsearOverpass(copia, lat, lng), deCache = true)
        }
        val consulta = consulta(la, lo, radioMetros)
        var ultimoError: IOException? = null
        // Un reintento: si el primer espejo falla se prueba el otro. Nunca se inventan resultados.
        repeat(2) { intento ->
            try {
                val cuerpo = pedir(servidores[intento % servidores.size], consulta)
                val lista = parsearOverpass(cuerpo, lat, lng)
                archivo.writeText(cuerpo)
                return@withContext Resultado(lista)
            } catch (e: IOException) {
                ultimoError = e
            }
        }
        if (copia != null) Resultado(parsearOverpass(copia, lat, lng), deCache = true, vencida = true)
        else throw IOException("No se pudo consultar los servidores de Overpass", ultimoError)
    }

    private fun pedir(servidor: String, consulta: String): String {
        val conexion = URL(servidor).openConnection() as HttpURLConnection
        try {
            conexion.requestMethod = "POST"
            conexion.connectTimeout = 10_000
            // La consulta pide timeout:25 al servidor, pero además hace cola: las respuestas buenas que se
            // midieron tardaban de 33 a 44 s, así que el teléfono espera más.
            conexion.readTimeout = 50_000
            conexion.doOutput = true
            conexion.setRequestProperty("User-Agent", AGENTE)
            conexion.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conexion.outputStream.use { it.write(("data=" + URLEncoder.encode(consulta, "UTF-8")).toByteArray()) }
            if (conexion.responseCode != 200) throw IOException("Overpass respondió ${conexion.responseCode}")
            return conexion.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conexion.disconnect()
        }
    }

    private fun redondear(v: Double) = String.format(Locale.US, "%.3f", v)

    companion object {
        /** Espejos públicos: si el primero falla se reintenta en el segundo. */
        val ESPEJOS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )
        private const val AGENTE = "PetSalud-escolar/1.0"
        private const val DIA_MS = 24L * 60 * 60 * 1000

        fun consulta(lat: String, lng: String, radioMetros: Int): String =
            "[out:json][timeout:25];nwr[\"amenity\"=\"veterinary\"](around:$radioMetros,$lat,$lng);out center tags 60;"
    }
}

/** Convierte la respuesta de Overpass en veterinarias ordenadas por distancia. Un JSON roto es un error de red. */
fun parsearOverpass(json: String, lat: Double, lng: Double): List<Veterinaria> {
    val elementos = try {
        Json.parseToJsonElement(json).jsonObject["elements"]?.jsonArray ?: throw IOException("Respuesta sin elementos")
    } catch (e: IllegalArgumentException) {
        throw IOException("Respuesta no válida", e)
    }
    return elementos.mapNotNull { elemento ->
        val o = elemento as? JsonObject ?: return@mapNotNull null
        val centro = o["center"] as? JsonObject
        val la = (o.texto("lat") ?: centro?.texto("lat"))?.toDoubleOrNull() ?: return@mapNotNull null
        val lo = (o.texto("lon") ?: centro?.texto("lon"))?.toDoubleOrNull() ?: return@mapNotNull null
        val etiquetas = o["tags"] as? JsonObject ?: JsonObject(emptyMap())
        val calle = listOfNotNull(etiquetas.texto("addr:street"), etiquetas.texto("addr:housenumber")).joinToString(" ")
        val direccion = listOf(calle, etiquetas.texto("addr:suburb").orEmpty(), etiquetas.texto("addr:postcode").orEmpty())
            .filter { it.isNotBlank() }.joinToString(", ")
        Veterinaria(
            id = "osm-${o.texto("type")}-${o.texto("id")}",
            nombre = etiquetas.texto("name") ?: "Veterinaria (sin nombre)",
            lat = la,
            lng = lo,
            direccion = direccion.ifBlank { null },
            horario = etiquetas.texto("opening_hours"),
            telefono = etiquetas.texto("phone") ?: etiquetas.texto("contact:phone"),
            whatsapp = etiquetas.texto("contact:whatsapp"),
            distanciaKm = (distanciaKm(lat, lng, la, lo) * 10).roundToInt() / 10.0,
        )
    }.sortedBy { it.distanciaKm }
}

private fun JsonObject.texto(clave: String): String? = (this[clave] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
