package com.petsalud.app.data.nube

import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.PlanSync
import com.petsalud.app.domain.VacunaAplicada
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private const val MENSAJE = "La cuenta aún no está configurada en esta copia de la app."

/** Se usa cuando falta `google-services.json`: la app funciona igual, solo sin cuenta ni nube. */
object CuentaNoDisponible : ServicioCuenta, NubeDatos {
    override val disponible = false
    override val usuario: Flow<UsuarioNube?> = flowOf(null)
    override suspend fun crearCuenta(correo: String, contrasena: String): UsuarioNube = throw ErrorNube(MENSAJE)
    override suspend fun iniciarSesion(correo: String, contrasena: String): UsuarioNube = throw ErrorNube(MENSAJE)
    override suspend fun recuperarContrasena(correo: String) = throw ErrorNube(MENSAJE)
    override fun cerrarSesion() = Unit
    override suspend fun leer(uid: String): DatosNube = throw ErrorNube(MENSAJE)
    override suspend fun aplicar(uid: String, mascotas: PlanSync<Mascota>, aplicaciones: PlanSync<VacunaAplicada>) =
        throw ErrorNube(MENSAJE)
}
