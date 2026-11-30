package com.petsalud.app.ui.pantallas

import com.petsalud.app.domain.unirObservaciones
import com.petsalud.app.domain.separarObservaciones
import com.petsalud.app.domain.PartesObservaciones
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.Image
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petsalud.app.data.FotosMascota
import com.petsalud.app.domain.Catalogo
import com.petsalud.app.domain.DatosAplicacion
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.validarAplicacion
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.CampoSeleccion
import com.petsalud.app.ui.componentes.CampoTexto
import com.petsalud.app.ui.componentes.ConIdiomaEspanol
import com.petsalud.app.ui.componentes.LocaleMx
import com.petsalud.app.ui.componentes.TituloSeccion
import com.petsalud.app.ui.componentes.despejarSnackbar
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.textoVerde
import com.petsalud.app.ui.vm.CartillaUi
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Historial agrupado por año, registro de una vacuna aplicada y su comprobante. El carnet está en CarnetPantalla.kt.

private val FormatoAnio = Locale.forLanguageTag("es-MX")

// ---------------------------------------------------------------------------------------------
// Historial por año (pestaña del carnet)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun HistorialDeVacunas(cartilla: CartillaUi, alCorregir: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var comprobanteAbierto by rememberSaveable { mutableStateOf<String?>(null) }
    comprobanteAbierto?.let { VisorComprobante(it) { comprobanteAbierto = null } }
    val aplicaciones = cartilla.aplicaciones.sortedByDescending { it.fecha }
    if (aplicaciones.isEmpty()) {
        Text("Aún no hay vacunas registradas.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
    } else {
        aplicaciones.groupBy { it.fecha.year }.toSortedMap(compareByDescending { it }).forEach { (anio, lista) ->
            Text("$anio", style = MaterialTheme.typography.headlineSmall)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lista.forEach { aplicacion ->
                    TarjetaHistorial(aplicacion, alVerComprobante = { comprobanteAbierto = it }, alCorregir = { alCorregir(aplicacion.id) })
                }
            }
        }
    }
}

@Composable
private fun TarjetaHistorial(aplicacion: VacunaAplicada, alVerComprobante: (String) -> Unit, alCorregir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val vacuna = Catalogo.porId(aplicacion.vacunaId)
    Surface(shape = FormaTarjeta, color = c.surfaceContainerLow, contentColor = c.onSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.textoVerde, modifier = Modifier.size(20.dp))
                Text(
                    "APLICADA · ${MotorVacunas.formatoFecha(aplicacion.fecha).uppercase(FormatoAnio)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textoVerde,
                )
            }
            Text(
                vacuna?.nombre ?: aplicacion.vacunaId,
                style = MaterialTheme.typography.titleMedium,
            )
            val datos = listOfNotNull(
                aplicacion.dosis?.let { "Dosis $it" },
                aplicacion.clinica?.takeIf { it.isNotBlank() },
                aplicacion.lote?.takeIf { it.isNotBlank() }?.let { "Lote $it" },
            ).joinToString(" · ")
            if (datos.isNotEmpty()) Text(datos, style = MaterialTheme.typography.bodyMedium)
            // HU-10: trazabilidad de las correcciones.
            aplicacion.corregidaEn?.let {
                val dia = Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                Text("Corregido el ${MotorVacunas.formatoFecha(dia)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            aplicacion.observaciones?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            val ruta = aplicacion.comprobanteUri
            if (ruta != null) {
                TextButton(onClick = { alVerComprobante(ruta) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Ver comprobante", modifier = Modifier.padding(start = 8.dp))
                }
            }
            TextButton(onClick = alCorregir, modifier = Modifier.heightIn(min = 48.dp)) { Text("Corregir") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Registrar vacuna aplicada
// ---------------------------------------------------------------------------------------------

private val OPCIONES_DOSIS = listOf("No indicar", "Primera dosis", "Segunda dosis", "Tercera dosis", "Refuerzo")

/** Formulario de HU-04: vacuna, fecha, dosis o refuerzo, lugar, producto, indicación y comprobante. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrarVacunaPantalla(
    mascota: Mascota,
    existentes: List<VacunaAplicada>,
    /** La aplicación que se está corrigiendo (HU-10), o null si es nueva. */
    inicial: VacunaAplicada? = null,
    /** [DatosAplicacion] ya validado y la ruta del comprobante elegido (o null). */
    alGuardar: (DatosAplicacion, String?) -> Unit,
) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val alcance = rememberCoroutineScope()
    val vibracion = androidx.compose.ui.platform.LocalHapticFeedback.current
    val hoy = remember { LocalDate.now() }
    val vacunas = remember(mascota.especie) { Catalogo.porEspecie(mascota.especie) }

    val partes = remember(inicial) { separarObservaciones(inicial?.observaciones) }
    var vacunaId by rememberSaveable { mutableStateOf(inicial?.vacunaId) }
    var fechaDia by rememberSaveable { mutableStateOf(inicial?.fecha?.toEpochDay()) }
    var indiceDosis by rememberSaveable {
        mutableIntStateOf(if (partes.refuerzo) OPCIONES_DOSIS.lastIndex else inicial?.dosis?.takeIf { it in 1..3 } ?: 0)
    }
    var lote by rememberSaveable { mutableStateOf(inicial?.lote.orEmpty()) }
    var clinica by rememberSaveable { mutableStateOf(inicial?.clinica.orEmpty()) }
    var producto by rememberSaveable { mutableStateOf(partes.producto) }
    var indicacion by rememberSaveable { mutableStateOf(partes.indicacion) }
    var comprobanteRuta by rememberSaveable { mutableStateOf(inicial?.comprobanteUri) }
    var comprobanteNombre by rememberSaveable { mutableStateOf(inicial?.comprobanteUri?.let { "Comprobante guardado" }) }
    // El comprobante ya guardado no se borra hasta que la corrección se guarde.
    fun descartarAdjunto() { if (comprobanteRuta != inicial?.comprobanteUri) borrarComprobante(contexto, comprobanteRuta) }
    var intento by rememberSaveable { mutableStateOf(false) }
    var verSelector by rememberSaveable { mutableStateOf(false) }
    var verComprobante by rememberSaveable { mutableStateOf(false) }
    var fotoTemporal by rememberSaveable { mutableStateOf<String?>(null) }
    var errorComprobante by rememberSaveable { mutableStateOf(false) }
    var adjuntando by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme

    val esRefuerzo = indiceDosis == OPCIONES_DOSIS.lastIndex
    // Una dosis 4 o mayor (de otro dispositivo) no tiene opción en la lista: se conserva si no se cambia.
    val dosisTexto = when {
        indiceDosis in 1..3 -> indiceDosis.toString()
        indiceDosis == 0 -> inicial?.dosis?.takeIf { it > 3 }?.toString().orEmpty()
        else -> ""
    }
    val observaciones = unirObservaciones(PartesObservaciones(producto, indicacion, esRefuerzo))
    val datos = DatosAplicacion(vacunaId, fechaDia?.let { LocalDate.ofEpochDay(it) }, dosisTexto, lote, clinica, observaciones)
    val errores = validarAplicacion(datos, mascota, existentes.filter { it.id != inicial?.id }, hoy)
    val errorLugar = if (!intento) null else if (clinica.isBlank()) "Escribe el lugar o el profesional que la aplicó" else Entrada.error(TipoCampo.LUGAR, clinica)
    val errorFecha = if (intento) errores.fecha else null

    fun usarComprobante(origen: Uri?) {
        if (origen == null) return
        val nombre = if (origen.scheme == "file") "Foto del comprobante" else nombreDeArchivo(contexto, origen)
        adjuntando = true
        alcance.launch {
            val ruta = guardarComprobante(contexto, origen)
            errorComprobante = ruta == null
            if (ruta != null) {
                // El adjunto anterior todavía no se había guardado en la base de datos: se descarta.
                descartarAdjunto()
                comprobanteRuta = ruta
                comprobanteNombre = nombre
            }
            // La foto temporal de la cámara ya se copió (o falló): no se deja en la caché.
            if (origen.scheme == "file") origen.path?.let { File(it).delete() }
            adjuntando = false
        }
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { usarComprobante(it) }
    val archivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { usarComprobante(it) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        val temporal = fotoTemporal
        if (tomada && temporal != null) usarComprobante(Uri.fromFile(File(temporal)))
        fotoTemporal = null
    }

    ColumnaCentrada(maximo = 640.dp) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(shape = FormaTarjeta, color = c.primaryContainer, contentColor = c.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (inicial == null) "Vacuna aplicada" else "Corregir registro", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${mascota.nombre} · ${mascota.especie.etiqueta}. Los campos con * son obligatorios.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                CampoSeleccion(
                    etiqueta = "Vacuna aplicada *",
                    valor = vacunaId?.let { id -> vacunas.firstOrNull { it.id == id }?.nombre },
                    marcador = "Elige la vacuna",
                    opciones = vacunas.map { it.nombre },
                    alElegir = { vacunaId = vacunas[it].id },
                    error = if (intento) errores.vacuna else null,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Fecha de aplicación *", style = MaterialTheme.typography.titleSmall)
                    Surface(
                        onClick = { verSelector = true },
                        shape = RoundedCornerShape(20.dp),
                        color = c.surfaceContainerLowest,
                        border = BorderStroke(if (errorFecha != null) 2.dp else 1.dp, if (errorFecha != null) c.error else c.outline),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = c.primary)
                            Text(
                                datos.fecha?.let { MotorVacunas.formatoFecha(it) } ?: "Elegir fecha",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (datos.fecha == null) c.onSurfaceVariant else c.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.onSurfaceVariant)
                        }
                    }
                    if (errorFecha != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(16.dp))
                            Text(errorFecha, color = c.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                CampoSeleccion(
                    etiqueta = "Dosis o refuerzo",
                    valor = OPCIONES_DOSIS[indiceDosis],
                    marcador = "No indicar",
                    opciones = OPCIONES_DOSIS,
                    alElegir = { indiceDosis = it },
                )

                CampoTexto(
                    clinica, { clinica = Entrada.filtrar(TipoCampo.LUGAR, it) }, "Lugar o profesional *",
                    error = errorLugar,
                    iconoInicial = Icons.Filled.Place,
                    tipo = TipoCampo.LUGAR,
                )
                CampoTexto(lote, { lote = Entrada.filtrar(TipoCampo.LOTE, it) }, "Lote (opcional)", tipo = TipoCampo.LOTE)
                CampoTexto(producto, { producto = Entrada.filtrar(TipoCampo.LUGAR, it) }, "Producto o marca (opcional)", tipo = TipoCampo.LUGAR)
                CampoTexto(
                    indicacion, { indicacion = Entrada.filtrar(TipoCampo.NOTAS, it) }, "Indicación del veterinario (opcional)",
                    minLineas = 2,
                    maxLineas = 4,
                    tipo = TipoCampo.NOTAS,
                )

                TituloSeccion("Comprobante (opcional)")
                Surface(
                    onClick = { verComprobante = true },
                    shape = FormaTarjeta,
                    color = c.surfaceContainerLowest,
                    border = BorderStroke(1.dp, if (errorComprobante) c.error else c.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            if (comprobanteRuta == null) Icons.Filled.CameraAlt else Icons.Filled.AttachFile,
                            contentDescription = null,
                            tint = c.primary,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                comprobanteNombre ?: "Foto o archivo del comprobante",
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (comprobanteRuta == null) "Cámara, galería o archivo" else "Se guardará con este registro",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.onSurfaceVariant)
                    }
                }
                if (errorComprobante) {
                    Text("No se pudo adjuntar ese archivo. Prueba con otro.", color = c.error, style = MaterialTheme.typography.bodyMedium)
                }

                Text(if (inicial == null) "Se añade al historial sin borrar lo anterior." else "Quedará marcado como corregido.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Surface(color = c.surfaceContainer, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().despejarSnackbar()) {
                Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    BotonPrincipal(
                        if (adjuntando) "Adjuntando comprobante…" else if (inicial != null) "Guardar corrección" else "Guardar aplicación",
                        icono = Icons.Filled.Check,
                        habilitado = !adjuntando,
                        onClick = {
                            intento = true
                            if (!errores.hayErrores && clinica.isNotBlank()) {
                                vibracion.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                alGuardar(datos, comprobanteRuta)
                            }
                        },
                    )
                }
            }
        }
    }

    if (verComprobante) {
        ModalBottomSheet(
            onDismissRequest = { verComprobante = false },
            sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        ) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Comprobante de la vacuna", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 12.dp))
                Text(
                    "Una foto del certificado o un archivo (imagen o PDF). Es opcional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                )
                OpcionComprobante(Icons.Filled.CameraAlt, "Tomar foto") {
                    verComprobante = false
                    val (temporal, uri) = FotosMascota.nuevaFotoTemporal(contexto)
                    fotoTemporal = temporal.absolutePath
                    camara.launch(uri)
                }
                OpcionComprobante(Icons.Filled.CameraAlt, "Elegir de la galería") {
                    verComprobante = false
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                OpcionComprobante(Icons.Filled.UploadFile, "Elegir un archivo") {
                    verComprobante = false
                    archivo.launch(arrayOf("image/*", "application/pdf"))
                }
                if (comprobanteRuta != null) {
                    OpcionComprobante(Icons.Filled.ErrorOutline, "Quitar comprobante") {
                        verComprobante = false
                        descartarAdjunto()
                        comprobanteRuta = null
                        comprobanteNombre = null
                    }
                }
                TextButton(onClick = { verComprobante = false }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) { Text("Cancelar") }
            }
        }
    }

    if (verSelector) {
        ConIdiomaEspanol {
            val estado = remember {
                DatePickerState(
                    locale = LocaleMx,
                    initialDisplayedMonthMillis = null,
                    initialDisplayMode = androidx.compose.material3.DisplayMode.Picker,
                    initialSelectedDateMillis = fechaDia?.let {
                        LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    },
                    yearRange = mascota.nacimiento.year..hoy.year,
                    selectableDates = object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                            val dia = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            return !dia.isAfter(hoy) && !dia.isBefore(mascota.nacimiento)
                        }

                        override fun isSelectableYear(year: Int): Boolean = year in mascota.nacimiento.year..hoy.year
                    },
                )
            }
            DatePickerDialog(
                onDismissRequest = { verSelector = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            estado.selectedDateMillis?.let {
                                fechaDia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            }
                            verSelector = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Aceptar") }
                },
                dismissButton = {
                    TextButton(onClick = { verSelector = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") }
                },
            ) {
                DatePicker(
                    state = estado,
                    headline = {
                        Text(
                            estado.selectedDateMillis?.let {
                                MotorVacunas.formatoFecha(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                            } ?: "Elige una fecha",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun OpcionComprobante(icono: androidx.compose.ui.graphics.vector.ImageVector, texto: String, alTocar: () -> Unit) {
    Surface(onClick = alTocar, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(texto, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Archivos del comprobante
// ---------------------------------------------------------------------------------------------

private fun nombreDeArchivo(contexto: Context, uri: Uri): String = runCatching {
    contexto.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Comprobante"

/**
 * Copia el comprobante al almacenamiento privado de la app. Las fotos se reducen y giran con el
 * mismo mecanismo que la foto de la mascota; los PDF se copian tal cual.
 */
private suspend fun guardarComprobante(contexto: Context, origen: Uri): String? {
    // La cámara deja un archivo propio (file://) sin tipo declarado: siempre es una foto.
    val tipo = if (origen.scheme == "file") "image/jpeg"
    else runCatching { contexto.contentResolver.getType(origen) }.getOrNull().orEmpty()
    if (tipo.startsWith("image/")) {
        FotosMascota.guardar(contexto, origen)?.let { return it }
    }
    return withContext(Dispatchers.IO) {
        runCatching {
            val carpeta = File(contexto.filesDir, "comprobantes").apply { mkdirs() }
            val extension = when {
                tipo.contains("pdf") -> ".pdf"
                tipo.contains("png") -> ".png"
                tipo.contains("webp") -> ".webp"
                tipo.contains("jpeg") || tipo.contains("jpg") -> ".jpg"
                else -> origen.lastPathSegment?.substringAfterLast('.', "")?.let { ".$it" }.orEmpty()
            }
            val destino = File(carpeta, "${java.util.UUID.randomUUID()}$extension")
            contexto.contentResolver.openInputStream(origen)?.use { entrada ->
                destino.outputStream().use { salida -> entrada.copyTo(salida) }
            }
            if (destino.length() > 0) destino.absolutePath else null
        }.getOrNull()
    }
}

/** Borra un comprobante propio; ignora cualquier ruta fuera de las carpetas privadas de la app. */
internal fun borrarComprobante(contexto: Context, ruta: String?) {
    if (ruta == null) return
    val archivo = File(ruta).canonicalFile
    val propias = listOf("comprobantes", "fotos").map { File(contexto.filesDir, it).canonicalFile }
    if (propias.any { it == archivo.parentFile }) archivo.delete()
}

/** Imagen del comprobante; de un PDF se muestra la primera página. Todo se lee sin salir de la app. */
private fun imagenDeComprobante(ruta: String): android.graphics.Bitmap? = runCatching {
    if (ruta.endsWith(".pdf", ignoreCase = true)) {
        android.os.ParcelFileDescriptor.open(File(ruta), android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { archivo ->
            android.graphics.pdf.PdfRenderer(archivo).use { pdf ->
                pdf.openPage(0).use { pagina ->
                    val alto = (1200f * pagina.height / pagina.width).toInt().coerceIn(1, 4000)
                    android.graphics.Bitmap.createBitmap(1200, alto, android.graphics.Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(android.graphics.Color.WHITE)
                        pagina.render(it, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    } else {
        val medidas = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(ruta, medidas)
        var muestra = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / muestra > 2048) muestra *= 2
        android.graphics.BitmapFactory.decodeFile(ruta, android.graphics.BitmapFactory.Options().apply { inSampleSize = muestra })
    }
}.getOrNull()

@Composable
private fun VisorComprobante(ruta: String, alCerrar: () -> Unit) {
    // Par (terminó, imagen): distingue "cargando" de "no se pudo abrir".
    val carga by produceState(false to null as android.graphics.Bitmap?, ruta) {
        value = true to withContext(Dispatchers.IO) { imagenDeComprobante(ruta) }
    }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Comprobante") },
        text = {
            val imagen = carga.second
            when {
                !carga.first -> CircularProgressIndicator()
                imagen == null -> Text("No se pudo abrir el comprobante en este teléfono.")
                else -> Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Image(imagen.asImageBitmap(), contentDescription = "Imagen del comprobante", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    if (ruta.endsWith(".pdf", ignoreCase = true)) Text("Se muestra la primera página del PDF.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cerrar") } },
    )
}
