package com.petsalud.app.ui.pantallas

import com.petsalud.app.ui.carnet.retirarCarnetEnLinea
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.DuenoCarnet
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.EstadoVacuna
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.PESO_MAXIMO_KG
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.domain.armarCarnet
import com.petsalud.app.domain.edadTexto
import com.petsalud.app.domain.parsearPeso
import com.petsalud.app.domain.textoQr
import com.petsalud.app.ui.carnet.CodigoQr
import com.petsalud.app.ui.carnet.FormatoCarnet
import com.petsalud.app.ui.carnet.compartirCarnet
import com.petsalud.app.ui.componentes.Etiqueta
import com.petsalud.app.ui.componentes.FotoMascota
import com.petsalud.app.ui.componentes.despejarSnackbar
import com.petsalud.app.ui.componentes.opcionesDeEntrada
import com.petsalud.app.ui.theme.ClaseAncho
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.LocalClaseAncho
import com.petsalud.app.ui.theme.Petalo
import com.petsalud.app.ui.theme.azulMarca
import com.petsalud.app.ui.theme.sobreAzulMarca
import com.petsalud.app.ui.theme.textoNaranja
import com.petsalud.app.ui.theme.textoVerde
import com.petsalud.app.ui.vm.CartillaUi
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val Pestanas = listOf("Todas", "Pendientes", "Historial")

/** Carnet digital: tarjeta con QR, tres datos y la línea de tiempo de vacunas. [pestana]: 0, 1 o 2. */
@Composable
fun CarnetPantalla(
    mascotas: List<Mascota>,
    cartilla: CartillaUi,
    dueno: DuenoCarnet?,
    pestana: Int,
    alCambiarPestana: (Int) -> Unit,
    alElegir: (String) -> Unit,
    alRegistrarVacuna: () -> Unit,
    alCorregir: (aplicacionId: String) -> Unit,
    alEditar: () -> Unit,
    alCambiarPeso: (mascotaId: String, pesoKg: Double?) -> Unit,
    alMostrarQr: () -> Unit,
    alDondeVacunar: () -> Unit,
    alVerFuentes: () -> Unit,
    alFallar: (String) -> Unit,
) {
    val hoy = remember { LocalDate.now() }
    val mascota = cartilla.mascota
    val datos = remember(mascota, cartilla.aplicaciones, dueno) { armarCarnet(mascota, cartilla.aplicaciones, dueno, hoy) }
    val c = MaterialTheme.colorScheme
    val dosPaneles = LocalClaseAncho.current == ClaseAncho.Expandida

    val resumen: @Composable () -> Unit = {
        Cabecera(mascota, alMostrarQr, alFallar)
        if (mascotas.size > 1) SelectorMascotas(mascotas, mascota.id, alElegir, alRegistrar = null)
        TarjetaCarnet(datos, hoy, alEditar, alMostrarQr, alCambiarPeso)
        MasDatos(mascota)
    }
    val linea: @Composable () -> Unit = {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Pestanas.forEachIndexed { i, texto ->
                SegmentedButton(
                    selected = pestana == i,
                    onClick = { alCambiarPestana(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, Pestanas.size),
                    icon = {},
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = c.primaryContainer,
                        activeContentColor = c.onPrimaryContainer,
                        activeBorderColor = c.primary,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(texto, style = if (esAngosto()) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        when (pestana) {
            2 -> HistorialDeVacunas(cartilla, alCorregir)
            else -> LineaDeTiempo(cartilla, soloPendientes = pestana == 1, alDondeVacunar = alDondeVacunar)
        }
        TextButton(onClick = alVerFuentes, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Fechas orientativas · ver fuentes del esquema")
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (dosPaneles) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(
                    Modifier.weight(0.8f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) { resumen() }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) { linea() }
            }
        } else {
            ColumnaCentrada(maximo = 640.dp) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    resumen()
                    linea()
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = alRegistrarVacuna,
            // Material borra la semántica del texto del FAB: la descripción va en el ícono.
            icon = { Icon(Icons.Filled.Add, contentDescription = "Registrar vacuna") },
            text = { Text("Registrar vacuna", style = MaterialTheme.typography.titleMedium) },
            containerColor = c.secondary,
            contentColor = c.onSecondary,
            modifier = Modifier.align(Alignment.BottomEnd).despejarSnackbar().padding(16.dp),
        )
    }
}

@Composable
private fun Cabecera(mascota: Mascota, alMostrarQr: () -> Unit, alFallar: (String) -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    fun compartir(formato: FormatoCarnet) {
        menu = false
        alcance.launch {
            try {
                compartirCarnet(contexto, mascota.id, formato)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                alFallar("No se pudo preparar el carnet.")
            }
        }
    }
    fun retirar() {
        menu = false
        alcance.launch {
            val mensaje = try {
                if (retirarCarnetEnLinea(contexto, mascota.id)) "Se retiró el enlace del carnet." else "No hay un enlace publicado."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "No se pudo retirar. Revisa tu conexión."
            }
            alFallar(mensaje)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Carnet digital", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
        Box {
            FilledTonalIconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Share, contentDescription = "Compartir carnet")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf<Pair<String, () -> Unit>>(
                    "Compartir carnet (PDF)" to { compartir(FormatoCarnet.PDF) },
                    "Compartir imagen" to { compartir(FormatoCarnet.IMAGEN) },
                    "Compartir texto" to { compartir(FormatoCarnet.TEXTO) },
                    "Mostrar QR" to { menu = false; alMostrarQr() },
                    "Retirar enlace en línea" to { retirar() },
                ).forEach { (texto, accion) ->
                    DropdownMenuItem(text = { Text(texto) }, onClick = accion, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
    }
}

@Composable
private fun TarjetaCarnet(
    datos: DatosCarnet,
    hoy: LocalDate,
    alEditar: () -> Unit,
    alMostrarQr: () -> Unit,
    alCambiarPeso: (String, Double?) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val m = datos.mascota
    val texto = remember(datos) { textoQr(datos) }
    var editandoPeso by rememberSaveable { mutableStateOf(false) }
    var pesoTexto by rememberSaveable { mutableStateOf("") }
    Surface(shape = Petalo, color = c.azulMarca, contentColor = c.sobreAzulMarca, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Editar datos de la mascota", onClick = alEditar),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FotoMascota(56.dp, ruta = m.fotoUri, especie = m.especie, id = m.id)
                    Text(m.nombre, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        listOf(
                            m.raza?.takeIf { it.isNotBlank() } ?: m.especie.etiqueta,
                            m.sexo.etiqueta,
                            edadTexto(m.nacimiento, hoy, m.nacimientoAproximado),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    m.microchip?.takeIf { it.isNotBlank() }?.let { Text("Microchip $it", style = MaterialTheme.typography.bodySmall) }
                    Text("Editar ›", style = MaterialTheme.typography.labelLarge)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "Mostrar QR", onClick = alMostrarQr),
                ) { CodigoQr(texto, tamano = 104.dp) }
            }
            val peso = m.pesoKg?.let { kg -> (if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()) + " kg" } ?: "—"
            // Solo Peso es botón. Aplicadas y Pendientes son datos de solo lectura.
            if (esAngosto()) {
                PesoBoton(peso, Modifier.fillMaxWidth()) { pesoTexto = m.pesoKg?.toString().orEmpty(); editandoPeso = true }
                DatoEnFila("Aplicadas", "${datos.aplicadas} de ${datos.total}")
                DatoEnFila("Pendientes", "${datos.pendientes}")
            } else {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PesoBoton(peso, Modifier.weight(1f).fillMaxHeight()) { pesoTexto = m.pesoKg?.toString().orEmpty(); editandoPeso = true }
                    Dato("Aplicadas", "${datos.aplicadas} de ${datos.total}", Modifier.weight(1f).fillMaxHeight())
                    Dato("Pendientes", "${datos.pendientes}", Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
    if (editandoPeso) {
        val valor = parsearPeso(pesoTexto)
        val aviso = when {
            pesoTexto.isNotBlank() && (valor == null || valor > PESO_MAXIMO_KG) -> "Escribe un peso entre 0 y ${PESO_MAXIMO_KG.toInt()} kg"
            else -> null
        }
        AlertDialog(
            onDismissRequest = { editandoPeso = false },
            title = { Text("Editar peso") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Peso de ${m.nombre} en kilogramos. Déjalo vacío para quitarlo.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pesoTexto,
                        onValueChange = { pesoTexto = Entrada.filtrar(TipoCampo.PESO, it) },
                        label = { Text("Peso (kg)") },
                        singleLine = true,
                        isError = aviso != null,
                        supportingText = { Text(aviso ?: "Usa punto o coma decimal.") },
                        keyboardOptions = opcionesDeEntrada(TipoCampo.PESO),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (aviso == null) {
                            alCambiarPeso(m.id, valor)
                            editandoPeso = false
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editandoPeso = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
            },
        )
    }
}

/** Dato de Peso con apariencia de tarjeta y acción de edición (táctil de 48 dp). */
@Composable
private fun PesoBoton(valor: String, modifier: Modifier = Modifier, alEditar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = alEditar,
        shape = RoundedCornerShape(14.dp),
        color = c.sobreAzulMarca.copy(alpha = 0.14f),
        contentColor = c.sobreAzulMarca,
        modifier = modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { },
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Peso", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(valor, style = MaterialTheme.typography.titleMedium)
            }
            Icon(Icons.Filled.Edit, contentDescription = "Editar peso", modifier = Modifier.size(18.dp))
        }
    }
}

/** Antes "Mi mascota": los datos sueltos ahora viven aquí, plegados para no recargar la tarjeta. */
@Composable
private fun MasDatos(m: Mascota) {
    val c = MaterialTheme.colorScheme
    var abierto by rememberSaveable { mutableStateOf(false) }
    Surface(shape = FormaTarjeta, color = c.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            TextButton(
                onClick = { abierto = !abierto },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
            ) {
                Text(if (abierto) "Menos datos" else "Más datos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(
                    if (abierto) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (abierto) "Ocultar más datos" else "Ver más datos",
                )
            }
            if (abierto) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilaDato("Nacimiento", MotorVacunas.formatoFecha(m.nacimiento) + if (m.nacimientoAproximado) " (aprox.)" else "")
                    m.raza?.takeIf { it.isNotBlank() }?.let { FilaDato("Raza", it) }
                    m.microchip?.takeIf { it.isNotBlank() }?.let { FilaDato("Microchip", it) }
                    m.notas?.takeIf { it.isNotBlank() }?.let { FilaDato("Notas", it) }
                    m.esterilizada?.let { FilaDato("Esterilizada", if (it) "Sí" else "No") }
                }
            }
        }
    }
}

@Composable
private fun FilaDato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(valor, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.sobreAzulMarca.copy(alpha = 0.14f))
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(etiqueta, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun esAngosto(): Boolean = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 360

/** Versión de [Dato] para poco ancho: etiqueta a la izquierda y valor a la derecha, en menos altura. */
@Composable
private fun DatoEnFila(etiqueta: String, valor: String) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.sobreAzulMarca.copy(alpha = 0.14f))
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        Text(valor, style = MaterialTheme.typography.titleSmall)
    }
}

private val OrdenEstado = listOf(Estado.PENDIENTE, Estado.REQUIERE_REVISION, Estado.PROXIMA, Estado.APLICADA, Estado.NO_APLICA)

@Composable
private fun LineaDeTiempo(cartilla: CartillaUi, soloPendientes: Boolean, alDondeVacunar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val estados = cartilla.estados
        .filter { !soloPendientes || it.estado == Estado.PENDIENTE || it.estado == Estado.REQUIERE_REVISION }
        .sortedWith(compareBy({ OrdenEstado.indexOf(it.estado) }, { it.fechaObjetivo ?: LocalDate.MAX }))
    if (cartilla.aplicaciones.isEmpty() && cartilla.estados.any { it.estado == Estado.REQUIERE_REVISION }) {
        Text("Sin historial: consulta con tu veterinario antes de vacunar.", style = MaterialTheme.typography.titleSmall)
    }
    if (estados.isEmpty()) {
        Text("Nada pendiente según sus registros.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
    }
    Column {
        estados.forEach { e ->
            val ultima = cartilla.aplicaciones.filter { it.vacunaId == e.vacuna.id }.maxByOrNull { it.fecha }
            ElementoLinea(e, ultima?.fecha, alDondeVacunar)
        }
    }
}

@Composable
private fun ElementoLinea(estado: EstadoVacuna, aplicada: LocalDate?, alDondeVacunar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val vista = when (estado.estado) {
        Estado.PENDIENTE -> VistaLinea(
            if (estado.diasDeAtraso > 0) "Vencida" else "Pendiente", Icons.Filled.ErrorOutline, c.secondaryContainer, c.textoNaranja,
        )
        Estado.PROXIMA -> VistaLinea("Próxima", Icons.Filled.Schedule, c.primaryContainer, c.primary)
        Estado.APLICADA -> VistaLinea("Aplicada", Icons.Filled.CheckCircle, c.tertiaryContainer, c.textoVerde)
        Estado.REQUIERE_REVISION -> VistaLinea("Revisar", Icons.AutoMirrored.Filled.HelpOutline, c.surfaceContainerHighest, c.onSurfaceVariant)
        Estado.NO_APLICA -> VistaLinea("No aplica", Icons.Filled.RemoveCircleOutline, c.surfaceContainerHighest, c.onSurfaceVariant)
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Punto y línea: decorativos; el estado se lee en la etiqueta.
        Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 22.dp).size(12.dp).clip(CircleShape).background(vista.color))
            Box(Modifier.width(2.dp).weight(1f).background(c.outlineVariant))
        }
        Surface(
            shape = FormaTarjeta,
            color = c.surfaceContainerLow,
            border = BorderStroke(1.dp, c.outlineVariant),
            modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 10.dp).semantics(mergeDescendants = true) { },
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(estado.vacuna.nombre, style = MaterialTheme.typography.titleMedium)
                Etiqueta(vista.etiqueta, vista.icono, vista.fondo, if (estado.estado == Estado.PROXIMA) c.onPrimaryContainer else vista.color)
                Text(
                    estado.vacuna.protegeContra,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val fecha = estado.fechaObjetivo?.let { MotorVacunas.formatoFecha(it) }
                Text(
                    listOfNotNull(
                        aplicada?.let { "Aplicada ${MotorVacunas.formatoFecha(it)}" },
                        fecha?.let { if (estado.estado == Estado.PENDIENTE) "Tocaba $it" else "Siguiente $it" },
                    ).joinToString(" · ").ifEmpty { estado.mensaje },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (estado.estado == Estado.PENDIENTE || estado.estado == Estado.PROXIMA) {
                    TextButton(onClick = alDondeVacunar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Dónde vacunar") }
                }
            }
        }
    }
}

private data class VistaLinea(
    val etiqueta: String,
    val icono: androidx.compose.ui.graphics.vector.ImageVector,
    val fondo: androidx.compose.ui.graphics.Color,
    val color: androidx.compose.ui.graphics.Color,
)
