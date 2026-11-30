package com.petsalud.app.ui.pantallas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.petsalud.app.data.FotosMascota
import com.petsalud.app.domain.DatosMascota
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.NOTAS_MAX
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.edadDe
import com.petsalud.app.domain.edadTexto
import com.petsalud.app.domain.fechaDesdeEdad
import com.petsalud.app.domain.mensajeErrorEdad
import com.petsalud.app.domain.parsearEdad
import com.petsalud.app.domain.validarMascota
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.despejarSnackbar
import com.petsalud.app.ui.componentes.CampoTexto
import com.petsalud.app.ui.componentes.ConIdiomaEspanol
import com.petsalud.app.ui.componentes.FotoMascota
import com.petsalud.app.ui.componentes.LocaleMx
import com.petsalud.app.ui.componentes.MosaicoEspecie
import com.petsalud.app.ui.componentes.TituloSeccion
import com.petsalud.app.ui.theme.ColumnaCentrada
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val FormatoFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy", LocaleMx)

private fun formatearPeso(kg: Double): String =
    (if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()) + " kg"

private class DatoVista(val icono: ImageVector, val texto: String)

/** Los datos cortos de una mascota, en el orden del mockup: especie, edad, sexo y peso (si lo hay). */
private fun Mascota.datos(hoy: LocalDate = LocalDate.now()): List<DatoVista> = buildList {
    add(DatoVista(Icons.Filled.Pets, especie.etiqueta))
    add(DatoVista(Icons.Filled.Cake, edadTexto(nacimiento, hoy, nacimientoAproximado)))
    add(DatoVista(if (sexo == Sexo.HEMBRA) Icons.Filled.Female else Icons.Filled.Male, sexo.etiqueta))
    pesoKg?.let { add(DatoVista(Icons.Filled.Scale, formatearPeso(it))) }
}

// =============================================================================================
// Registrar / editar (HU-01)
// =============================================================================================

/**
 * Formulario de HU-01. Sirve para registrar ([inicial] = null) y para editar.
 * Valida con [validarMascota] y solo llama a [alGuardar] cuando no hay errores.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RegistrarMascotaPantalla(
    inicial: Mascota?,
    textoBoton: String,
    alGuardar: (DatosMascota, Boolean, String?) -> Unit,
    /** Solo al editar: elimina la mascota (con confirmación). */
    alEliminar: (() -> Unit)? = null,
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val hoy = remember { LocalDate.now() }
    var nombre by rememberSaveable { mutableStateOf(inicial?.nombre ?: "") }
    var especie by rememberSaveable { mutableStateOf(inicial?.especie?.ordinal) }
    var sexo by rememberSaveable { mutableStateOf(inicial?.sexo?.ordinal) }
    var nacimientoDia by rememberSaveable { mutableStateOf(inicial?.nacimiento?.toEpochDay()) }
    // "Edad aproximada" (HU-01): en lugar de la fecha se capturan años y meses; la fecha se calcula al guardar.
    // [aproximada] = true cuando el segmentado está en "Edad aproximada".
    val edadInicial = inicial?.takeIf { it.nacimientoAproximado }?.let { edadDe(it.nacimiento, hoy) }
    var aproximada by rememberSaveable { mutableStateOf(inicial?.nacimientoAproximado ?: false) }
    var anios by rememberSaveable { mutableStateOf(edadInicial?.anios?.toString() ?: "") }
    var meses by rememberSaveable { mutableStateOf(edadInicial?.meses?.toString() ?: "") }
    var peso by rememberSaveable { mutableStateOf(inicial?.pesoKg?.let { formatearPeso(it).removeSuffix(" kg") } ?: "") }
    var raza by rememberSaveable { mutableStateOf(inicial?.raza ?: "") }
    var notas by rememberSaveable { mutableStateOf(inicial?.notas ?: "") }
    var microchip by rememberSaveable { mutableStateOf(inicial?.microchip ?: "") }
    // null = "No sé".
    var esterilizada by rememberSaveable { mutableStateOf(inicial?.esterilizada) }
    val vibracion = androidx.compose.ui.platform.LocalHapticFeedback.current
    var fotoRuta by rememberSaveable { mutableStateOf(inicial?.fotoUri) }
    var elegirFoto by rememberSaveable { mutableStateOf(false) }
    var confirmarEliminar by rememberSaveable { mutableStateOf(false) }
    var fotoTemporal by rememberSaveable { mutableStateOf<String?>(null) }
    var errorFoto by rememberSaveable { mutableStateOf(false) }
    var intentoGuardar by rememberSaveable { mutableStateOf(false) }
    var verSelectorFecha by rememberSaveable { mutableStateOf(false) }

    // Con edad aproximada la fecha sale de años y meses; si la edad no es válida, no hay fecha todavía.
    val errorEdadTexto = if (aproximada) mensajeErrorEdad(anios, meses) else null
    val nacimientoEfectivo = if (aproximada) {
        parsearEdad(anios, meses)?.takeIf { errorEdadTexto == null }?.let { fechaDesdeEdad(it.anios, it.meses, hoy) }
    } else {
        nacimientoDia?.let { LocalDate.ofEpochDay(it) }
    }
    val datos = DatosMascota(
        nombre = nombre,
        especie = especie?.let { Especie.entries[it] },
        sexo = sexo?.let { Sexo.entries[it] },
        nacimiento = nacimientoEfectivo,
        pesoTexto = peso,
        raza = raza,
        notas = notas,
        microchip = microchip,
        esterilizada = esterilizada,
    )
    val errores = validarMascota(datos, hoy)
    // En modo edad el mensaje de la fecha es el de años y meses (no "Elige la fecha de nacimiento").
    val errorNacimiento = if (aproximada) errorEdadTexto else errores.nacimiento
    val bloqueado = errores.nombre != null || errores.especie != null || errores.sexo != null ||
        errorNacimiento != null || errores.peso != null || errores.raza != null || errores.notas != null ||
        errores.microchip != null
    // Galería y cámara (la cámara del sistema no necesita permiso CAMERA, como indica el material de clase).
    fun usarFoto(origen: android.net.Uri?) {
        if (origen == null) return
        alcance.launch {
            val nueva = FotosMascota.guardar(contexto, origen)
            errorFoto = nueva == null
            if (nueva != null) {
                // La foto reemplazada que aún no estaba guardada en la base de datos se descarta.
                if (fotoRuta != null && fotoRuta != inicial?.fotoUri) FotosMascota.borrar(contexto, fotoRuta)
                fotoRuta = nueva
            }
        }
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { usarFoto(it) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        val temporal = fotoTemporal?.let { java.io.File(it) }
        if (tomada && temporal != null) usarFoto(android.net.Uri.fromFile(temporal))
        fotoTemporal = null
    }
    // Los errores solo se muestran después del primer intento de guardar.
    fun visible(mensaje: String?) = if (intentoGuardar) mensaje else null
    val c = MaterialTheme.colorScheme

    ColumnaCentrada(maximo = 640.dp) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (inicial == null) "Conozcamos a tu mascota" else "Datos de ${inicial.nombre}",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text("Los campos con * son obligatorios.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                // Foto (opcional) con la cámara apoyada en la esquina.
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FotoMascota(
                        tamano = 136.dp,
                        ruta = fotoRuta,
                        especie = datos.especie,
                        id = inicial?.id ?: "nueva",
                        insignia = Icons.Filled.CameraAlt,
                        descripcionInsignia = "Agregar foto (opcional)",
                        alTocarInsignia = { elegirFoto = true },
                    )
                    Text("Foto opcional", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    if (errorFoto) {
                        Text("No se pudo usar esa imagen. Prueba con otra.", color = c.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Seccion("¿Cómo se llama? *") {
                    CampoTexto(nombre, { nombre = it }, "Nombre", error = visible(errores.nombre), tipo = TipoCampo.NOMBRE_MASCOTA, imeAction = ImeAction.Next)
                }

                Seccion("¿Es perro o gato? *") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Especie.entries.forEach { e ->
                            MosaicoEspecie(e, especie == e.ordinal, { especie = e.ordinal }, Modifier.weight(1f))
                        }
                    }
                    Text(
                        "La especie define su cartilla de vacunación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                    visible(errores.especie)?.let { MensajeError(it) }
                }

                Seccion("¿Cuándo nació? *") {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(false to "Fecha de nacimiento", true to "Edad aproximada").forEachIndexed { i, (valor, etiqueta) ->
                            SegmentedButton(
                                selected = aproximada == valor,
                                onClick = { aproximada = valor },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = c.primaryContainer, activeContentColor = c.onPrimaryContainer, activeBorderColor = c.primary),
                                modifier = Modifier.heightIn(min = 52.dp),
                            ) { Text(etiqueta, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                    if (aproximada) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CampoTexto(
                                anios, { anios = Entrada.filtrar(TipoCampo.PESO, it).filter { c -> c.isDigit() }.take(2) }, "Años",
                                Modifier.weight(1f),
                                tipoTeclado = KeyboardType.Number,
                                tipo = TipoCampo.PESO,
                                imeAction = ImeAction.Next,
                            )
                            CampoTexto(
                                meses, { meses = Entrada.filtrar(TipoCampo.PESO, it).filter { c -> c.isDigit() }.take(2) }, "Meses",
                                Modifier.weight(1f),
                                tipoTeclado = KeyboardType.Number,
                                tipo = TipoCampo.PESO,
                                imeAction = ImeAction.Next,
                            )
                        }
                        visible(errorEdadTexto)?.let { MensajeError(it) }
                    } else {
                        CampoFecha(datos.nacimiento?.format(FormatoFecha), error = visible(errores.nacimiento) != null) { verSelectorFecha = true }
                        visible(errores.nacimiento)?.let { MensajeError(it) }
                        if (inicial != null) {
                            Text("Toca la fecha para cambiarla.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                    }
                }

                Seccion("¿Cuánto pesa?") {
                    CampoTexto(
                        peso, { peso = Entrada.filtrar(TipoCampo.PESO, it) }, "Peso (opcional)",
                        error = visible(errores.peso),
                        tipoTeclado = KeyboardType.Decimal,
                        sufijo = "kg",
                        tipo = TipoCampo.PESO,
                        imeAction = ImeAction.Next,
                    )
                }

                Seccion("¿Es hembra o macho? *") {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        Sexo.entries.forEachIndexed { i, s ->
                            SegmentedButton(
                                selected = sexo == s.ordinal,
                                onClick = { sexo = s.ordinal },
                                shape = SegmentedButtonDefaults.itemShape(i, Sexo.entries.size),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = c.primaryContainer, activeContentColor = c.onPrimaryContainer, activeBorderColor = c.primary),
                                icon = { SegmentedButtonDefaults.Icon(sexo == s.ordinal) { Icon(if (s == Sexo.HEMBRA) Icons.Filled.Female else Icons.Filled.Male, null, Modifier.size(18.dp)) } },
                                modifier = Modifier.heightIn(min = 52.dp),
                            ) { Text(s.etiqueta, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                    visible(errores.sexo)?.let { MensajeError(it) }
                }

                Seccion("Más datos (opcional)") {
                    CampoTexto(
                        raza, { raza = Entrada.filtrar(TipoCampo.RAZA, it) }, "Raza (opcional)",
                        error = visible(errores.raza),
                        imeAction = ImeAction.Next,
                        tipo = TipoCampo.RAZA,
                    )
                    CampoTexto(
                        microchip, { microchip = Entrada.filtrar(TipoCampo.MICROCHIP, it) }, "Microchip (opcional)",
                        error = visible(errores.microchip),
                        imeAction = ImeAction.Next,
                        tipo = TipoCampo.MICROCHIP,
                    )
                    Text(if (sexo == Sexo.MACHO.ordinal) "¿Está esterilizado?" else "¿Está esterilizada?", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf<Pair<Boolean?, String>>(true to "Sí", false to "No", null to "No sé").forEachIndexed { i, (valor, etiqueta) ->
                            SegmentedButton(
                                selected = esterilizada == valor,
                                onClick = { esterilizada = valor },
                                shape = SegmentedButtonDefaults.itemShape(i, 3),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = c.primaryContainer, activeContentColor = c.onPrimaryContainer, activeBorderColor = c.primary),
                                modifier = Modifier.heightIn(min = 52.dp),
                            ) { Text(etiqueta, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                    CampoTexto(
                        notas, { notas = Entrada.filtrar(TipoCampo.NOTAS, it) }, "Notas (opcional)",
                        error = visible(errores.notas),
                        minLineas = 3,
                        maxLineas = 6,
                        contador = "${notas.trim().length}/$NOTAS_MAX",
                        tipo = TipoCampo.NOTAS,
                        imeAction = ImeAction.Done,
                    )
                }

                if (inicial != null && alEliminar != null) {
                    TextButton(
                        onClick = { confirmarEliminar = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.error),
                        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("Eliminar mascota", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            Surface(color = c.surfaceContainer, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().despejarSnackbar()) {
                Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    BotonPrincipal(
                        textoBoton,
                        icono = Icons.Filled.Check,
                        onClick = {
                            intentoGuardar = true
                            if (!bloqueado) {
                                vibracion.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                alGuardar(datos, aproximada, fotoRuta)
                            }
                        },
                    )
                }
            }
        }
    }

    if (confirmarEliminar && inicial != null && alEliminar != null) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = c.error, modifier = Modifier.size(32.dp)) },
            title = { Text("¿Eliminar a ${inicial.nombre}?", textAlign = TextAlign.Center) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Se eliminarán su perfil, su cartilla, sus comprobantes y sus recordatorios de este teléfono.")
                    Text("Esta acción no se puede deshacer.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Si existe un respaldo, revisa las opciones de sincronización antes de eliminar datos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { confirmarEliminar = false; alEliminar() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = c.onError),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Sí, eliminar a ${inicial.nombre}", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminar = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancelar y conservar a ${inicial.nombre}", textAlign = TextAlign.Center)
                }
            },
        )
    }

    if (elegirFoto) {
        ModalBottomSheet(
            onDismissRequest = { elegirFoto = false },
            sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        ) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                Text("Foto de tu mascota", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 12.dp))
                Text(
                    "Es opcional y se guarda solo en este teléfono.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                )
                OpcionFoto(Icons.Filled.CameraAlt, "Tomar foto") {
                    elegirFoto = false
                    val (archivo, uri) = FotosMascota.nuevaFotoTemporal(contexto)
                    fotoTemporal = archivo.absolutePath
                    camara.launch(uri)
                }
                OpcionFoto(Icons.Filled.Photo, "Elegir de la galería") {
                    elegirFoto = false
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (fotoRuta != null) {
                    OpcionFoto(Icons.Filled.HideImage, "Quitar foto") {
                        elegirFoto = false
                        if (fotoRuta != inicial?.fotoUri) FotosMascota.borrar(contexto, fotoRuta)
                        fotoRuta = null
                    }
                }
                TextButton(onClick = { elegirFoto = false }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) { Text("Cancelar") }
            }
        }
    }

    if (verSelectorFecha) {
        ConIdiomaEspanol {
            // El selector entrega la fecha en UTC a las 00:00; se convierte con UTC para no correrla un día.
            val estado = remember { DatePickerState(
                locale = LocaleMx,
                initialDisplayedMonthMillis = null,
                initialDisplayMode = androidx.compose.material3.DisplayMode.Picker,
                initialSelectedDateMillis = nacimientoDia?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() },
                yearRange = (hoy.year - 30)..hoy.year,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(hoy)

                    override fun isSelectableYear(year: Int): Boolean = year <= hoy.year
                },
            ) }
            DatePickerDialog(
                onDismissRequest = { verSelectorFecha = false },
                confirmButton = {
                    TextButton(onClick = {
                        estado.selectedDateMillis?.let {
                            nacimientoDia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        }
                        verSelectorFecha = false
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Aceptar") }
                },
                dismissButton = { TextButton(onClick = { verSelectorFecha = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
            ) { DatePicker(
                state = estado,
                headline = {
                    Text(
                        estado.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().format(FormatoFecha) } ?: "Elige una fecha",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                    )
                },
            ) }
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSeccion(titulo)
        contenido()
    }
}

@Composable
private fun MensajeError(texto: String) {
    // Ícono + texto: el error no depende solo del color rojo.
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
        Text(texto, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CampoFecha(texto: String?, error: Boolean, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = alTocar,
        shape = MaterialTheme.shapes.small,
        color = c.surfaceContainerLowest,
        border = BorderStroke(if (error) 2.dp else 1.dp, if (error) c.error else c.outline),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = c.primary)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text("Fecha de nacimiento", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(texto ?: "Elegir fecha", style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun OpcionFoto(icono: ImageVector, texto: String, alTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = alTocar).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(texto, style = MaterialTheme.typography.titleMedium)
    }
}

