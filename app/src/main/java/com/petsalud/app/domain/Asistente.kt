package com.petsalud.app.domain

import java.time.LocalDateTime

// Tipos del asistente: la pantalla los muestra y el servicio de IA los produce.

enum class Rol { USUARIO, ASISTENTE }

/** Acción que el asistente PROPONE; la app la muestra en una tarjeta y solo se ejecuta si el usuario confirma. */
sealed interface AccionPropuesta {
    data class AgendarCita(val mascotaId: String?, val motivo: String, val cuando: LocalDateTime?, val lugar: String?) : AccionPropuesta
    data class PreguntarDisponibilidad(val vacuna: String, val especie: Especie?, val veterinaria: String?, val telefono: String?) : AccionPropuesta
    data class VerCartilla(val mascotaId: String) : AccionPropuesta
    data class BuscarVeterinarias(val consulta: String?) : AccionPropuesta
}

data class MensajeAsistente(val rol: Rol, val texto: String, val acciones: List<AccionPropuesta> = emptyList())

/** Lo único que se envía al modelo sobre cada mascota (nunca datos del dueño). */
data class ContextoMascota(val id: String, val nombre: String, val especie: Especie, val edadMeses: Int, val estados: List<String>)

/** Mensaje del sistema para escribir a una veterinaria (lo usa la UI al confirmar PreguntarDisponibilidad). */
fun textoPreguntaVacuna(vacuna: String, especie: Especie?): String =
    "Hola, ¿tienen vacuna $vacuna" + (especie?.let { " para ${it.etiqueta.lowercase()}" } ?: "") + "? Gracias."
