package com.petsalud.app.domain

import com.petsalud.app.data.nube.Campana
import java.time.LocalDateTime
import kotlin.math.ceil

// Lógica pura de la hoja tipo "viaje" del mapa. Sin Android: se prueba en la JVM.

/** Los tres tipos de pin que pinta el mapa (con iconos distintos). */
enum class TipoMarcador { VETERINARIA, CAMPAÑA, UBICACION }

/** Un punto común para los dos proveedores de mapa (MapLibre y Google). */
data class PuntoMapa(
    val id: String,
    val lat: Double,
    val lng: Double,
    val nombre: String,
    val tipo: TipoMarcador,
)

fun puntoDe(v: Veterinaria): PuntoMapa? = v.lat?.let { la ->
    v.lng?.let { lo -> PuntoMapa("v-${v.id}", la, lo, v.nombre, TipoMarcador.VETERINARIA) }
}

fun puntoDe(c: Campana): PuntoMapa = PuntoMapa("c-${c.id}", c.lat, c.lng, c.nombre, TipoMarcador.CAMPAÑA)

/**
 * Campañas ya visibles por especie y vigencia que caen dentro del radio. Si no hay centro, se devuelven todas:
 * la distancia se desconoce y la interfaz lo dice en lugar de inventarla.
 */
fun campanasEnRadio(cercanas: List<CampanaCercana>, radioKm: Int): List<CampanaCercana> =
    cercanas.filter { it.distanciaKm == null || it.distanciaKm <= radioKm }

/** Minutos aproximados, hacia arriba, a 5 km/h caminando y a 25 km/h en auto urbano. */
fun minutosAProximados(distanciaKm: Double, enAuto: Boolean): Int? {
    if (!distanciaKm.isFinite() || distanciaKm < 0.0) return null
    val velocidad = if (enAuto) 25.0 else 5.0
    return ceil(distanciaKm / velocidad * 60).toInt().coerceAtLeast(1)
}

/** Texto corto de la tarjeta: distancia real y tiempos orientativos, nunca un tiempo inventado. */
fun textoViaje(distanciaKm: Double?): String? {
    if (distanciaKm == null) return null
    val distancia = kilometrosTexto(distanciaKm)
    val aPie = minutosAProximados(distanciaKm, false)
    val enAuto = minutosAProximados(distanciaKm, true)
    return listOfNotNull(
        distancia,
        aPie?.let { "≈$it min a pie" },
        enAuto?.let { "≈$it min en auto" },
    ).joinToString(" · ")
}

/** Kilómetros o metros, con el mismo formato en lista, hoja y detalle. */
fun kilometrosTexto(km: Double): String =
    if (km < 1) "${(km * 1000).toInt()} m" else String.format(java.util.Locale.US, "%.1f km", km)

private val DIAS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
private val TRAMO = Regex("""([01]?\d|2[0-4]):([0-5]\d)-([01]?\d|2[0-4]):([0-5]\d)""")

/**
 * Estado de apertura según `opening_hours` de OpenStreetMap. Entiende el formato común ("24/7", "Mo-Fr
 * 09:00-14:00,16:00-19:00; Sa,Su off"). Si alguna regla tiene algo que no entiende (festivos con horario, meses,
 * "24:00" mal puesto, texto libre…) devuelve null: es mejor no decir nada que afirmar algo falso.
 */
fun estadoApertura(horario: String?, ahora: LocalDateTime): String? {
    val texto = horario?.trim().takeUnless { it.isNullOrBlank() } ?: return null
    if (texto == "24/7") return "Abierto las 24 horas"
    val hoy = ahora.dayOfWeek.value - 1
    val minuto = ahora.hour * 60 + ahora.minute
    var respuesta: String? = null
    var tramosDeAyer = emptyList<IntRange>()
    var tramosDeHoy: List<IntRange>? = null
    var hayRegla = false
    for (regla in texto.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
        // Los festivos no se conocen: "PH off" se ignora; cualquier otra cosa con PH no se interpreta.
        if (regla.equals("PH off", true) || regla.equals("PH closed", true)) continue
        val empiezaConDia = DIAS.any { regla.startsWith(it) }
        val dias = if (empiezaConDia) diasDe(regla.substringBefore(' ')) ?: return null else (0..6).toSet()
        val horas = if (empiezaConDia) regla.substringAfter(' ', "").trim() else regla
        val tramos = if (horas.equals("off", true) || horas.equals("closed", true)) {
            emptyList()
        } else {
            horas.split(',').map { minutosDe(it.trim()) ?: return null }
        }
        hayRegla = true
        // Como en OpenStreetMap, una regla posterior sustituye a las anteriores para sus días.
        if (hoy in dias) tramosDeHoy = tramos
        if ((hoy + 6) % 7 in dias) tramosDeAyer = tramos
    }
    if (!hayRegla) return null
    // Un tramo que cruza la medianoche termina después de 1440.
    val abierto = tramosDeHoy.orEmpty().any { minuto in it } || tramosDeAyer.any { minuto + 1440 in it }
    respuesta = if (abierto) "Abierto" else "Cerrado"
    return respuesta
}

/** "Mo", "Mo-Fr", "Sa,Su" o combinaciones; null si no se reconoce. */
private fun diasDe(texto: String): Set<Int>? {
    val dias = mutableSetOf<Int>()
    for (parte in texto.split(',')) {
        val extremos = parte.split('-').map { DIAS.indexOf(it) }
        if (extremos.size > 2 || extremos.any { it < 0 }) return null
        val desde = extremos.first()
        val hasta = extremos.last()
        var d = desde
        while (true) {
            dias.add(d)
            if (d == hasta) break
            d = (d + 1) % 7
        }
    }
    return dias
}

/** "09:00-18:00" en minutos (fin excluido); si cruza la medianoche, el fin pasa de 1440. */
private fun minutosDe(tramo: String): IntRange? {
    val m = TRAMO.matchEntire(tramo) ?: return null
    val (h1, m1, h2, m2) = m.destructured
    val inicio = h1.toInt() * 60 + m1.toInt()
    var fin = h2.toInt() * 60 + m2.toInt()
    if (inicio >= 1440 || fin > 1440) return null
    if (fin <= inicio) fin += 1440
    return inicio until fin
}
