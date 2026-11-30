package com.petsalud.app.ui.pantallas

import com.petsalud.app.ui.componentes.DialogoHora
import com.petsalud.app.avisos.programarRecordatorioCita
import com.petsalud.app.avisos.Notificaciones
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.Manifest
import com.petsalud.app.ui.theme.textoNaranja
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petsalud.app.domain.AccionPropuesta
import com.petsalud.app.domain.ContextoMascota
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.Rol
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.Veterinaria
import com.petsalud.app.domain.respuestaQueLeToca
import com.petsalud.app.ui.componentes.ConIdiomaEspanol
import com.petsalud.app.ui.componentes.opcionesDeEntrada
import com.petsalud.app.ui.componentes.abrirCalendario
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.vm.AsistenteViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val FormatoCita = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/**
 * Chat del asistente. Las acciones aparecen como tarjetas y solo se ejecutan al tocar "Confirmar".
 * Sin IA, los botones de abajo hacen lo mismo con un formulario sencillo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AsistentePantalla(
    vm: AsistenteViewModel,
    mascotas: List<Mascota>,
    elegida: Mascota?,
    aplicaciones: List<VacunaAplicada>,
    contextoMascotas: List<ContextoMascota>,
    veterinarias: List<Veterinaria>,
    alVerCartilla: (String) -> Unit,
    alBuscarVeterinarias: (String?) -> Unit,
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val vibracion = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    var texto by rememberSaveable { mutableStateOf("") }
    var agendando by rememberSaveable { mutableStateOf(false) }
    var preguntando by rememberSaveable { mutableStateOf(false) }
    var disponibilidad by remember { mutableStateOf<Pair<String, AccionPropuesta.PreguntarDisponibilidad>?>(null) }
    val lista = rememberLazyListState()

    LaunchedEffect(estado.mensajes.size, estado.pensando) {
        if (estado.mensajes.isNotEmpty()) lista.animateScrollToItem(estado.mensajes.size)
    }

    fun enviar() {
        if (texto.isBlank() || estado.pensando) return
        vm.preguntar(texto, contextoMascotas)
        texto = ""
    }

    /** Abre el calendario y deja un recordatorio propio una hora antes (existe aunque no se guarde el evento). */
    fun agendar(clave: String, accion: AccionPropuesta.AgendarCita) {
        val nombre = mascotas.firstOrNull { it.id == accion.mascotaId }?.nombre
        val abierto = abrirCalendario(contexto, accion.motivo + (nombre?.let { " — $it" } ?: ""), accion.cuando, accion.lugar)
        val cuando = accion.cuando
        val programado = cuando != null && programarRecordatorioCita(contexto, accion.mascotaId, accion.motivo, cuando) != null
        if (abierto || programado) vm.resolver(clave, true)
        if (programado) {
            vm.responder(
                if (Notificaciones.permisoConcedido(contexto)) "Te avisaré una hora antes de la cita."
                else "Sin permiso de notificaciones no verás el recordatorio.",
            )
        }
    }
    var citaPendiente by remember { mutableStateOf<Pair<String, AccionPropuesta.AgendarCita>?>(null) }
    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        citaPendiente?.let { (clave, accion) -> agendar(clave, accion) }
        citaPendiente = null
    }

    fun confirmar(clave: String, accion: AccionPropuesta) {
        vibracion.performHapticFeedback(HapticFeedbackType.LongPress)
        when (accion) {
            is AccionPropuesta.AgendarCita -> {
                if (accion.cuando != null && !Notificaciones.permisoConcedido(contexto)) {
                    citaPendiente = clave to accion
                    pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    agendar(clave, accion)
                }
            }
            // Se elige el canal antes de salir; la tarjeta queda resuelta al cerrar el diálogo.
            is AccionPropuesta.PreguntarDisponibilidad -> disponibilidad = clave to accion
            is AccionPropuesta.VerCartilla -> {
                vm.resolver(clave, true)
                if (mascotas.any { it.id == accion.mascotaId }) alVerCartilla(accion.mascotaId)
                else vm.responder("No encontré esa mascota.")
            }
            is AccionPropuesta.BuscarVeterinarias -> {
                vm.resolver(clave, true)
                alBuscarVeterinarias(accion.consulta)
            }
        }
    }

    ColumnaCentrada(maximo = 720.dp) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Asistente", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text(
                    "Orientativo; decide tu veterinario. No escribas datos personales.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
                if (!vm.disponible || estado.error != null) {
                    Text(
                        estado.error ?: "Sin conexión al asistente: usa los botones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textoNaranja,
                    )
                }
            }
            LazyColumn(
                state = lista,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    if (estado.mensajes.isEmpty()) Text("¿En qué te ayudo?", style = MaterialTheme.typography.titleLarge)
                }
                estado.mensajes.forEachIndexed { i, mensaje ->
                    item(key = i) {
                        val mio = mensaje.rol == Rol.USUARIO
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mio) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (mensaje.texto.isNotBlank()) {
                                Surface(
                                    shape = FormaTarjeta,
                                    color = if (mio) c.primaryContainer else c.surfaceContainerHigh,
                                    contentColor = if (mio) c.onPrimaryContainer else c.onSurface,
                                    modifier = Modifier.widthIn(max = 480.dp),
                                ) { Text(mensaje.texto, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge) }
                            }
                            mensaje.acciones.forEachIndexed { j, accion ->
                                val clave = "$i:$j"
                                TarjetaAccion(
                                    accion = accion,
                                    mascotas = mascotas,
                                    resuelta = estado.resueltas[clave],
                                    alConfirmar = { confirmar(clave, accion) },
                                    alCancelar = { vm.resolver(clave, false) },
                                )
                            }
                        }
                    }
                }
                if (estado.pensando) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            FlowRow(
                Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val chip = Modifier.heightIn(min = 48.dp)
                AssistChip(onClick = { agendando = true }, label = { Text("Agendar chequeo") }, modifier = chip)
                AssistChip(
                    onClick = {
                        val mascota = elegida
                        if (mascota == null) {
                            vm.responder("Primero registra a tu mascota.")
                        } else {
                            val respaldo = respuestaQueLeToca(mascota, aplicaciones, LocalDate.now())
                            val pregunta = "¿Qué vacuna le toca a ${mascota.nombre}?"
                            if (vm.disponible) {
                                vm.preguntar(pregunta, contextoMascotas, respaldo)
                            } else {
                                vm.anotar(pregunta)
                                vm.responder(respaldo, listOf(AccionPropuesta.VerCartilla(mascota.id)))
                            }
                        }
                    },
                    label = { Text("¿Qué vacuna le toca?") },
                    modifier = chip,
                )
                AssistChip(onClick = { preguntando = true }, label = { Text("Preguntar por una vacuna") }, modifier = chip)
                AssistChip(onClick = { alBuscarVeterinarias(null) }, label = { Text("Veterinarias cerca") }, modifier = chip)
            }
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = Entrada.filtrar(TipoCampo.NOTAS, it) },
                    placeholder = { Text("Escribe tu pregunta") },
                    enabled = vm.disponible,
                    maxLines = 4,
                    shape = FormaTarjeta,
                    keyboardOptions = opcionesDeEntrada(TipoCampo.NOTAS, ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { enviar() }),
                    modifier = Modifier.weight(1f),
                )
                FilledIconButton(onClick = { enviar() }, enabled = vm.disponible && texto.isNotBlank() && !estado.pensando, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                }
            }
        }
    }

    if (agendando) {
        DialogoCita(mascotas, elegida?.id, alCerrar = { agendando = false }) { accion ->
            agendando = false
            vm.anotar("Agendar chequeo")
            vm.responder("Revisa la cita y confirma.", listOf(accion))
        }
    }
    if (preguntando) {
        DialogoPreguntar(elegida?.especie, telefono = null, whatsapp = null, vacunaFija = null) { preguntando = false }
    }
    disponibilidad?.let { (clave, accion) ->
        // El teléfono de la veterinaria lo pone la app (de la lista del mapa), no el modelo.
        val conocida = accion.veterinaria?.takeIf { it.isNotBlank() }?.let { nombre ->
            veterinarias.firstOrNull { it.nombre.contains(nombre, ignoreCase = true) }
        }
        DialogoPreguntar(
            especie = accion.especie ?: elegida?.especie ?: Especie.PERRO,
            telefono = conocida?.telefono ?: accion.telefono,
            whatsapp = conocida?.whatsapp,
            vacunaFija = accion.vacuna,
        ) {
            vm.resolver(clave, true)
            disponibilidad = null
        }
    }
}

@Composable
private fun TarjetaAccion(
    accion: AccionPropuesta,
    mascotas: List<Mascota>,
    resuelta: Boolean?,
    alConfirmar: () -> Unit,
    alCancelar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    fun nombre(id: String?) = mascotas.firstOrNull { it.id == id }?.nombre
    val (titulo, detalle) = when (accion) {
        is AccionPropuesta.AgendarCita -> "Agregar al calendario" to listOfNotNull(
            accion.motivo, nombre(accion.mascotaId), accion.cuando?.format(FormatoCita), accion.lugar,
        ).joinToString(" · ")
        is AccionPropuesta.PreguntarDisponibilidad -> "Preguntar por una vacuna" to
            listOfNotNull(accion.vacuna, accion.veterinaria).joinToString(" · ")
        is AccionPropuesta.VerCartilla -> "Ver cartilla" to (nombre(accion.mascotaId) ?: "Mascota")
        is AccionPropuesta.BuscarVeterinarias -> "Buscar veterinarias" to (accion.consulta ?: "Cerca de ti")
    }
    Surface(
        shape = FormaTarjeta,
        color = c.surfaceContainerLow,
        border = BorderStroke(1.dp, c.primary),
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(detalle, style = MaterialTheme.typography.bodyMedium)
            if (resuelta == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = alConfirmar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Confirmar") }
                    TextButton(onClick = alCancelar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (resuelta) Icons.Filled.Check else Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(if (resuelta) "Hecho" else "Cancelada", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Formulario sin IA para una cita: mascota, motivo, día y hora. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoCita(
    mascotas: List<Mascota>,
    inicial: String?,
    alCerrar: () -> Unit,
    alListo: (AccionPropuesta.AgendarCita) -> Unit,
) {
    val hoy = remember { LocalDate.now() }
    var mascota by rememberSaveable { mutableStateOf(inicial) }
    var motivo by rememberSaveable { mutableStateOf("Chequeo") }
    var dia by rememberSaveable { mutableStateOf(hoy.plusDays(1).toEpochDay()) }
    var minutos by rememberSaveable { mutableStateOf(10 * 60) }
    var eligiendoDia by remember { mutableStateOf(false) }
    var eligiendoHora by remember { mutableStateOf(false) }
    val cuando = LocalDateTime.of(LocalDate.ofEpochDay(dia), LocalTime.of(minutos / 60, minutos % 60))

    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Agendar chequeo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mascotas.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        mascotas.forEach { m -> FilterChip(mascota == m.id, { mascota = m.id }, { Text(m.nombre) }) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Chequeo", "Vacuna").forEach { m -> FilterChip(motivo == m, { motivo = m }, { Text(m) }) }
                }
                TextButton(onClick = { eligiendoDia = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Día: ${MotorVacunas.formatoFecha(cuando.toLocalDate())}")
                }
                TextButton(onClick = { eligiendoHora = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Hora: %02d:%02d".format(cuando.hour, cuando.minute))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { alListo(AccionPropuesta.AgendarCita(mascota ?: mascotas.firstOrNull()?.id, motivo, cuando, null)) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Revisar") }
        },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
    )
    if (eligiendoDia) {
        ConIdiomaEspanol {
            val estado = rememberDatePickerState(
                initialSelectedDateMillis = cuando.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            )
            DatePickerDialog(
                onDismissRequest = { eligiendoDia = false },
                confirmButton = {
                    TextButton(onClick = {
                        estado.selectedDateMillis?.let { dia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                        eligiendoDia = false
                    }) { Text("Aceptar") }
                },
            ) { DatePicker(state = estado) }
        }
    }
    if (eligiendoHora) {
        DialogoHora(
            inicial = cuando.toLocalTime(),
            alElegir = { minutos = it.hour * 60 + it.minute; eligiendoHora = false },
            alCerrar = { eligiendoHora = false },
        )
    }
}
