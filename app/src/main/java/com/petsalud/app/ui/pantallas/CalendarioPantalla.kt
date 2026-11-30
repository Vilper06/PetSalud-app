package com.petsalud.app.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Urgencia
import com.petsalud.app.domain.eventosAntesDe
import com.petsalud.app.domain.eventosDeMes
import com.petsalud.app.domain.eventosSinFecha
import com.petsalud.app.domain.urgenciaDe
import com.petsalud.app.ui.componentes.LocaleMx
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.textoVerde
import com.petsalud.app.ui.vm.AgendaViewModel
import com.petsalud.app.ui.vm.MascotasViewModel
import com.petsalud.app.ui.vm.vmPetSalud
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val FormatoDiaSemana = DateTimeFormatter.ofPattern("EEEE d MMM", LocaleMx)
private val FormatoMesCorto = DateTimeFormatter.ofPattern("MMM", LocaleMx)
private val DiasDeLaSemana = listOf("L", "M", "M", "J", "V", "S", "D")

/**
 * Calendario de todas las mascotas: "Antes de <mes>" para lo vencido, seguimientos del mes
 * con día grande y "Dónde vacunar", los refuerzos futuros de las vacunas al día y los que no tienen
 * fecha confirmada. Obtiene sus datos con
 * vmPetSalud { AgendaViewModel(it) }; la navegación solo pone las dos acciones.
 */
@Composable
fun CalendarioPantalla(
    alAbrirCartilla: (mascotaId: String) -> Unit,
    alDondeVacunar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val agenda = vmPetSalud { AgendaViewModel(it) }
    val eventos by agenda.eventosCalendario.collectAsStateWithLifecycle()
    val mascotasVm = vmPetSalud { MascotasViewModel(it) }
    val mascotas by mascotasVm.mascotas.collectAsStateWithLifecycle()
    val hoy = remember { LocalDate.now() }

    var soloUna by rememberSaveable { mutableStateOf(false) }
    var mascotaElegida by rememberSaveable { mutableStateOf<String?>(null) }
    var mes by remember { mutableStateOf(YearMonth.from(hoy)) }

    Box(modifier.fillMaxSize()) {
        ColumnaCentrada(maximo = 720.dp) {
            val lista = eventos
            val listaMascotas = mascotas.orEmpty()
            if (lista == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val elegida = mascotaElegida ?: listaMascotas.firstOrNull()?.id
                val base = if (soloUna && elegida != null) lista.filter { it.mascotaId == elegida } else lista
                CalendarioContenido(
                    base = base,
                    hayEventos = lista.isNotEmpty(),
                    hoy = hoy,
                    mes = mes,
                    alCambiarMes = { mes = it },
                    soloUna = soloUna,
                    alCambiarSoloUna = { soloUna = it },
                    mascotas = listaMascotas,
                    mascotaElegida = elegida,
                    alElegirMascota = { mascotaElegida = it },
                    alAbrirCartilla = alAbrirCartilla,
                    alDondeVacunar = alDondeVacunar,
                )
            }
        }
    }
}

@Composable
private fun CalendarioContenido(
    base: List<EventoAgenda>,
    hayEventos: Boolean,
    hoy: LocalDate,
    mes: YearMonth,
    alCambiarMes: (YearMonth) -> Unit,
    soloUna: Boolean,
    alCambiarSoloUna: (Boolean) -> Unit,
    mascotas: List<Mascota>,
    mascotaElegida: String?,
    alElegirMascota: (String) -> Unit,
    alAbrirCartilla: (String) -> Unit,
    alDondeVacunar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val delMes = eventosDeMes(base, mes)
    // Un refuerzo futuro no es una dosis vencida: nunca se muestra en la sección "Antes de <mes>".
    val antes = eventosAntesDe(base, mes).filterNot { it.esRefuerzoAlDia }
    val sinFecha = eventosSinFecha(base)
    val nombreMes = nombreDeMes(mes)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "filtro") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false to "Todas las mascotas", true to "Una mascota").forEachIndexed { i, (valor, etiqueta) ->
                    SegmentedButton(
                        selected = soloUna == valor,
                        onClick = { alCambiarSoloUna(valor) },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = c.primaryContainer, activeContentColor = c.onPrimaryContainer, activeBorderColor = c.primary),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(etiqueta, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        if (soloUna) {
            item(key = "chips") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    mascotas.forEach { m ->
                        FilterChip(
                            selected = m.id == mascotaElegida,
                            onClick = { alElegirMascota(m.id) },
                            label = { Text(m.nombre) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }
        item(key = "mes") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { alCambiarMes(mes.minusMonths(1)) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Mes anterior")
                }
                Text(
                    "${nombreMes.replaceFirstChar { it.titlecase(LocaleMx) }} ${mes.year}",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = { alCambiarMes(mes.plusMonths(1)) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Mes siguiente")
                }
            }
        }
        item(key = "cuadricula") { CuadriculaMes(mes, hoy, delMes) }

        if (antes.isNotEmpty()) {
            item(key = "titulo-antes") { TituloCalendario("Antes de $nombreMes") }
            items(antes, key = { "antes-${it.mascotaId}-${it.vacunaNombre}-${it.fecha}" }) { e ->
                EventoTarjeta(e, hoy, alAbrirCartilla, alDondeVacunar)
            }
        }

        item(key = "titulo-mes") {
            TituloCalendario(
                "${nombreMes.replaceFirstChar { it.titlecase(LocaleMx) }} · " +
                    if (delMes.size == 1) "1 seguimiento" else "${delMes.size} seguimientos",
            )
        }
        if (delMes.isEmpty()) {
            item(key = "vacio-mes") {
                Text(
                    if (hayEventos) "Sin seguimientos este mes." else "Aún no hay seguimientos. Cuando registres una mascota, aparecerán aquí sus próximas vacunas.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                )
            }
        } else {
            items(delMes, key = { "mes-${it.mascotaId}-${it.vacunaNombre}-${it.fecha}" }) { e ->
                EventoTarjeta(e, hoy, alAbrirCartilla, alDondeVacunar)
            }
        }

        if (sinFecha.isNotEmpty()) {
            item(key = "titulo-sin-fecha") { TituloCalendario("Sin fecha: consulta con tu veterinario") }
            items(sinFecha, key = { "sin-${it.mascotaId}-${it.vacunaNombre}" }) { e ->
                EventoTarjeta(e, hoy, alAbrirCartilla, alDondeVacunar)
            }
        }

        item(key = "pie") {
            Text(
                "Las fechas son orientativas. Confirma cada seguimiento con tu veterinario.",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TituloCalendario(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
}

/** Cuadrícula del mes (lunes primero). Los días con refuerzos al día llevan un punto verde y se anuncian. */
@Composable
private fun CuadriculaMes(mes: YearMonth, hoy: LocalDate, delMes: List<EventoAgenda>) {
    val c = MaterialTheme.colorScheme
    val porDia = delMes.mapNotNull { it.fecha }.groupingBy { it.dayOfMonth }.eachCount()
    val refuerzosPorDia = delMes.filter { it.esRefuerzoAlDia }.mapNotNull { it.fecha }.map { it.dayOfMonth }.toSet()
    val inicio = mes.atDay(1).dayOfWeek.value - 1
    val dias: List<Int?> = List(inicio) { null } + (1..mes.lengthOfMonth()).map { it }
    val celdas = dias + List((7 - dias.size % 7) % 7) { null }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DiasDeLaSemana.forEach { d ->
                Text(d, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
        celdas.chunked(7).forEach { semana ->
            Row(Modifier.fillMaxWidth()) {
                semana.forEach { dia ->
                    Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        if (dia != null) {
                            DiaDelMes(
                                dia,
                                porDia[dia] ?: 0,
                                esHoy = YearMonth.from(hoy) == mes && dia == hoy.dayOfMonth,
                                esRefuerzo = dia in refuerzosPorDia,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaDelMes(dia: Int, seguimientos: Int, esHoy: Boolean, esRefuerzo: Boolean) {
    val c = MaterialTheme.colorScheme
    val descripcion = if (seguimientos == 0) {
        "Día $dia"
    } else {
        "Día $dia, ${if (seguimientos == 1) "1 seguimiento" else "$seguimientos seguimientos"}" +
            if (esRefuerzo) ", próximo refuerzo" else ""
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = descripcion },
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (esHoy) c.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                dia.toString(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (esHoy || seguimientos > 0) FontWeight.Bold else FontWeight.Normal,
                color = if (esHoy) c.onPrimaryContainer else c.onSurface,
            )
        }
        Box(
            Modifier.size(6.dp).clip(CircleShape).background(
                if (esRefuerzo) c.textoVerde else if (seguimientos > 0) c.secondary else Color.Transparent,
            ),
        )
    }
}

/** Tarjeta de un seguimiento: día grande, estado (ícono + texto), mascota, vacuna y las dos acciones. */
@Composable
private fun EventoTarjeta(
    evento: EventoAgenda,
    hoy: LocalDate,
    alAbrirCartilla: (String) -> Unit,
    alDondeVacunar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val urgencia = urgenciaDe(evento, hoy)
    // El refuerzo de una vacuna al día no es un aviso urgente: lleva calendario y verde, no rojo ni naranja.
    val esRefuerzo = evento.esRefuerzoAlDia
    val icono = if (esRefuerzo) Icons.Filled.CalendarMonth else iconoDeUrgencia(urgencia)
    val colorEstado = if (esRefuerzo) c.textoVerde else c.primary
    val etiqueta = if (esRefuerzo) "Próximo refuerzo" else etiquetaDeUrgencia(urgencia)
    Surface(shape = FormaTarjeta, color = c.surfaceContainerLow, contentColor = c.onSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DiaGrande(evento.fecha)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(icono, contentDescription = null, modifier = Modifier.size(18.dp), tint = colorEstado)
                        Text(etiqueta, style = MaterialTheme.typography.labelLarge, color = colorEstado)
                    }
                    Text("${evento.mascotaNombre} · ${evento.vacunaNombre}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        evento.fecha?.let { it.format(FormatoDiaSemana).replaceFirstChar { ch -> ch.titlecase(LocaleMx) } } ?: "Sin fecha confirmada",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                    Text(
                        if (esRefuerzo) "Fecha calculada con la dosis registrada." else evento.detalle,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { alAbrirCartilla(evento.mascotaId) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Ver cartilla", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = alDondeVacunar, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Dónde vacunar", style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Día y mes en un recuadro: el día es lo primero que se lee. Sin fecha, un ícono de calendario. */
@Composable
private fun DiaGrande(fecha: LocalDate?) {
    val c = MaterialTheme.colorScheme
    Surface(shape = FormaTarjeta, color = c.surfaceContainerHigh, modifier = Modifier.size(64.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (fecha == null) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = c.onSurfaceVariant)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fecha.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall)
                    Text(fecha.format(FormatoMesCorto).uppercase(LocaleMx), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** Ícono de la urgencia: siempre acompañado de texto (nunca solo color). */
internal fun iconoDeUrgencia(urgencia: Urgencia): ImageVector = when (urgencia) {
    Urgencia.VENCIDA -> Icons.Filled.ErrorOutline
    Urgencia.PENDIENTE -> Icons.Filled.NotificationsActive
    Urgencia.REQUIERE_REVISION -> Icons.AutoMirrored.Filled.HelpOutline
    Urgencia.PROXIMA -> Icons.Filled.Schedule
    Urgencia.AL_DIA -> Icons.Filled.CheckCircle
}

internal fun etiquetaDeUrgencia(urgencia: Urgencia): String = when (urgencia) {
    Urgencia.VENCIDA -> "Vencida"
    Urgencia.PENDIENTE -> "Toca hoy"
    Urgencia.REQUIERE_REVISION -> "Requiere revisión"
    Urgencia.PROXIMA -> "Próxima"
    Urgencia.AL_DIA -> "Al día"
}

private fun nombreDeMes(mes: YearMonth): String = mes.month.getDisplayName(TextStyle.FULL, LocaleMx)
