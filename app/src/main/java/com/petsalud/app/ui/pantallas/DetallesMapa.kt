package com.petsalud.app.ui.pantallas

import com.petsalud.app.ui.componentes.abrirEnlace
import com.petsalud.app.domain.horarioEnEspanol
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.petsalud.app.data.nube.Campana
import com.petsalud.app.domain.Catalogo
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Veterinaria
import com.petsalud.app.domain.telefonoPrincipal
import com.petsalud.app.domain.textoPreguntaVacuna
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.BotonTonal
import com.petsalud.app.ui.componentes.Etiqueta
import com.petsalud.app.ui.componentes.LocaleMx
import com.petsalud.app.ui.componentes.abrirCalendario
import com.petsalud.app.ui.componentes.abrirRuta
import com.petsalud.app.ui.componentes.abrirSms
import com.petsalud.app.ui.componentes.abrirWhatsApp
import com.petsalud.app.ui.componentes.marcar
import com.petsalud.app.ui.theme.ColumnaCentrada
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FormatoCorto = DateTimeFormatter.ofPattern("d MMM", LocaleMx)

internal fun kilometros(km: Double): String =
    if (km < 1) "${(km * 1000).toInt()} m" else String.format(Locale.US, "%.1f km", km)

/** Un punto permanente (vigencia de un año o más) no se describe con fechas. */
internal fun esPermanente(c: Campana): Boolean = java.time.temporal.ChronoUnit.DAYS.between(c.inicio, c.fin) >= 364

internal fun fechasDe(c: Campana): String =
    if (esPermanente(c)) "Todo el año" else if (c.inicio == c.fin) c.inicio.format(FormatoCorto) else "${c.inicio.format(FormatoCorto)} – ${c.fin.format(FormatoCorto)}"

@Composable
fun DetalleVeterinariaPantalla(veterinaria: Veterinaria?, especie: Especie?) {
    var preguntar by rememberSaveable { mutableStateOf(false) }
    if (veterinaria == null) {
        NoEncontrado("Esta veterinaria ya no está en la lista. Vuelve al mapa y busca de nuevo.")
        return
    }
    Detalle { ContenidoVeterinaria(veterinaria) { preguntar = true } }
    if (preguntar) {
        DialogoPreguntar(especie, veterinaria.telefono, veterinaria.whatsapp, vacunaFija = null) { preguntar = false }
    }
}

/** Detalle dentro de la hoja del mapa: mismo contenido más un botón para volver a las tarjetas. */
@Composable
fun DetalleVeterinariaEnHoja(veterinaria: Veterinaria, especie: Especie?, alVolver: () -> Unit) {
    var preguntar by rememberSaveable { mutableStateOf(false) }
    DetalleHoja {
        ContenidoVeterinaria(veterinaria) { preguntar = true }
        BotonTonal("Volver a la lista", icono = Icons.AutoMirrored.Filled.ArrowBack) { alVolver() }
    }
    if (preguntar) {
        DialogoPreguntar(especie, veterinaria.telefono, veterinaria.whatsapp, vacunaFija = null) { preguntar = false }
    }
}

@Composable
private fun ContenidoVeterinaria(veterinaria: Veterinaria, alPreguntar: () -> Unit) {
    val contexto = LocalContext.current
    Text(veterinaria.nombre, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Dato(Icons.Filled.Place, listOfNotNull(veterinaria.direccion, veterinaria.distanciaKm?.let { kilometros(it) }).joinToString(" · ").ifEmpty { "Sin dirección registrada" })
    veterinaria.horario?.let { Dato(Icons.Filled.Schedule, horarioEnEspanol(it)) }
    Dato(Icons.Filled.Call, telefonoPrincipal(veterinaria.telefono) ?: "Sin teléfono registrado")
    BotonPrincipal("Cómo llegar", icono = Icons.Filled.Directions) {
        abrirRuta(contexto, veterinaria.lat, veterinaria.lng, veterinaria.nombre, veterinaria.direccion)
    }
    telefonoPrincipal(veterinaria.telefono)?.let { telefono ->
        BotonTonal("Llamar", icono = Icons.Filled.Call) { marcar(contexto, telefono) }
    }
    (veterinaria.whatsapp ?: telefonoPrincipal(veterinaria.telefono))?.let { numero ->
        BotonTonal("WhatsApp", icono = Icons.AutoMirrored.Outlined.Chat) { abrirWhatsApp(contexto, numero, "Hola, quisiera información sobre vacunas.") }
    }
    BotonTonal("Preguntar por una vacuna", icono = Icons.Outlined.Vaccines) { alPreguntar() }
}

/**
 * Prepara la pregunta "¿Tienen <vacuna>?" para WhatsApp, SMS o llamada. La app no envía nada: el usuario
 * revisa el mensaje y lo manda desde la otra app. Sin teléfono, WhatsApp y SMS dejan elegir el contacto.
 */
@Composable
fun DialogoPreguntar(
    especie: Especie?,
    telefono: String?,
    whatsapp: String?,
    vacunaFija: String?,
    alCerrar: () -> Unit,
) {
    val contexto = LocalContext.current
    var especieElegida by rememberSaveable { mutableStateOf(especie ?: Especie.PERRO) }
    var vacuna by rememberSaveable { mutableStateOf(vacunaFija) }
    val nombre = vacuna
    val texto = textoPreguntaVacuna(nombre ?: "…", especieElegida)
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Preguntar por una vacuna") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (vacunaFija == null) {
                    if (especie == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Especie.entries.forEach { e ->
                                FilterChip(especieElegida == e, { especieElegida = e; vacuna = null }, { Text(e.etiqueta) })
                            }
                        }
                    }
                    Catalogo.porEspecie(especieElegida).forEach { v ->
                        FilterChip(
                            selected = vacuna == v.nombre,
                            onClick = { vacuna = v.nombre },
                            label = { Text(v.nombre) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                if (nombre != null) {
                    Text("“$texto”", style = MaterialTheme.typography.bodyMedium)
                    BotonPrincipal("Escribir por WhatsApp", compacto = true) { abrirWhatsApp(contexto, whatsapp ?: telefono, texto); alCerrar() }
                    BotonTonal("Enviar SMS", compacto = true) { abrirSms(contexto, telefono, texto); alCerrar() }
                    telefonoPrincipal(telefono)?.let { numero ->
                        BotonTonal("Llamar", compacto = true) { marcar(contexto, numero); alCerrar() }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
    )
}

@Composable
fun DetalleCampanaPantalla(campana: Campana?) {
    if (campana == null) {
        NoEncontrado("Esta campaña ya no está vigente.")
        return
    }
    Detalle { ContenidoCampana(campana) }
}

/** Igual que la pantalla de campaña, pero dentro de la hoja del mapa. */
@Composable
fun DetalleCampanaEnHoja(campana: Campana, alVolver: () -> Unit) {
    DetalleHoja {
        ContenidoCampana(campana)
        BotonTonal("Volver a la lista", icono = Icons.AutoMirrored.Filled.ArrowBack) { alVolver() }
    }
}

@Composable
private fun ContenidoCampana(campana: Campana) {
    val contexto = LocalContext.current
    val c = MaterialTheme.colorScheme
    Text(campana.nombre, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    if (campana.verificada) {
        Etiqueta("Verificada", Icons.Filled.CheckCircle, c.tertiaryContainer, c.onTertiaryContainer)
    } else {
        Etiqueta("Sin verificar", Icons.Outlined.Info, c.surfaceContainerHighest, c.onSurface)
    }
    Dato(Icons.Filled.Event, fechasDe(campana))
    Dato(Icons.Filled.Schedule, campana.horario ?: "Sin horario publicado: confirma antes de ir")
    Dato(Icons.Filled.Place, campana.direccion)
    Dato(Icons.Outlined.Vaccines, "Para " + campana.especies.joinToString(" y ") { it.etiqueta.lowercase(LocaleMx) })
    campana.requisitos?.let { Dato(Icons.Outlined.Info, it) }
    Text("Responsable: ${campana.responsable}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    if (campana.fuente.startsWith("http")) {
        BotonTonal("Ver fuente oficial", compacto = true) { abrirEnlace(contexto, campana.fuente) }
    } else {
        Text("Fuente: ${campana.fuente}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
    BotonPrincipal("Cómo llegar", icono = Icons.Filled.Directions) {
        abrirRuta(contexto, campana.lat, campana.lng, campana.nombre, campana.direccion)
    }
    // A un punto permanente se puede ir cualquier día: no tiene una fecha que agendar.
    if (!esPermanente(campana)) BotonTonal("Agregar al calendario", icono = Icons.Filled.Event) {
        val dia = maxOf(campana.inicio, LocalDate.now())
        abrirCalendario(contexto, campana.nombre, dia.atTime(9, 0), campana.direccion)
    }
}

@Composable
private fun Detalle(contenido: @Composable () -> Unit) {
    ColumnaCentrada(maximo = 640.dp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { contenido() }
    }
}

/** La hoja ya tiene su propio desplazamiento: aquí no anidamos otro `verticalScroll`. */
@Composable
private fun DetalleHoja(contenido: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { contenido() }
}

@Composable
private fun Dato(icono: ImageVector, texto: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(texto, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NoEncontrado(mensaje: String) {
    Detalle { Text(mensaje, style = MaterialTheme.typography.bodyLarge) }
}
