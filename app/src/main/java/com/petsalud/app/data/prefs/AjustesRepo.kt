package com.petsalud.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.petsalud.app.domain.CarnetPublicoLocal
import com.petsalud.app.domain.DuenoCarnet
import com.petsalud.app.domain.HORA_AVISOS_POR_DEFECTO
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// Una sola instancia de DataStore por archivo (regla del material de clase).
private val Context.ajustesStore by preferencesDataStore(name = "ajustes")

/**
 * Preferencias del usuario que sobreviven al cierre de la app (DataStore, como en clase).
 *
 * Lo que guardan las preferencias (HU-08, HU-09 y carnet):
 * - Dueño en el carnet: [incluirDueno] (apagado al empezar), [dueno] (null si está apagado) y
 *   [guardarDatosDueno]. Los datos del dueño viven aquí y NO en Room.
 * - Avisos de campañas: [avisosCampanas] (apagado al empezar), [radioCampanasKm] (5, 10 o 20) y
 *   [campanasAvisadas] / [guardarCampanasAvisadas] para no repetir una campaña sin cambios.
 * - Posposiciones: [posponerAviso] ("recordar mañana") y [avisosPospuestos] (las claves aún pospuestas).
 */
class AjustesRepo(private val context: Context) {
    private val kAvisos = booleanPreferencesKey("avisos_activos")
    private val kDias = intPreferencesKey("dias_anticipacion")
    private val kEnviados = stringSetPreferencesKey("avisos_enviados")
    private val kIncluirDueno = booleanPreferencesKey("carnet_incluir_dueno")
    private val kNombreDueno = stringPreferencesKey("carnet_dueno_nombre")
    private val kTelefonoDueno = stringPreferencesKey("carnet_dueno_telefono")
    private val kCampanas = booleanPreferencesKey("campanas_avisos_activos")
    private val kRadio = intPreferencesKey("campanas_radio_km")
    private val kCampanasAvisadas = stringSetPreferencesKey("campanas_avisadas")
    private val kPospuestos = stringSetPreferencesKey("avisos_pospuestos")
    private val kHoraAvisos = intPreferencesKey("avisos_hora_minutos")

    /** Hora a la que llega el aviso diario de vacunas Por defecto 9:00. */
    val horaAvisos: Flow<LocalTime> = context.ajustesStore.data.map { p ->
        p[kHoraAvisos]?.let { LocalTime.ofSecondOfDay(it * 60L) } ?: HORA_AVISOS_POR_DEFECTO
    }

    /** Guarda la hora (con minutos) sin reprogramar el trabajo: para cambiarla usa `ProgramadorAvisos.cambiarHora`. */
    suspend fun guardarHoraAvisos(hora: LocalTime) {
        context.ajustesStore.edit { it[kHoraAvisos] = hora.hour * 60 + hora.minute }
    }

    val avisosActivos: Flow<Boolean> = context.ajustesStore.data.map { it[kAvisos] ?: false }

    /** Con cuántos días de anticipación se avisa (el PDF lo deja configurable; por defecto 15). */
    val diasAnticipacion: Flow<Int> = context.ajustesStore.data.map { it[kDias] ?: DIAS_POR_DEFECTO }

    suspend fun cambiarAvisos(activos: Boolean) { context.ajustesStore.edit { it[kAvisos] = activos } }

    suspend fun cambiarDias(dias: Int) {
        require(dias in OPCIONES_DIAS) { "Opción de anticipación no válida" }
        context.ajustesStore.edit { it[kDias] = dias }
    }

    suspend fun avisosEnviados(): Set<String> = context.ajustesStore.data.first()[kEnviados] ?: emptySet()

    suspend fun guardarAvisosEnviados(claves: Set<String>) { context.ajustesStore.edit { it[kEnviados] = claves } }

    // --- Dueño en el carnet (apagado al empezar) ---

    val incluirDueno: Flow<Boolean> = context.ajustesStore.data.map { it[kIncluirDueno] ?: false }

    /** Los datos del dueño para el carnet, o null si el interruptor está apagado. */
    val dueno: Flow<DuenoCarnet?> = context.ajustesStore.data.map { p ->
        if (p[kIncluirDueno] != true) {
            null
        } else {
            DuenoCarnet(
                nombre = p[kNombreDueno]?.takeIf { it.isNotBlank() },
                telefono = p[kTelefonoDueno]?.takeIf { it.isNotBlank() },
            )
        }
    }

    suspend fun cambiarIncluirDueno(incluir: Boolean) { context.ajustesStore.edit { it[kIncluirDueno] = incluir } }

    /** Guarda nombre y teléfono; vacíos se guardan como vacíos. No cambia el interruptor. */
    suspend fun guardarDatosDueno(nombre: String, telefono: String) {
        context.ajustesStore.edit {
            it[kNombreDueno] = nombre.trim()
            it[kTelefonoDueno] = telefono.trim()
        }
    }

    // --- Avisos de campañas (HU-09) ---

    /** Apagado al empezar. Sin permiso de ubicación no se avisa, aunque esté activo. */
    val avisosCampanas: Flow<Boolean> = context.ajustesStore.data.map { it[kCampanas] ?: false }

    suspend fun cambiarAvisosCampanas(activos: Boolean) { context.ajustesStore.edit { it[kCampanas] = activos } }

    /** Radio en km para las campañas cercanas (5, 10 o 20; por defecto 10). */
    val radioCampanasKm: Flow<Int> = context.ajustesStore.data.map { it[kRadio] ?: RADIO_CAMPANAS_POR_DEFECTO }

    suspend fun cambiarRadioCampanas(km: Int) {
        require(km in OPCIONES_RADIO_KM) { "Radio no válido" }
        context.ajustesStore.edit { it[kRadio] = km }
    }

    /** Claves de campañas ya avisadas, como "campana|id|actualizadoEn". */
    suspend fun campanasAvisadas(): Set<String> = context.ajustesStore.data.first()[kCampanasAvisadas] ?: emptySet()

    suspend fun guardarCampanasAvisadas(claves: Set<String>) { context.ajustesStore.edit { it[kCampanasAvisadas] = claves } }

    // --- Posposiciones: "Recordar mañana" (HU-08) ---

    /** No vuelve a avisar de [clave] hasta [hastaMillis] (epoch ms). */
    suspend fun posponerAviso(clave: String, hastaMillis: Long) {
        context.ajustesStore.edit { p ->
            val vigentes = (p[kPospuestos] ?: emptySet()).filterNot { it.substringBeforeLast('|') == clave }
            p[kPospuestos] = vigentes.toSet() + "$clave|$hastaMillis"
        }
    }

    /** Claves que siguen pospuestas en [ahora]. También limpia las vencidas. */
    suspend fun avisosPospuestos(ahora: Long): Set<String> {
        val actuales = context.ajustesStore.data.first()[kPospuestos] ?: emptySet()
        val vigentes = actuales.filter { it.substringAfterLast('|').toLongOrNull()?.let { hasta -> hasta > ahora } == true }
        if (vigentes.size != actuales.size) {
            context.ajustesStore.edit { it[kPospuestos] = vigentes.toSet() }
        }
        return vigentes.map { it.substringBeforeLast('|') }.toSet()
    }

    // --- Carnet publicado en la web: un id por mascota, para reutilizarlo mientras no caduque ---

    /** La publicación guardada de la mascota, o null si no hay (o el valor guardado no se entiende). */
    suspend fun carnetPublicoGuardado(mascotaId: String): CarnetPublicoLocal? =
        context.ajustesStore.data.first()[stringPreferencesKey("carnet_publico_$mascotaId")]
            ?.let { CarnetPublicoLocal.decodificar(it) }

    suspend fun guardarCarnetPublico(mascotaId: String, valor: CarnetPublicoLocal) {
        context.ajustesStore.edit { it[stringPreferencesKey("carnet_publico_$mascotaId")] = valor.codificar() }
    }

    suspend fun borrarCarnetPublico(mascotaId: String) {
        context.ajustesStore.edit { it.remove(stringPreferencesKey("carnet_publico_$mascotaId")) }
    }

    companion object {
        const val DIAS_POR_DEFECTO = 15
        val OPCIONES_DIAS = listOf(7, 15, 30)
        const val RADIO_CAMPANAS_POR_DEFECTO = 10
        val OPCIONES_RADIO_KM = listOf(5, 10, 20)
    }
}
