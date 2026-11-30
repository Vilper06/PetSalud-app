package com.petsalud.app.data.nube

import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.PlanSync
import com.petsalud.app.domain.VacunaAplicada
import kotlinx.coroutines.flow.Flow

// Contratos de la nube. Firebase es solo UNA implementación: el resto de la app (sincronización,
// pantallas, pruebas) depende de estas interfaces y no de las clases de Firebase.

data class UsuarioNube(val uid: String, val correo: String?, val nombre: String? = null)

/** Lo que hay guardado en la nube para un usuario. */
data class DatosNube(val mascotas: List<Mascota>, val aplicaciones: List<VacunaAplicada>)

class ErrorNube(val mensajeParaUsuario: String, causa: Throwable? = null) : Exception(mensajeParaUsuario, causa)

interface ServicioCuenta {
    /** Falso cuando la app todavía no tiene configurado el proyecto de Firebase. */
    val disponible: Boolean
    val usuario: Flow<UsuarioNube?>
    suspend fun crearCuenta(correo: String, contrasena: String): UsuarioNube
    suspend fun iniciarSesion(correo: String, contrasena: String): UsuarioNube
    suspend fun recuperarContrasena(correo: String)
    fun cerrarSesion()
    /** Inicio con Google (Credential Manager + Firebase Authentication). */
    val googleDisponible: Boolean get() = false
    suspend fun iniciarConGoogle(context: android.content.Context): UsuarioNube = throw ErrorNube("Inicio con Google no disponible.")
    /** HU-12: borra los datos en la nube y la cuenta. */
    suspend fun eliminarCuenta(): Unit = throw ErrorNube("No se puede eliminar la cuenta en esta copia de la app.")
}

interface NubeDatos {
    suspend fun leer(uid: String): DatosNube
    suspend fun aplicar(uid: String, mascotas: PlanSync<Mascota>, aplicaciones: PlanSync<VacunaAplicada>)
}

/** Asistente con IA (Firebase AI Logic); sin Firebase se usa [AsistenteNoDisponible]. */
interface AsistenteIA {
    val disponible: Boolean
    suspend fun responder(
        historial: List<com.petsalud.app.domain.MensajeAsistente>,
        mascotas: List<com.petsalud.app.domain.ContextoMascota>,
    ): com.petsalud.app.domain.MensajeAsistente
}

object AsistenteNoDisponible : AsistenteIA {
    override val disponible = false
    override suspend fun responder(
        historial: List<com.petsalud.app.domain.MensajeAsistente>,
        mascotas: List<com.petsalud.app.domain.ContextoMascota>,
    ) = throw ErrorNube("El asistente necesita internet y la configuración de Firebase.")
}

/** Campaña de vacunación (HU-06/HU-09): del archivo incluido en la app y, con Firebase, de la colección "campanas". */
data class Campana(
    val id: String,
    val nombre: String,
    val especies: Set<com.petsalud.app.domain.Especie>,
    val inicio: java.time.LocalDate,
    val fin: java.time.LocalDate,
    val horario: String?,
    val direccion: String,
    val lat: Double,
    val lng: Double,
    val requisitos: String?,
    val responsable: String,
    val fuente: String,
    val verificada: Boolean,
    /** Milisegundos de la última modificación; sirve para no repetir alertas sin cambios (HU-09). */
    val actualizadoEn: Long,
)

interface FuenteCampanas {
    /** Campañas activas en [hoy]; la UI filtra por especie y distancia. */
    suspend fun activas(hoy: java.time.LocalDate): List<Campana>
}
