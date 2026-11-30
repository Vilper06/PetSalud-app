package com.petsalud.app.ui.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.ui.componentes.BotonTonal
import com.petsalud.app.ui.componentes.TituloSeccion
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.textoNaranja
import com.petsalud.app.ui.theme.textoVerde
import com.petsalud.app.ui.vm.AgendaViewModel
import com.petsalud.app.ui.vm.vmPetSalud
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Avisos dentro de la app. Se calculan con el mismo motor que la cartilla: no hay
// historial de notificaciones que guardar, así que se agrupan por la fecha del aviso.

private val FormatoDia = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-MX"))
private val FormatoCorto = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-MX"))

private fun claveDe(evento: EventoAgenda): String =
    "${evento.mascotaId}|${evento.vacunaNombre}|${evento.fecha}|${evento.estado.name}"

@Composable
fun NotificacionesPantalla(
    alAbrirCartilla: (mascotaId: String) -> Unit,
    alConfigurar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm = vmPetSalud { AgendaViewModel(it) }
    val eventos by vm.eventos.collectAsStateWithLifecycle()
    val hoy = remember { LocalDate.now() }
    var pospuestos by rememberSaveable { mutableStateOf(setOf<String>()) }

    ColumnaCentrada(maximo = 640.dp) {
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            val lista = eventos
            if (lista == null) {
                Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(48.dp))
                }
            } else {
                val visibles = lista.filterNot { claveDe(it) in pospuestos }
                if (visibles.isEmpty()) {
                    SinAvisos()
                } else {
                    SeccionesDeAvisos(visibles, hoy) { evento ->
                        TarjetaAviso(
                            evento = evento,
                            alAbrir = { alAbrirCartilla(evento.mascotaId) },
                            alPosponer = if (evento.estado == Estado.PENDIENTE) {
                                { pospuestos = pospuestos + claveDe(evento) }
                            } else null,
                        )
                    }
                }
            }

            BotonTonal("Configurar recordatorios", icono = Icons.Filled.Settings, onClick = alConfigurar)
        }
    }
}

@Composable
private fun SeccionesDeAvisos(
    eventos: List<EventoAgenda>,
    hoy: LocalDate,
    contenido: @Composable (EventoAgenda) -> Unit,
) {
    val grupos = listOf(
        "Vencidas" to eventos.filter { it.fecha != null && it.fecha.isBefore(hoy.minusDays(1)) },
        "Ayer · ${hoy.minusDays(1).format(FormatoDia)}" to eventos.filter { it.fecha == hoy.minusDays(1) },
        "Hoy · ${hoy.format(FormatoDia)}" to eventos.filter { it.fecha == hoy },
        "Próximas" to eventos.filter { it.fecha != null && it.fecha.isAfter(hoy) },
        "Sin fecha estimada" to eventos.filter { it.fecha == null },
    )
    grupos.forEach { (titulo, lista) ->
        if (lista.isNotEmpty()) {
            TituloSeccion(titulo)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lista.forEach { contenido(it) }
            }
        }
    }
}

@Composable
private fun TarjetaAviso(
    evento: EventoAgenda,
    alAbrir: () -> Unit,
    alPosponer: (() -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    val (etiqueta, icono, colorIcono) = when (evento.estado) {
        Estado.PENDIENTE -> Triple("Pendiente", Icons.Filled.ErrorOutline, c.textoNaranja)
        Estado.PROXIMA -> Triple("Recordatorio", Icons.Filled.Schedule, c.primary)
        else -> Triple("Revisión", Icons.Filled.NotificationsNone, c.textoNaranja)
    }
    val titulo = when (evento.estado) {
        Estado.PENDIENTE -> "Revisa la cartilla de ${evento.mascotaNombre}"
        Estado.PROXIMA -> "${evento.mascotaNombre} tiene una vacuna próxima"
        else -> "${evento.mascotaNombre}: consulta con tu veterinario"
    }
    val detalle = buildString {
        append(evento.vacunaNombre)
        append(" · ")
        append(evento.fecha?.let { MotorVacunas.formatoFecha(it) } ?: "sin fecha estimada")
    }

    Surface(
        shape = FormaTarjeta,
        color = c.surfaceContainerLow,
        contentColor = c.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icono, contentDescription = null, tint = colorIcono, modifier = Modifier.size(20.dp))
                Text(
                    etiqueta.uppercase(Locale.forLanguageTag("es-MX")),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorIcono,
                )
                Surface(shape = CircleShape, color = c.surfaceContainerHighest, contentColor = c.onSurfaceVariant) {
                    Text(
                        evento.detalle,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(detalle, style = MaterialTheme.typography.bodyMedium)
            Text(
                when (evento.estado) {
                    Estado.PROXIMA -> "Fecha calculada con sus registros."
                    Estado.PENDIENTE -> "No tiene una aplicación registrada para esta fecha."
                    else -> "No calculamos fechas sin antecedentes."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = alAbrir, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (evento.estado == Estado.PENDIENTE) "Ver cartilla" else "Abrir cartilla")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp).padding(start = 4.dp))
                }
                if (alPosponer != null) {
                    TextButton(onClick = alPosponer, modifier = Modifier.heightIn(min = 48.dp)) { Text("Posponer") }
                }
            }
        }
    }
}

@Composable
private fun SinAvisos() {
    val c = MaterialTheme.colorScheme
    Surface(shape = FormaTarjeta, color = c.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.textoVerde, modifier = Modifier.size(40.dp))
            Text("No hay avisos por ahora", style = MaterialTheme.typography.titleLarge)
            Text(
                "Cuando una vacuna esté próxima o pendiente, o falte un registro, aparecerá aquí. " +
                    "También puedes revisar el calendario de todas tus mascotas.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
