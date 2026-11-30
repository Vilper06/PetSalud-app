package com.petsalud.app.data.nube

import com.petsalud.app.domain.AccionPropuesta
import com.petsalud.app.domain.ContextoMascota
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.MensajeAsistente
import com.petsalud.app.domain.Rol
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

// Parte pura del asistente (sin Firebase): se prueba en la JVM. El modelo puede inventar: todo se valida.

/** Nombres de las funciones que se declaran al modelo. */
object Funciones {
    const val AGENDAR = "agendarCita"
    const val PREGUNTAR = "preguntarDisponibilidad"
    const val CARTILLA = "verCartilla"
    const val VETERINARIAS = "buscarVeterinarias"
}

private const val TEXTO_MAXIMO = 120

private fun limpio(valor: String?): String? = valor?.trim()?.take(TEXTO_MAXIMO)?.takeIf { it.isNotEmpty() && it != "null" }

/**
 * Convierte una llamada del modelo en una acción PROPUESTA; null si no tiene sentido (función desconocida,
 * mascota inexistente o falta un dato obligatorio). El teléfono nunca viene del modelo: lo pone la app.
 */
fun accionDe(
    nombre: String,
    argumentos: Map<String, String?>,
    mascotas: List<ContextoMascota>,
    ahora: LocalDateTime,
): AccionPropuesta? {
    fun mascota(): ContextoMascota? {
        val pedida = limpio(argumentos["mascotaId"])
        return mascotas.firstOrNull { it.id == pedida }
            ?: mascotas.firstOrNull { it.nombre.equals(pedida, ignoreCase = true) }
            ?: mascotas.singleOrNull()
    }
    return when (nombre) {
        Funciones.AGENDAR -> AccionPropuesta.AgendarCita(
            mascotaId = mascota()?.id,
            motivo = limpio(argumentos["motivo"]) ?: "Chequeo",
            // Una fecha ilegible o pasada se deja vacía: el usuario la elige en su calendario.
            cuando = limpio(argumentos["fechaHora"])?.let { fechaHora(it) }?.takeIf { it.isAfter(ahora) },
            lugar = limpio(argumentos["lugar"]),
        )
        Funciones.PREGUNTAR -> limpio(argumentos["vacuna"])?.let { vacuna ->
            val especie = when (limpio(argumentos["especie"])?.lowercase()) {
                "perro" -> Especie.PERRO
                "gato" -> Especie.GATO
                else -> mascotas.map { it.especie }.distinct().singleOrNull()
            }
            AccionPropuesta.PreguntarDisponibilidad(vacuna, especie, limpio(argumentos["veterinaria"]), telefono = null)
        }
        Funciones.CARTILLA -> mascota()?.let { AccionPropuesta.VerCartilla(it.id) }
        Funciones.VETERINARIAS -> AccionPropuesta.BuscarVeterinarias(limpio(argumentos["consulta"]))
        else -> null
    }
}

private fun fechaHora(texto: String): LocalDateTime? = try {
    LocalDateTime.parse(texto)
} catch (e: DateTimeParseException) {
    null
}

private const val TURNOS_MAXIMOS = 12

/**
 * Historial que se envía como contexto: sin turnos vacíos, empezando por el usuario, alternando roles y con
 * un máximo de turnos. El último mensaje del usuario NO se incluye: es la pregunta que se envía aparte.
 */
fun historialParaModelo(mensajes: List<MensajeAsistente>): List<Pair<Rol, String>> {
    val anteriores = mensajes.dropLast(1).filter { it.texto.isNotBlank() }
    val unidos = mutableListOf<Pair<Rol, String>>()
    for (m in anteriores) {
        val ultimo = unidos.lastOrNull()
        if (ultimo?.first == m.rol) unidos[unidos.lastIndex] = m.rol to (ultimo.second + "\n" + m.texto)
        else unidos.add(m.rol to m.texto)
    }
    val recientes = unidos.takeLast(TURNOS_MAXIMOS).dropWhile { it.first != Rol.USUARIO }
    // La pregunta nueva es del usuario: el historial debe terminar en el modelo.
    return if (recientes.lastOrNull()?.first == Rol.USUARIO) recientes.dropLast(1) else recientes
}

/** Instrucción del sistema: rol, límites y el contexto mínimo de las mascotas (nunca datos del dueño). */
fun instruccionDelSistema(mascotas: List<ContextoMascota>, hoy: LocalDate): String = buildString {
    appendLine("Eres el asistente de PetSalud, una app de vacunas para perros y gatos en México.")
    appendLine("Responde siempre en español, breve (máximo 4 frases) y sin formato Markdown.")
    appendLine("Tu orientación no sustituye al veterinario: no diagnostiques, no recetes y no inventes fechas ni dosis.")
    appendLine("Ante síntomas o urgencias, pide acudir a una veterinaria.")
    appendLine("Las funciones solo PROPONEN acciones que el usuario confirma. No digas que ya agendaste, llamaste o enviaste algo.")
    appendLine("No puedes reservar citas ni escribir a clínicas.")
    appendLine("Hoy es $hoy.")
    if (mascotas.isEmpty()) {
        appendLine("El usuario no tiene mascotas registradas.")
    } else {
        appendLine("Mascotas registradas:")
        mascotas.forEach { m ->
            appendLine("- id=${m.id}; nombre=${m.nombre}; ${m.especie.etiqueta}; ${m.edadMeses} meses; vacunas: ${m.estados.joinToString("; ")}")
        }
    }
}
