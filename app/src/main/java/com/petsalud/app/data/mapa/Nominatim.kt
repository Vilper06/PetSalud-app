package com.petsalud.app.data.mapa

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Un lugar encontrado por Geocoder o por Nominatim, ya con coordenadas reales. */
data class Lugar(val lat: Double, val lng: Double, val nombre: String)

/**
 * Segundo intento de búsqueda: Nominatim (OpenStreetMap), con México primero, User-Agent propio,
 * caché y como máximo una consulta por segundo (condición de uso del servicio público).
 */
class Nominatim(
    private val descargar: (String) -> String = ::descargarUrl,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val esperar: suspend (Long) -> Unit = { delay(it) },
) {
    private val cerrojo = Mutex()
    private val caché = LinkedHashMap<String, Lugar>()
    private var últimaConsulta = 0L

    suspend fun buscar(texto: String): Lugar? = withContext(Dispatchers.IO) {
        val clave = texto.trim().lowercase(Locale.ROOT)
        if (clave.isEmpty()) return@withContext null
        caché[clave]?.let { return@withContext it }
        cerrojo.withLock {
            caché[clave]?.let { return@withLock it }
            val restante = INTERVALO_MS - (reloj() - últimaConsulta)
            if (restante > 0) esperar(restante)
            últimaConsulta = reloj()
            val lugar = try {
                parsear(descargar(url(clave)))
            } catch (e: IOException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
            if (lugar != null) {
                caché[clave] = lugar
                if (caché.size > 100) caché.remove(caché.keys.first())
            }
            lugar
        }
    }

    companion object {
        private const val INTERVALO_MS = 1_000L
        private const val AGENTE = "PetSalud-escolar/1.0"

        fun url(texto: String): String =
            "https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=mx&q=" +
                URLEncoder.encode(texto.trim(), "UTF-8") + "&limit=1"

        /** El primer resultado con coordenadas; una respuesta sin ellos no es un lugar. */
        fun parsear(json: String): Lugar? {
            val elementos = Json.parseToJsonElement(json).jsonArray
            for (elemento in elementos) {
                val o = elemento.jsonObject
                val lat = (o["lat"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: continue
                val lng = (o["lon"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: continue
                val nombre = (o["display_name"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: textoGenerico(lat, lng)
                return Lugar(lat, lng, nombre)
            }
            return null
        }

        private fun textoGenerico(lat: Double, lng: Double) = "$lat, $lng"

        private fun descargarUrl(url: String): String {
            val conexion = URL(url).openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = "GET"
                conexion.connectTimeout = 10_000
                conexion.readTimeout = 15_000
                conexion.setRequestProperty("User-Agent", AGENTE)
                conexion.setRequestProperty("Accept", "application/json")
                if (conexion.responseCode != 200) throw IOException("Nominatim respondió ${conexion.responseCode}")
                return conexion.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conexion.disconnect()
            }
        }
    }
}

/** Geocoder del teléfono primero; si no responde, Nominatim. Nunca devuelve coordenadas inventadas. */
class Geocodificador(
    private val contexto: Context,
    private val nominatim: Nominatim = Nominatim(),
) {
    @Suppress("DEPRECATION")
    suspend fun buscar(texto: String): Lugar? {
        val consulta = texto.trim()
        if (consulta.isEmpty()) return null
        if (Geocoder.isPresent()) {
            val geo = Geocoder(contexto, Locale("es", "MX"))
            val conMxico = "$consulta, México"
            val direccion = try {
                withTimeoutOrNull(10_000) {
                    if (Build.VERSION.SDK_INT >= 33) suspendCancellableCoroutine { c ->
                        geo.getFromLocationName(conMxico, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(lista: MutableList<Address>) = c.resume(lista.firstOrNull())
                            override fun onError(error: String?) = c.resume(null)
                        })
                    } else withContext(Dispatchers.IO) { geo.getFromLocationName(conMxico, 1)?.firstOrNull() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (direccion != null) return Lugar(direccion.latitude, direccion.longitude, consulta)
        }
        return nominatim.buscar(consulta)
    }
}
