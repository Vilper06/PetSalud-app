package com.petsalud.app.ui.vm

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.petsalud.app.contenedor
import com.petsalud.app.data.MascotasRepository
import com.petsalud.app.data.prefs.AjustesRepo
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.EstadoVacuna
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.ResumenEstado
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Espera 5 s sin pantallas suscritas antes de dejar de observar la base de datos. */
private val EsperaSuscripcion = SharingStarted.WhileSubscribed(5_000)

@Composable
inline fun <reified VM : ViewModel> vmPetSalud(key: String? = null, crossinline crear: (MascotasRepository) -> VM): VM {
    val repositorio = LocalContext.current.contenedor.mascotas
    return viewModel(key = key, factory = viewModelFactory { initializer { crear(repositorio) } })
}

/** Lista de mascotas y alta/edición (HU-01). */
class MascotasViewModel(private val repositorio: MascotasRepository) : ViewModel() {
    /** null mientras carga la primera vez (distingue "cargando" de "no hay mascotas"). */
    val mascotas: StateFlow<List<Mascota>?> =
        repositorio.mascotas.stateIn(viewModelScope, EsperaSuscripcion, null)

    fun eliminar(id: String, alTerminar: () -> Unit) {
        viewModelScope.launch {
            // Si falla no se cierra la pantalla: la mascota sigue ahí y el usuario puede reintentar.
            val eliminada = runCatching { repositorio.eliminarMascota(id) }
            if (eliminada.isSuccess) alTerminar()
        }
    }

    fun guardar(datos: DatosMascota, aproximada: Boolean, id: String?, foto: String?, alTerminar: () -> Unit) {
        viewModelScope.launch {
            // Si la base de datos falla no se cierra la app ni se avanza de pantalla: el usuario
            // se queda en el formulario con sus datos y puede reintentar.
            val guardado = runCatching { repositorio.guardarMascota(datos, aproximada, id, foto) }
            if (guardado.isSuccess) alTerminar()
        }
    }
}

@Composable
fun vmCuenta(): CuentaViewModel {
    val contenedor = LocalContext.current.contenedor
    return viewModel(factory = viewModelFactory { initializer { CuentaViewModel(contenedor.cuenta, contenedor.sincronizador) } })
}

/** Todo lo que la cartilla muestra de una mascota (HU-03, HU-05, HU-07). */
data class CartillaUi(
    val mascota: Mascota,
    val estados: List<EstadoVacuna>,
    val aplicaciones: List<VacunaAplicada>,
    val resumen: ResumenEstado,
)

class CartillaViewModel(private val repositorio: MascotasRepository, private val id: String) : ViewModel() {
    val cartilla: StateFlow<CartillaUi?> = combine(
        repositorio.observarMascota(id),
        repositorio.observarAplicaciones(id),
    ) { mascota, aplicaciones ->
        mascota?.let {
            val estados = MotorVacunas.estados(it, aplicaciones, LocalDate.now())
            CartillaUi(it, estados, aplicaciones, MotorVacunas.resumen(estados))
        }
    }.stateIn(viewModelScope, EsperaSuscripcion, null)
}

/** Preferencias de avisos (DataStore) y programación del trabajo diario. */
class AjustesViewModel(
    private val ajustes: AjustesRepo,
    private val programar: (Boolean) -> Unit,
) : ViewModel() {
    val avisosActivos: StateFlow<Boolean> = ajustes.avisosActivos.stateIn(viewModelScope, EsperaSuscripcion, false)
    val diasAnticipacion: StateFlow<Int> =
        ajustes.diasAnticipacion.stateIn(viewModelScope, EsperaSuscripcion, AjustesRepo.DIAS_POR_DEFECTO)

    fun cambiarAvisos(activos: Boolean) {
        viewModelScope.launch {
            ajustes.cambiarAvisos(activos)
            programar(activos)
        }
    }

    fun cambiarDias(dias: Int) {
        viewModelScope.launch {
            ajustes.cambiarDias(dias)
            // Con la nueva anticipación se vuelve a revisar enseguida.
            if (avisosActivos.value) programar(true)
        }
    }
}

@Composable
fun vmAjustes(): AjustesViewModel {
    val contenedor = LocalContext.current.contenedor
    return viewModel(
        factory = viewModelFactory {
            initializer {
                AjustesViewModel(contenedor.ajustes) { activos ->
                    com.petsalud.app.avisos.ProgramadorAvisos.sincronizar(contenedor.contexto, activos)
                }
            }
        },
    )
}
