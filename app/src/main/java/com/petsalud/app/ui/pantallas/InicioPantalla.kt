package com.petsalud.app.ui.pantallas

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petsalud.app.domain.CampanaCercana
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Urgencia
import com.petsalud.app.domain.edadTexto
import com.petsalud.app.domain.urgenciaDe
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.FotoMascota
import com.petsalud.app.ui.componentes.IlustracionVacia
import com.petsalud.app.ui.componentes.LocaleMx
import com.petsalud.app.ui.componentes.TituloSeccion
import com.petsalud.app.ui.theme.ClaseAncho
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.LocalClaseAncho
import com.petsalud.app.ui.theme.LocalReducirMovimiento
import com.petsalud.app.ui.theme.Petalo
import com.petsalud.app.ui.theme.azulMarca
import com.petsalud.app.ui.theme.sobreAzulMarca
import com.petsalud.app.ui.theme.textoNaranja
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val FormatoSaludo = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LocaleMx)

/** Inicio: la mascota elegida, su avance, lo que pide atención, una campaña y accesos al mapa. */
@Composable
fun InicioPantalla(
    mascotas: List<Mascota>,
    elegida: Mascota?,
    nombreUsuario: String?,
    carnet: DatosCarnet?,
    eventos: List<EventoAgenda>,
    campana: CampanaCercana?,
    alElegir: (String) -> Unit,
    alRegistrarMascota: () -> Unit,
    alNotificaciones: () -> Unit,
    alVerCarnet: () -> Unit,
    alResolver: (mascotaId: String) -> Unit,
    alCalendario: () -> Unit,
    alVerCampana: (String) -> Unit,
    alVeterinarias: () -> Unit,
    alCampanas: () -> Unit,
) {
    val hoy = remember { LocalDate.now() }
    val ancho = LocalClaseAncho.current == ClaseAncho.Expandida
    val c = MaterialTheme.colorScheme

    val cabecera: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    hoy.format(FormatoSaludo).replaceFirstChar { it.titlecase(LocaleMx) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
                Text(
                    if (nombreUsuario.isNullOrBlank()) "Hola" else "Hola, $nombreUsuario",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            FilledTonalIconButton(onClick = alNotificaciones, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Notifications, contentDescription = "Notificaciones")
            }
        }
    }

    if (mascotas.isEmpty()) {
        ColumnaCentrada(maximo = 520.dp) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                cabecera()
                IlustracionVacia(tamano = 180.dp)
                Text("Tu primera cartilla empieza aquí.", style = MaterialTheme.typography.titleLarge)
                BotonPrincipal("Registrar mascota", icono = Icons.Filled.Add, onClick = alRegistrarMascota)
            }
        }
        return
    }

    val principal: @Composable () -> Unit = {
        SelectorMascotas(mascotas, elegida?.id, alElegir, alRegistrarMascota)
        if (elegida != null && carnet != null) TarjetaEsquema(elegida.nombre, carnet, alVerCarnet)
        Recordatorios(eventos, alResolver, alCalendario)
    }
    val secundario: @Composable () -> Unit = {
        if (campana != null) TarjetaCampanaCercana(campana, alVerCampana)
        TituloSeccion("Explorar")
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Explorar("Veterinarias", Icons.Outlined.LocalHospital, alVeterinarias, Modifier.weight(1f).fillMaxHeight())
            Explorar("Campañas", Icons.Outlined.Campaign, alCampanas, Modifier.weight(1f).fillMaxHeight())
        }
    }

    ColumnaCentrada(maximo = if (ancho) 1100.dp else 640.dp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            cabecera()
            if (ancho) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { principal() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { secundario() }
                }
            } else {
                principal()
                secundario()
            }
        }
    }
}

/** Una pieza por mascota (galleta, nombre y "Raza · edad") y el botón para registrar otra. */
@Composable
fun SelectorMascotas(mascotas: List<Mascota>, elegida: String?, alElegir: (String) -> Unit, alRegistrar: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val hoy = remember { LocalDate.now() }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(mascotas, key = { it.id }) { m ->
            val marcada = m.id == elegida
            Surface(
                shape = FormaTarjeta,
                color = if (marcada) c.azulMarca else c.surfaceContainerLow,
                contentColor = if (marcada) c.sobreAzulMarca else c.onSurface,
                border = if (marcada) null else BorderStroke(1.dp, c.outlineVariant),
                modifier = Modifier.selectable(selected = marcada, role = Role.RadioButton, onClick = { alElegir(m.id) }),
            ) {
                Row(
                    Modifier.heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FotoMascota(40.dp, ruta = m.fotoUri, especie = m.especie, id = m.id)
                    Column(Modifier.widthIn(max = 220.dp)) {
                        Text(m.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${m.raza?.takeIf { it.isNotBlank() } ?: m.especie.etiqueta} · " +
                                edadTexto(m.nacimiento, hoy, m.nacimientoAproximado),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (alRegistrar != null) {
            item {
                Surface(
                    onClick = alRegistrar,
                    shape = FormaTarjeta,
                    color = c.surface,
                    border = BorderStroke(1.5.dp, c.outline),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "Registrar mascota", tint = c.primary)
                    }
                }
            }
        }
    }
}

/** Anillo con las vacunas aplicadas del total que le corresponden. */
@Composable
private fun TarjetaEsquema(nombre: String, carnet: DatosCarnet, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val objetivo = if (carnet.total == 0) 0f else carnet.aplicadas.toFloat() / carnet.total
    var visible by remember { mutableStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(objetivo) { visible = objetivo }
    val reducir = LocalReducirMovimiento.current
    val avance by animateFloatAsState(visible, if (reducir) snap() else tween(700), label = "anillo")
    val pendientes = when (carnet.pendientes) {
        0 -> "Sin pendientes"
        1 -> "1 por revisar"
        else -> "${carnet.pendientes} por revisar"
    }
    Surface(
        onClick = alTocar,
        shape = Petalo,
        color = c.azulMarca,
        contentColor = c.sobreAzulMarca,
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "Esquema de $nombre: ${carnet.aplicadas} de ${carnet.total} vacunas aplicadas. $pendientes. Ver carnet"
        },
    ) {
        // Poco ancho (320 dp o letra grande): anillo y título más chicos para no partir palabras.
        val densidad = LocalDensity.current
        val angosto = LocalConfiguration.current.screenWidthDp / densidad.fontScale < 360
        Row(
            Modifier.padding(if (angosto) 14.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (angosto) 12.dp else 18.dp),
        ) {
            Box(Modifier.size(if (angosto) 68.dp else 92.dp), contentAlignment = Alignment.Center) {
                val blanco = c.sobreAzulMarca
                Canvas(Modifier.fillMaxSize()) {
                    val grosor = 10.dp.toPx()
                    val arco = Size(size.width - grosor, size.height - grosor)
                    val origen = Offset(grosor / 2, grosor / 2)
                    drawArc(blanco.copy(alpha = 0.25f), 0f, 360f, false, origen, arco, style = Stroke(grosor))
                    drawArc(blanco, -90f, 360f * avance, false, origen, arco, style = Stroke(grosor, cap = StrokeCap.Round))
                }
                Text("${carnet.aplicadas}/${carnet.total}", style = if (angosto) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Esquema de $nombre", style = if (angosto) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                Text(pendientes, style = MaterialTheme.typography.bodyMedium)
            }
            if (!angosto) Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun Recordatorios(eventos: List<EventoAgenda>, alResolver: (String) -> Unit, alCalendario: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val hoy = remember { LocalDate.now() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TituloSeccion("Recordatorios", Modifier.weight(1f))
        TextButton(onClick = alCalendario, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ver todos") }
    }
    Surface(shape = FormaTarjeta, color = c.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        if (eventos.isEmpty()) {
            Text("Todo al día según sus registros.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        } else {
            Column {
                eventos.take(3).forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(color = c.outlineVariant)
                    val urgencia = urgenciaDe(e, hoy)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            iconoDeUrgencia(urgencia), contentDescription = null, modifier = Modifier.size(20.dp),
                            tint = if (urgencia == Urgencia.PROXIMA) c.primary else c.textoNaranja,
                        )
                        Column(Modifier.weight(1f)) {
                            Text("${e.vacunaNombre} · ${e.mascotaNombre}", style = MaterialTheme.typography.titleSmall)
                            Text(e.detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        }
                        val proxima = e.estado == Estado.PROXIMA
                        TextButton(
                            onClick = { if (proxima) alCalendario() else alResolver(e.mascotaId) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (proxima) "Calendario" else "Resolver") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaCampanaCercana(cercana: CampanaCercana, alTocar: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val campana = cercana.campana
    Surface(
        onClick = { alTocar(campana.id) },
        shape = FormaTarjeta,
        color = c.secondaryContainer,
        contentColor = c.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(campana.nombre, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(fechasDe(campana), cercana.distanciaKm?.let { "a ${kilometros(it)}" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun Explorar(texto: String, icono: ImageVector, alTocar: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = alTocar, shape = FormaTarjeta, color = c.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.heightIn(min = 88.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icono, contentDescription = null, tint = c.primary)
            Text(texto, style = MaterialTheme.typography.titleMedium)
        }
    }
}
