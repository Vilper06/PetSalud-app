package com.petsalud.app.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petsalud.app.data.MascotasRepository
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.ResumenMascota
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.agenda
import com.petsalud.app.domain.agendaCalendario
import com.petsalud.app.domain.resumenesMascotas
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Espera 5 s sin pantallas suscritas antes de dejar de observar la base de datos (igual que el resto de la app). */
private val EsperaAgenda = SharingStarted.WhileSubscribed(5_000)

/**
 * Agenda de todas las mascotas. Combina las mascotas con las aplicaciones de cada una: al registrar una
 * dosis o cambiar una mascota, todo se vuelve a calcular. `null` mientras carga la primera vez.
 * El Calendario usa [eventosCalendario]; Inicio, Notificaciones y el widget siguen usando [eventos].
 */
class AgendaViewModel(private val repositorio: MascotasRepository) : ViewModel() {

    /** Mascotas y todas sus aplicaciones. Sin mascotas no hay nada que observar. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val datos: Flow<Pair<List<Mascota>, List<VacunaAplicada>>> =
        repositorio.mascotas.flatMapLatest { lista ->
            if (lista.isEmpty()) {
                flowOf(lista to emptyList<VacunaAplicada>())
            } else {
                combine(lista.map { repositorio.observarAplicaciones(it.id) }) { porMascota ->
                    lista to porMascota.flatMap { it }
                }
            }
        }

    /** Eventos urgentes de todas las mascotas, ordenados por urgencia y fecha (Inicio y Notificaciones). */
    val eventos: StateFlow<List<EventoAgenda>?> = datos
        .map { (mascotas, aplicaciones) -> agenda(mascotas, aplicaciones, LocalDate.now()) }
        .stateIn(viewModelScope, EsperaAgenda, null)

    /** Los eventos anteriores más los próximos refuerzos al día; solo lo consulta el Calendario. */
    val eventosCalendario: StateFlow<List<EventoAgenda>?> = datos
        .map { (mascotas, aplicaciones) -> agendaCalendario(mascotas, aplicaciones, LocalDate.now()) }
        .stateIn(viewModelScope, EsperaAgenda, null)

    /** Un estado por mascota para la lista de Mis mascotas, de la más urgente a la menos urgente. */
    val resumenes: StateFlow<List<ResumenMascota>?> = datos
        .map { (mascotas, aplicaciones) -> resumenesMascotas(mascotas, aplicaciones, LocalDate.now()) }
        .stateIn(viewModelScope, EsperaAgenda, null)
}
