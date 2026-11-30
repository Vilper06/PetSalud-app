package com.petsalud.app.data.nube

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.petsalud.app.domain.ContextoMascota
import com.petsalud.app.domain.MensajeAsistente
import com.petsalud.app.domain.Rol
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive

/** Modelo del nivel gratuito de la Gemini Developer API. */
private const val MODELO = "gemini-3.5-flash-lite"
private const val ESPERA_MS = 30_000L

/**
 * Asistente con Firebase AI Logic. No lleva claves en el código y no ejecuta nada: las llamadas del modelo
 * se devuelven como [com.petsalud.app.domain.AccionPropuesta] para que el usuario las confirme.
 */
class AsistenteGemini : AsistenteIA {
    override val disponible = true

    private val herramientas = Tool.functionDeclarations(
        listOf(
            FunctionDeclaration(
                Funciones.AGENDAR,
                "Propone agregar una cita (chequeo o vacuna) al calendario del usuario. No la reserva en la clínica.",
                mapOf(
                    "mascotaId" to Schema.string("id de la mascota"),
                    "motivo" to Schema.string("Motivo corto, p. ej. Chequeo o Vacuna antirrábica"),
                    "fechaHora" to Schema.string("Fecha y hora locales ISO, p. ej. 2026-12-05T10:00"),
                    "lugar" to Schema.string("Nombre de la veterinaria, si lo dijo"),
                ),
                listOf("mascotaId", "fechaHora", "lugar"),
            ),
            FunctionDeclaration(
                Funciones.PREGUNTAR,
                "Propone preparar un mensaje para preguntar a una veterinaria si tiene una vacuna. No lo envía.",
                mapOf(
                    "vacuna" to Schema.string("Nombre de la vacuna"),
                    "especie" to Schema.string("perro o gato"),
                    "veterinaria" to Schema.string("Nombre de la veterinaria, si lo dijo"),
                ),
                listOf("especie", "veterinaria"),
            ),
            FunctionDeclaration(
                Funciones.CARTILLA,
                "Propone abrir la cartilla de vacunación de una mascota.",
                mapOf("mascotaId" to Schema.string("id de la mascota")),
            ),
            FunctionDeclaration(
                Funciones.VETERINARIAS,
                "Propone buscar veterinarias cercanas en el mapa.",
                mapOf("consulta" to Schema.string("Colonia o código postal, si lo dijo")),
                listOf("consulta"),
            ),
        ),
    )

    override suspend fun responder(historial: List<MensajeAsistente>, mascotas: List<ContextoMascota>): MensajeAsistente {
        val pregunta = historial.lastOrNull { it.rol == Rol.USUARIO }?.texto ?: throw ErrorNube("Escribe tu pregunta.")
        return try {
            val modelo = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                tools = listOf(herramientas),
                systemInstruction = content { text(instruccionDelSistema(mascotas, LocalDate.now())) },
            )
            val chat = modelo.startChat(
                history = historialParaModelo(historial).map { (rol, texto) ->
                    content(if (rol == Rol.USUARIO) "user" else "model") { text(texto) }
                },
            )
            val respuesta = withTimeout(ESPERA_MS) { chat.sendMessage(pregunta) }
            val acciones = respuesta.functionCalls.mapNotNull { llamada ->
                val argumentos = llamada.args.mapValues { (_, v) -> (v as? JsonPrimitive)?.content }
                accionDe(llamada.name, argumentos, mascotas, LocalDateTime.now())
            }
            val texto = respuesta.text?.trim().orEmpty().ifEmpty {
                if (acciones.isEmpty()) "No pude preparar una respuesta. Intenta con otras palabras." else "Te propongo esto:"
            }
            MensajeAsistente(Rol.ASISTENTE, texto, acciones)
        } catch (e: TimeoutCancellationException) {
            throw ErrorNube("El asistente tardó demasiado. Intenta de nuevo.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Solo la clase del error: el mensaje del servidor podría repetir la pregunta o datos de las mascotas.
            Log.w("PetSalud", "Asistente: ${e.javaClass.simpleName}")
            throw ErrorNube(mensajeDeError(e), e)
        }
    }

    private fun mensajeDeError(e: Exception): String {
        val causas = generateSequence<Throwable>(e) { it.cause }.take(5).toList()
        val detalle = causas.joinToString(" ") { it.message.orEmpty() }
        return when {
            e is QuotaExceededException -> "Se agotó la cuota gratuita del asistente. Intenta más tarde."
            e is ServiceDisabledException || e is APINotConfiguredException -> "AI Logic no está activado en Firebase."
            detalle.contains("App Check", ignoreCase = true) || detalle.contains("appcheck", ignoreCase = true) ->
                "Este teléfono aún no está autorizado (App Check)."
            causas.any { it is IOException } -> "Sin conexión al asistente."
            else -> "El asistente no pudo responder."
        }
    }
}
