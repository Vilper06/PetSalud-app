package com.petsalud.app.domain

import com.petsalud.app.data.nube.Campana
import java.time.LocalDate
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Lógica pura (sin Android) de los avisos de campañas (HU-09). El Worker solo junta los datos y publica.

private const val RADIO_TIERRA_KM = 6371.0

/** Distancia en km entre dos puntos (fórmula de Haversine). */
fun distanciaKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return 2 * RADIO_TIERRA_KM * asin(sqrt(a))
}

/** Clave de una campaña para no repetir el aviso: cambia si la campaña se actualiza (su `actualizadoEn`). */
fun claveCampana(campana: Campana): String = "campana|${campana.id}|${campana.actualizadoEn}"

/**
 * Campañas de las que sí conviene avisar ahora:
 * - verificadas y vigentes hoy;
 * - compatibles con la especie de alguna mascota;
 * - dentro del radio (km) desde [ubicacion]. Sin ubicación no se avisa de nada (sin permiso, no hay aviso);
 * - que no se hayan avisado ya con el mismo `actualizadoEn` ([yaAvisadas]).
 */
fun campanasParaAvisar(
    campanas: List<Campana>,
    mascotas: List<Mascota>,
    hoy: LocalDate,
    ubicacion: Pair<Double, Double>?,
    radioKm: Int,
    yaAvisadas: Set<String>,
): List<Campana> {
    if (ubicacion == null) return emptyList()
    val especies = mascotas.filter { !it.eliminada }.map { it.especie }.toSet()
    return campanas.filter { c ->
        c.verificada &&
            hoy in c.inicio..c.fin &&
            c.especies.any { it in especies } &&
            distanciaKm(ubicacion.first, ubicacion.second, c.lat, c.lng) <= radioKm &&
            claveCampana(c) !in yaAvisadas
    }
}

/**
 * Registro de campañas avisadas que se guarda después de una pasada: se conservan solo las claves de campañas
 * que siguen vigentes (así no crece sin límite) y se suman las recién avisadas.
 */
fun registroCampanasVigentes(avisadas: Set<String>, activas: List<Campana>): Set<String> {
    val vigentes = activas.map { claveCampana(it) }.toSet()
    return avisadas.filter { it in vigentes }.toSet()
}
