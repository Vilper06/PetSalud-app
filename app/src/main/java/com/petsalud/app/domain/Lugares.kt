package com.petsalud.app.domain

import com.petsalud.app.data.nube.Campana
import java.net.URLEncoder
import java.time.LocalDate
import java.time.Period

// Lógica pura del mapa y del asistente (sin Android): se prueba en la JVM.

/** Una veterinaria de la lista. Casi todo puede faltar: OpenStreetMap no siempre lo tiene. */
data class Veterinaria(
    val id: String,
    val nombre: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val direccion: String? = null,
    val horario: String? = null,
    val telefono: String? = null,
    val whatsapp: String? = null,
    val distanciaKm: Double? = null,
)

/** El primero de varios teléfonos separados por ";". Null si no hay. */
fun telefonoPrincipal(telefono: String?): String? = telefono?.substringBefore(';')?.trim()?.takeIf { t -> t.any { it.isDigit() } }

/**
 * Horario de OpenStreetMap ("Mo-Fr 09:00-19:00; PH off") con los días en español. No se interpreta: solo se
 * traducen las abreviaturas para no mostrar inglés ni afirmar si está abierto.
 */
fun horarioEnEspanol(horario: String): String {
    if (horario.trim() == "24/7") return "Abierto las 24 horas"
    val palabras = mapOf(
        "Mo" to "Lun", "Tu" to "Mar", "We" to "Mié", "Th" to "Jue", "Fr" to "Vie", "Sa" to "Sáb", "Su" to "Dom",
        "PH" to "festivos", "off" to "cerrado", "closed" to "cerrado",
    )
    return Regex("[A-Za-z]+").replace(horario) { palabras[it.value] ?: it.value }.replace(";", " ·")
}

/**
 * Número para `wa.me`: solo dígitos con código de país. Diez dígitos se toman como de México (52).
 * Null si no parece un número completo.
 */
fun numeroWhatsApp(telefono: String?): String? {
    val texto = telefonoPrincipal(telefono) ?: return null
    val digitos = texto.filter { it.isDigit() }
    return when {
        digitos.length == 10 && !texto.startsWith("+") -> "52$digitos"
        digitos.length in 11..15 -> digitos
        else -> null
    }
}

/** Enlace de WhatsApp. Sin número, WhatsApp deja elegir el contacto. */
fun enlaceWhatsApp(telefono: String?, texto: String): String =
    "https://wa.me/${numeroWhatsApp(telefono).orEmpty()}?text=" + URLEncoder.encode(texto, "UTF-8").replace("+", "%20")

/** Una campaña con su distancia al centro de búsqueda (null si no hay centro). */
data class CampanaCercana(val campana: Campana, val distanciaKm: Double?)

/** HU-06: campañas vigentes y compatibles con [especie] (null = cualquiera), de la más cercana a la más lejana. */
fun campanasVisibles(
    campanas: List<Campana>,
    especie: Especie?,
    centro: Pair<Double, Double>?,
    hoy: LocalDate,
): List<CampanaCercana> = campanas
    .filter { !it.fin.isBefore(hoy) && (especie == null || especie in it.especies) }
    .map { c -> CampanaCercana(c, centro?.let { distanciaKm(it.first, it.second, c.lat, c.lng) }) }
    .sortedWith(compareBy<CampanaCercana> { it.distanciaKm ?: Double.MAX_VALUE }.thenBy { it.campana.inicio })

fun edadEnMeses(nacimiento: LocalDate, hoy: LocalDate): Int =
    Period.between(nacimiento, hoy).toTotalMonths().toInt().coerceAtLeast(0)

/** Lo único que viaja al asistente: nombre, especie, edad y estados de vacunas. Nada del dueño. */
fun contextoAsistente(mascotas: List<Mascota>, aplicaciones: List<VacunaAplicada>, hoy: LocalDate): List<ContextoMascota> =
    mascotas.map { m ->
        ContextoMascota(
            id = m.id,
            nombre = m.nombre,
            especie = m.especie,
            edadMeses = edadEnMeses(m.nacimiento, hoy),
            estados = MotorVacunas.estados(m, aplicaciones, hoy).map { "${it.vacuna.nombre}: ${it.estado.etiqueta}" },
        )
    }

/** Respuesta sin IA a "¿Qué vacuna le toca?", calculada con el motor. */
fun respuestaQueLeToca(mascota: Mascota, aplicaciones: List<VacunaAplicada>, hoy: LocalDate): String {
    val porVer = MotorVacunas.estados(mascota, aplicaciones, hoy)
        .filter { it.estado == Estado.PENDIENTE || it.estado == Estado.PROXIMA || it.estado == Estado.REQUIERE_REVISION }
    if (porVer.isEmpty()) return "${mascota.nombre} no tiene vacunas pendientes según sus registros."
    return "Para ${mascota.nombre}:\n" + porVer.joinToString("\n") { "• ${it.vacuna.nombre}: ${it.mensaje}" }
}
