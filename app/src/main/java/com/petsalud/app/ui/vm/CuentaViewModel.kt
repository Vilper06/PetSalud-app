package com.petsalud.app.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petsalud.app.data.Sincronizador
import com.petsalud.app.data.nube.ErrorNube
import com.petsalud.app.data.nube.ServicioCuenta
import com.petsalud.app.data.nube.UsuarioNube
import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.ResumenSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoCuenta(
    val disponible: Boolean,
    val usuario: UsuarioNube? = null,
    val trabajando: Boolean = false,
    val mensaje: String? = null,
    /** Distinto de null = hay datos en el teléfono y en la nube y el usuario debe elegir qué hacer. */
    val conflicto: ResumenSync? = null,
)

class CuentaViewModel(
    private val cuenta: ServicioCuenta,
    private val sincronizador: Sincronizador,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoCuenta(disponible = cuenta.disponible))
    val estado: StateFlow<EstadoCuenta> = _estado.asStateFlow()

    init {
        viewModelScope.launch { cuenta.usuario.collectLatest { u -> _estado.update { it.copy(usuario = u) } } }
    }

    fun iniciarSesion(correo: String, contrasena: String) = entrar { cuenta.iniciarSesion(correo, contrasena) }

    fun crearCuenta(correo: String, contrasena: String) = entrar { cuenta.crearCuenta(correo, contrasena) }

    val googleDisponible: Boolean get() = cuenta.googleDisponible

    /** [contexto] debe ser el de la actividad: Credential Manager dibuja encima de ella. */
    fun iniciarConGoogle(contexto: android.content.Context) = entrar { cuenta.iniciarConGoogle(contexto) }

    /** HU-12. Los datos del teléfono se conservan; solo se borra la cuenta y su copia en la nube. */
    fun eliminarCuenta() = ejecutar("Se eliminó tu cuenta. Tus datos siguen en este teléfono.") { cuenta.eliminarCuenta() }

    fun recuperarContrasena(correo: String) = ejecutar("Te enviamos un correo para restablecer tu contraseña.") {
        cuenta.recuperarContrasena(correo)
    }

    fun cerrarSesion() {
        cuenta.cerrarSesion()
        _estado.update { it.copy(mensaje = "Cerraste sesión. Tus datos siguen en este teléfono.", conflicto = null) }
    }

    fun sincronizarAhora() {
        val uid = _estado.value.usuario?.uid ?: return
        ejecutar("Todo sincronizado.") { sincronizador.ejecutar(uid, EstrategiaSync.COMBINAR) }
    }

    /** El usuario eligió una de las tres opciones del aviso de conflicto. */
    fun elegirEstrategia(estrategia: EstrategiaSync) {
        val uid = _estado.value.usuario?.uid ?: return
        _estado.update { it.copy(conflicto = null) }
        ejecutar("Listo: ${estrategia.titulo.lowercase()}.") { sincronizador.ejecutar(uid, estrategia) }
    }

    /** Cancelar el aviso cierra la sesión: así nada se sincroniza sin que el usuario haya elegido. */
    fun cancelarConflicto() {
        cuenta.cerrarSesion()
        _estado.update { it.copy(conflicto = null, mensaje = "No se sincronizó nada. Cerraste sesión.") }
    }

    private fun entrar(accion: suspend () -> UsuarioNube) {
        viewModelScope.launch {
            _estado.update { it.copy(trabajando = true, mensaje = null) }
            try {
                val usuario = accion()
                val resumen = sincronizador.resumen(usuario.uid)
                when {
                    resumen.hayConflicto -> _estado.update { it.copy(conflicto = resumen) }
                    // Solo hay datos de un lado (o de ninguno): combinar copia sin borrar nada.
                    else -> {
                        sincronizador.ejecutar(usuario.uid, EstrategiaSync.COMBINAR)
                        _estado.update { it.copy(mensaje = "Sesión iniciada.") }
                    }
                }
            } catch (e: ErrorNube) {
                _estado.update { it.copy(mensaje = e.mensajeParaUsuario) }
            } finally {
                _estado.update { it.copy(trabajando = false) }
            }
        }
    }

    private fun ejecutar(exito: String, accion: suspend () -> Unit) {
        viewModelScope.launch {
            _estado.update { it.copy(trabajando = true, mensaje = null) }
            try {
                accion()
                _estado.update { it.copy(mensaje = exito) }
            } catch (e: ErrorNube) {
                _estado.update { it.copy(mensaje = e.mensajeParaUsuario) }
            } finally {
                _estado.update { it.copy(trabajando = false) }
            }
        }
    }
}
