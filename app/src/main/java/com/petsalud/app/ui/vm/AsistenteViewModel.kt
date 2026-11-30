package com.petsalud.app.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petsalud.app.data.nube.AsistenteIA
import com.petsalud.app.data.nube.ErrorNube
import com.petsalud.app.domain.AccionPropuesta
import com.petsalud.app.domain.ContextoMascota
import com.petsalud.app.domain.MensajeAsistente
import com.petsalud.app.domain.Rol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoAsistente(
    val mensajes: List<MensajeAsistente> = emptyList(),
    val pensando: Boolean = false,
    /** Mensaje de error de la última consulta; null si fue bien. */
    val error: String? = null,
    /** Acciones ya confirmadas o canceladas, como "mensaje:posición". */
    val resueltas: Map<String, Boolean> = emptyMap(),
)

/** Conversación con el asistente. Nunca ejecuta nada: las acciones se muestran y la pantalla las confirma. */
class AsistenteViewModel(private val asistente: AsistenteIA) : ViewModel() {
    val disponible: Boolean get() = asistente.disponible
    private val _estado = MutableStateFlow(EstadoAsistente())
    val estado: StateFlow<EstadoAsistente> = _estado.asStateFlow()

    /** Pregunta al modelo. [respaldo] es la respuesta calculada sin IA, que se usa si el modelo no contesta. */
    fun preguntar(texto: String, mascotas: List<ContextoMascota>, respaldo: String? = null) {
        if (_estado.value.pensando || texto.isBlank()) return
        val pregunta = MensajeAsistente(Rol.USUARIO, texto.trim())
        _estado.update { it.copy(mensajes = it.mensajes + pregunta, error = null) }
        if (!asistente.disponible) {
            responder(respaldo ?: "Sin conexión al asistente. Usa las opciones de abajo.")
            return
        }
        _estado.update { it.copy(pensando = true) }
        viewModelScope.launch {
            try {
                val respuesta = asistente.responder(_estado.value.mensajes, mascotas)
                _estado.update { it.copy(mensajes = it.mensajes + respuesta, pensando = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val motivo = (e as? ErrorNube)?.mensajeParaUsuario ?: "Sin conexión al asistente."
                _estado.update { it.copy(pensando = false, error = motivo) }
                if (respaldo != null) responder(respaldo)
            }
        }
    }

    /** Respuesta local (sin IA), opcionalmente con una acción por confirmar. */
    fun responder(texto: String, acciones: List<AccionPropuesta> = emptyList()) =
        _estado.update { it.copy(mensajes = it.mensajes + MensajeAsistente(Rol.ASISTENTE, texto, acciones)) }

    fun anotar(texto: String) = _estado.update { it.copy(mensajes = it.mensajes + MensajeAsistente(Rol.USUARIO, texto)) }

    fun resolver(clave: String, confirmada: Boolean) = _estado.update { it.copy(resueltas = it.resueltas + (clave to confirmada)) }
}
