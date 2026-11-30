package com.petsalud.app.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petsalud.app.data.mapa.Overpass
import com.petsalud.app.data.nube.Campana
import com.petsalud.app.data.nube.FuenteCampanas
import com.petsalud.app.domain.PuntoMapa
import com.petsalud.app.domain.TipoMarcador
import com.petsalud.app.domain.Veterinaria
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Centro de la búsqueda: la ubicación del teléfono o el lugar que se escribió. */
data class Centro(val lat: Double, val lng: Double, val nombre: String)

data class EstadoMapa(
    val centro: Centro? = null,
    val radioKm: Int = 5,
    val veterinarias: List<Veterinaria> = emptyList(),
    val campanas: List<Campana> = emptyList(),
    /** Punto azul de Fused Location; null hasta que el permiso se concede y llega la posición. */
    val miUbicacion: PuntoMapa? = null,
    /** Tarjeta o pin elegido: el mapa se centra aquí y la hoja muestra su detalle. */
    val seleccionado: PuntoMapa? = null,
    val buscando: Boolean = false,
    /** Aviso de red o de caché; los estados vacíos se calculan en la pantalla. */
    val aviso: String? = null,
)

/** Datos del mapa para el mapa y para Inicio. Sin ejemplos: si no hay datos reales, la lista está vacía. */
class MapaViewModel(
    private val overpass: Overpass,
    private val fuenteCampanas: FuenteCampanas,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoMapa())
    val estado: StateFlow<EstadoMapa> = _estado.asStateFlow()
    private var busqueda: Job? = null
    /** Para no repetir el aviso de ubicación cada vez que se vuelve al mapa. */
    var yaSeExplicoUbicacion = false

    init { cargarCampanas() }

    fun cargarCampanas() {
        viewModelScope.launch {
            val lista = try {
                fuenteCampanas.activas(LocalDate.now())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            _estado.update { it.copy(campanas = lista) }
        }
    }

    fun buscarEn(centro: Centro, radioKm: Int = _estado.value.radioKm) {
        busqueda?.cancel()
        _estado.update {
            it.copy(centro = centro, radioKm = radioKm, seleccionado = null, buscando = true, aviso = null)
        }
        busqueda = viewModelScope.launch {
            try {
                val r = overpass.buscar(centro.lat, centro.lng, radioKm * 1000)
                _estado.update {
                    it.copy(
                        veterinarias = r.lista,
                        buscando = false,
                        aviso = if (r.vencida) "Sin conexión: se muestran resultados guardados." else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                _estado.update {
                    it.copy(veterinarias = emptyList(), buscando = false, aviso = "No se pudo consultar Overpass. Prueba de nuevo con conexión.")
                }
            } finally {
                _estado.update { it.copy(buscando = false) }
            }
        }
    }

    /** Cambia el radio y repite la consulta con el centro actual (sin centros nuevos, sin datos inventados). */
    fun cambiarRadio(radioKm: Int) {
        val centro = _estado.value.centro ?: run {
            _estado.update { it.copy(radioKm = radioKm) }
            return
        }
        buscarEn(centro, radioKm)
    }

    /** Fused Location llegó: se pinta el punto azul y se usa como centro si todavía no hay búsqueda. */
    fun fijarUbicacion(lat: Double, lng: Double) {
        val punto = PuntoMapa("yo", lat, lng, "tu ubicación", TipoMarcador.UBICACION)
        _estado.update { it.copy(miUbicacion = punto) }
    }

    fun seleccionar(punto: PuntoMapa?) = _estado.update { it.copy(seleccionado = punto) }

    fun avisar(texto: String?) = _estado.update { it.copy(aviso = texto) }

    fun veterinaria(id: String): Veterinaria? =
        _estado.value.veterinarias.firstOrNull { it.id == id.removePrefix("v-") }

    fun campana(id: String): Campana? =
        _estado.value.campanas.firstOrNull { it.id == id.removePrefix("c-") }
}
