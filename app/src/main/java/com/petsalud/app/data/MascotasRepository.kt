package com.petsalud.app.data

import androidx.room.withTransaction
import com.petsalud.app.data.db.PetSaludDatabase
import com.petsalud.app.data.db.aDominio
import com.petsalud.app.data.db.aEntidad
import com.petsalud.app.domain.DatosAplicacion
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.PlanSync
import com.petsalud.app.domain.VacunaAplicada
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Punto único de acceso a los datos del teléfono (Room es la fuente de verdad). */
class MascotasRepository(
    private val db: PetSaludDatabase,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val nuevoId: () -> String = { UUID.randomUUID().toString() },
    /** Borra del almacenamiento una foto que ya no se usa (la base de datos no sabe de archivos). */
    private val borrarFoto: (String) -> Unit = {},
) {
    /** Se invoca después de cada escritura local; la sincronización con la nube se engancha aquí. */
    var alCambiarDatos: suspend () -> Unit = {}

    val mascotas: Flow<List<Mascota>> = db.mascotaDao().observarTodas().map { lista -> lista.map { it.aDominio() } }

    fun observarMascota(id: String): Flow<Mascota?> = db.mascotaDao().observar(id).map { it?.aDominio() }

    fun observarAplicaciones(mascotaId: String): Flow<List<VacunaAplicada>> =
        db.vacunaAplicadaDao().observarDeMascota(mascotaId).map { lista -> lista.map { it.aDominio() } }

    /**
     * Registra una mascota nueva (id = null) o edita una existente. Los datos ya deben haber pasado
     * por validarMascota; aquí se vuelve a exigir lo mínimo para no guardar basura.
     */
    suspend fun guardarMascota(datos: DatosMascota, aproximada: Boolean, id: String? = null, foto: String? = null): Mascota {
        // Los recordatorios no vienen del formulario: al editar se conservan los de la mascota guardada.
        val previa = id?.let { db.mascotaDao().obtener(it) }
        val mascota = Mascota(
            id = id ?: nuevoId(),
            nombre = datos.nombre.trim(),
            especie = requireNotNull(datos.especie) { "Falta la especie" },
            sexo = requireNotNull(datos.sexo) { "Falta el sexo" },
            nacimiento = requireNotNull(datos.nacimiento) { "Falta la fecha de nacimiento" },
            nacimientoAproximado = aproximada,
            pesoKg = com.petsalud.app.domain.parsearPeso(datos.pesoTexto),
            raza = datos.raza.trim().ifEmpty { null },
            notas = datos.notas.trim().ifEmpty { null },
            microchip = datos.microchip.trim().ifEmpty { null },
            esterilizada = datos.esterilizada,
            recordatorios = previa?.recordatorios ?: true,
            actualizadoEn = reloj(),
        )
        require(mascota.nombre.isNotEmpty()) { "Falta el nombre" }
        // [foto] es la foto final que el formulario muestra (null = sin foto); si cambió, se borra la anterior.
        val guardada = mascota.copy(fotoUri = foto)
        db.mascotaDao().guardar(guardada.aEntidad())
        previa?.fotoUri?.takeIf { it != foto }?.let(borrarFoto)
        alCambiarDatos()
        return guardada
    }

    /**
     * Elimina una mascota y su cartilla (HU-03). La fila no se borra: queda como lápida sin datos
     * personales (sin nombre, peso ni foto) para que la eliminación se sincronice y no reaparezca.
     */
    suspend fun eliminarMascota(id: String) {
        val previa = db.mascotaDao().obtener(id) ?: return
        db.withTransaction {
            db.vacunaAplicadaDao().borrarDeMascota(id)
            db.mascotaDao().guardar(
                previa.copy(
                    nombre = "", pesoKg = null, fotoUri = null, raza = null, notas = null,
                    microchip = null, esterilizada = null,
                    eliminada = true, actualizadoEn = reloj(),
                ),
            )
        }
        previa.fotoUri?.let(borrarFoto)
        alCambiarDatos()
    }

    /**
     * Guarda una dosis. Si el id ya existe es una corrección: se fija [VacunaAplicada.corregidaEn] y se conserva
     * cuándo se creó (HU-10). Si es nueva, se fija [VacunaAplicada.creadaEn].
     */
    suspend fun registrarAplicacion(aplicacion: VacunaAplicada): VacunaAplicada {
        val ahora = reloj()
        val previa = db.vacunaAplicadaDao().obtener(aplicacion.id)
        val guardada = if (previa == null) {
            aplicacion.copy(actualizadoEn = ahora, creadaEn = aplicacion.creadaEn ?: ahora, corregidaEn = null)
        } else {
            aplicacion.copy(actualizadoEn = ahora, creadaEn = previa.creadaEn ?: ahora, corregidaEn = ahora)
        }
        db.vacunaAplicadaDao().guardar(guardada.aEntidad())
        alCambiarDatos()
        return guardada
    }

    /**
     * Cambia el peso de una mascota (lo edita la tarjeta del carnet). `null` lo borra. Debe estar en
     * (0, [PESO_MAXIMO_KG]]. Actualiza `actualizadoEn` para que el cambio se sincronice. No hace nada si la
     * mascota no existe o está eliminada.
     */
    suspend fun cambiarPeso(mascotaId: String, pesoKg: Double?) {
        require(pesoKg == null || (pesoKg.isFinite() && pesoKg > 0.0 && pesoKg <= com.petsalud.app.domain.PESO_MAXIMO_KG)) {
            "El peso debe estar entre 0 y ${com.petsalud.app.domain.PESO_MAXIMO_KG} kg"
        }
        val previa = db.mascotaDao().obtener(mascotaId)?.takeIf { !it.eliminada } ?: return
        val redondeado = pesoKg?.let { Math.round(it * 100) / 100.0 }
        db.mascotaDao().guardar(previa.copy(pesoKg = redondeado, actualizadoEn = reloj()))
        alCambiarDatos()
    }

    /** Activa o desactiva los avisos de una mascota (HU-08). No borra nada. */
    suspend fun cambiarRecordatorios(mascotaId: String, activos: Boolean) {
        val previa = db.mascotaDao().obtener(mascotaId) ?: return
        db.mascotaDao().guardar(previa.copy(recordatorios = activos, actualizadoEn = reloj()))
        alCambiarDatos()
    }

    /** Registra una dosis desde el formulario de la cartilla (campos vacíos quedan como null). */
    suspend fun registrarAplicacionNueva(mascotaId: String, datos: DatosAplicacion): VacunaAplicada = registrarAplicacion(
        VacunaAplicada(
            id = nuevoId(),
            mascotaId = mascotaId,
            vacunaId = requireNotNull(datos.vacunaId) { "Falta la vacuna" },
            fecha = requireNotNull(datos.fecha) { "Falta la fecha" },
            dosis = datos.dosisTexto.trim().toIntOrNull(),
            lote = datos.lote.trim().ifEmpty { null },
            clinica = datos.clinica.trim().ifEmpty { null },
            observaciones = datos.observaciones.trim().ifEmpty { null },
        ),
    )

    // --- Sincronización con la nube ---

    suspend fun todasLasMascotas(): List<Mascota> = db.mascotaDao().obtenerTodas().map { it.aDominio() }

    suspend fun todasLasAplicaciones(): List<VacunaAplicada> =
        db.vacunaAplicadaDao().obtenerTodas().map { it.aDominio() }

    /** Aplica en el teléfono lo que decidió la política; todo en una sola transacción. */
    suspend fun aplicarPlanLocal(mascotas: PlanSync<Mascota>, aplicaciones: PlanSync<VacunaAplicada>) {
        db.withTransaction {
            // Orden por las llaves foráneas: mascotas antes que sus dosis al guardar, y al revés al borrar.
            db.vacunaAplicadaDao().borrar(aplicaciones.borrarDeLocal)
            db.mascotaDao().borrar(mascotas.borrarDeLocal)
            // La nube no guarda fotos: si el teléfono ya tenía una, se conserva.
            val fotos = db.mascotaDao().obtenerTodas().associate { it.id to it.fotoUri }
            db.mascotaDao().guardarTodas(
                mascotas.guardarEnLocal.map { m -> m.copy(fotoUri = m.fotoUri ?: fotos[m.id]).aEntidad() },
            )
            db.vacunaAplicadaDao().guardarTodas(aplicaciones.guardarEnLocal.map { it.aEntidad() })
        }
    }
}
