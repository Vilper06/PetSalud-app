package com.petsalud.app.ui.pantallas

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.petsalud.app.ui.componentes.abrirEnlace
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.petsalud.app.data.mapa.Geocodificador
import com.petsalud.app.domain.CampanaCercana
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.PuntoMapa
import com.petsalud.app.domain.TipoMarcador
import com.petsalud.app.domain.Veterinaria
import com.petsalud.app.domain.campanasEnRadio
import com.petsalud.app.domain.campanasVisibles
import com.petsalud.app.domain.estadoApertura
import com.petsalud.app.domain.puntoDe
import com.petsalud.app.domain.textoViaje
import com.petsalud.app.ui.componentes.Etiqueta
import com.petsalud.app.ui.componentes.ProveedorMapa
import com.petsalud.app.ui.componentes.opcionesDeEntrada
import com.petsalud.app.ui.theme.ClaseAncho
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.LocalClaseAncho
import com.petsalud.app.ui.vm.Centro
import com.petsalud.app.ui.vm.EstadoMapa
import com.petsalud.app.ui.vm.MapaViewModel
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.TipoCampo
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** 0 = Todo, 1 = Veterinarias, 2 = Campañas. */
val FiltrosMapa = listOf("Todo", "Veterinarias", "Campañas")

/** Mapa a pantalla completa: punto azul, pines distintos y hoja inferior arrastrable tipo Uber. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapaPantalla(
    vm: MapaViewModel,
    especie: Especie?,
    filtro: Int,
    alCambiarFiltro: (Int) -> Unit,
    consultaInicial: String?,
    alUsarConsulta: () -> Unit,
    alAbrirVeterinaria: (String) -> Unit,
    alAbrirCampana: (String) -> Unit,
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current
    val geocodificador = remember(contexto) { Geocodificador(contexto) }
    var texto by rememberSaveable { mutableStateOf("") }
    var localizando by remember { mutableStateOf(false) }
    var explicarPermiso by rememberSaveable { mutableStateOf(false) }

    fun usarUbicacion() {
        if (!hayPermisoUbicacion(contexto)) {
            explicarPermiso = true
            return
        }
        localizando = true
        alcance.launch {
            val punto = ubicacionActual(contexto)
            localizando = false
            if (punto == null) {
                vm.avisar("No se pudo obtener tu ubicación. Busca por colonia o CP.")
            } else {
                vm.fijarUbicacion(punto.first, punto.second)
                vm.buscarEn(Centro(punto.first, punto.second, "tu ubicación"), estado.radioKm)
            }
        }
    }
    val pedirUbicacion = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { resultados ->
        if (resultados.values.any { it }) usarUbicacion()
        else vm.avisar("Sin ubicación: busca por colonia o CP.")
    }
    fun buscarLugar(consulta: String) {
        foco.clearFocus()
        if (consulta.isBlank()) return
        localizando = true
        alcance.launch {
            val lugar = geocodificador.buscar(consulta)
            localizando = false
            if (lugar == null) {
                vm.avisar("No encontramos “${consulta.trim()}”. Prueba con colonia, CP o nombre de lugar.")
            } else {
                texto = ""
                vm.seleccionar(null)
                vm.buscarEn(Centro(lugar.lat, lugar.lng, consulta.trim()), estado.radioKm)
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.cargarCampanas()
        // Solo la primera vez que se entra y si no hay ya una búsqueda: volver al mapa no debe pisarla ni
        // volver a preguntar. El permiso se explica en una línea antes de pedirlo.
        if (estado.centro == null && consultaInicial == null) {
            if (hayPermisoUbicacion(contexto)) usarUbicacion()
            else if (!vm.yaSeExplicoUbicacion) { vm.yaSeExplicoUbicacion = true; explicarPermiso = true }
        }
    }
    LaunchedEffect(consultaInicial) {
        if (consultaInicial != null) {
            alUsarConsulta()
            texto = consultaInicial
            buscarLugar(consultaInicial)
        }
    }

    if (explicarPermiso) {
        AlertDialog(
            onDismissRequest = { explicarPermiso = false },
            title = { Text("Ubicación") },
            text = { Text("Necesitamos tu ubicación para mostrar lo que hay cerca de ti.") },
            confirmButton = {
                TextButton(onClick = {
                    explicarPermiso = false
                    pedirUbicacion.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Permitir") }
            },
            dismissButton = {
                TextButton(onClick = { explicarPermiso = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Buscar sin ubicación") }
            },
        )
    }

    val busqueda = texto.trim()
    fun coincide(vararg campos: String?) = busqueda.isEmpty() || campos.any { it?.contains(busqueda, ignoreCase = true) == true }
    val veterinarias = if (filtro == 2) emptyList() else estado.veterinarias.filter { coincide(it.nombre, it.direccion) }
    val campanas = if (filtro == 1) emptyList() else campanasEnRadio(
        campanasVisibles(estado.campanas, especie, estado.centro?.let { it.lat to it.lng }, LocalDate.now()),
        estado.radioKm,
    ).filter { coincide(it.campana.nombre, it.campana.direccion) }

    val puntos = buildList {
        estado.miUbicacion?.let { add(it) }
        veterinarias.forEach { puntoDe(it)?.let(::add) }
        campanas.forEach { add(puntoDe(it.campana)) }
    }
    val seleccion = estado.seleccionado?.takeIf { punto -> puntos.any { it.id == punto.id } }
    LaunchedEffect(seleccion) {
        if (seleccion == null && estado.seleccionado != null) vm.seleccionar(null)
    }
    fun seleccionar(punto: PuntoMapa) {
        if (punto.id == "yo") {
            usarUbicacion()
            return
        }
        vm.seleccionar(punto)
    }
    fun volverALista() = vm.seleccionar(null)
    val ampliar: () -> Unit = {
        estado.centro?.let { vm.buscarEn(it, 10) } ?: vm.avisar("Primero usa tu ubicación o busca un lugar.")
    }

    val altoPantalla = LocalConfiguration.current.screenHeightDp
    val pantallaBaja = altoPantalla < 600
    val controles: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = Entrada.filtrar(TipoCampo.BUSQUEDA, it) },
                    placeholder = { Text("Colonia, CP o lugar", maxLines = 1) },
                    leadingIcon = {
                        IconButton(onClick = { buscarLugar(texto) }) { Icon(Icons.Filled.Search, contentDescription = "Buscar lugar") }
                    },
                    trailingIcon = if (texto.isNotEmpty()) {
                        { IconButton(onClick = { texto = "" }) { Icon(Icons.Filled.Close, contentDescription = "Borrar búsqueda") } }
                    } else null,
                    singleLine = true,
                    shape = FormaTarjeta,
                    keyboardOptions = opcionesDeEntrada(TipoCampo.BUSQUEDA, ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { buscarLugar(texto) }),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = { usarUbicacion() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.MyLocation, contentDescription = "Usar mi ubicación")
                }
            }
            val chipsFiltro: @Composable () -> Unit = {
                FiltrosMapa.forEachIndexed { i, nombre ->
                    FilterChip(
                        selected = filtro == i,
                        onClick = { alCambiarFiltro(i); volverALista() },
                        label = { Text(nombre, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            val chipsRadio: @Composable () -> Unit = {
                listOf(2, 5, 10).forEach { km ->
                    FilterChip(
                        selected = estado.radioKm == km,
                        onClick = { vm.cambiarRadio(km); volverALista() },
                        label = { Text("$km km", maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            if (pantallaBaja) {
                // En pantallas bajas todos los filtros van en un solo renglón deslizable, para que se vea el mapa.
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chipsFiltro()
                    chipsRadio()
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { chipsFiltro() }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { chipsRadio() }
            }
        }
    }

    val resultados: @Composable (Modifier) -> Unit = { modificador ->
        ContenidoResultados(
            estado = estado,
            veterinarias = veterinarias,
            campanas = campanas,
            seleccion = seleccion,
            especie = especie,
            localizando = localizando,
            alAmpliar = ampliar,
            alSeleccionar = ::seleccionar,
            alVolver = ::volverALista,
            modifier = modificador,
        )
    }
    val mapa: @Composable (Modifier) -> Unit = { modificador ->
        ProveedorMapa.vista.Dibujar(
            modifier = modificador,
            centro = estado.centro?.let { PuntoMapa("centro", it.lat, it.lng, it.nombre, TipoMarcador.UBICACION) },
            puntos = puntos,
            seleccionadoId = seleccion?.id,
            // El mapa avisa con el id del pin; la hoja trabaja con el punto completo.
            alSeleccionar = { id -> puntos.firstOrNull { it.id == id }?.let { seleccionar(it) } },
        )
    }

    val tablet = LocalClaseAncho.current == ClaseAncho.Expandida
    if (tablet) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(0.42f).fillMaxHeight()) {
                controles()
                resultados(Modifier.weight(1f))
            }
            Box(Modifier.weight(0.58f).fillMaxHeight()) { mapa(Modifier.fillMaxSize()) }
        }
    } else {
        BottomSheetScaffold(
            sheetPeekHeight = if (pantallaBaja) 140.dp else 280.dp,
            sheetContent = { resultados(Modifier.fillMaxWidth().fillMaxHeight(0.85f)) },
            modifier = Modifier.fillMaxSize(),
        ) { relleno ->
            Box(Modifier.fillMaxSize().padding(relleno)) {
                mapa(Modifier.matchParentSize())
                Box(Modifier.fillMaxWidth().align(Alignment.TopStart)) {
                    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) { controles() }
                }
            }
        }
    }
}

@Composable
private fun ContenidoResultados(
    estado: EstadoMapa,
    veterinarias: List<Veterinaria>,
    campanas: List<CampanaCercana>,
    seleccion: PuntoMapa?,
    especie: Especie?,
    localizando: Boolean,
    alAmpliar: () -> Unit,
    alSeleccionar: (PuntoMapa) -> Unit,
    alVolver: () -> Unit,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (seleccion != null) {
            item {
                when {
                    seleccion.id.startsWith("v-") ->
                        veterinarias.firstOrNull { seleccion.id == "v-${it.id}" }?.let {
                            DetalleVeterinariaEnHoja(it, especie, alVolver)
                        }
                    seleccion.id.startsWith("c-") ->
                        campanas.firstOrNull { seleccion.id == "c-${it.campana.id}" }?.let {
                            DetalleCampanaEnHoja(it.campana, alVolver)
                        }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val total = veterinarias.size + campanas.size
                    Text(
                        when {
                            estado.centro == null -> if (total == 1) "1 resultado" else "$total resultados"
                            total == 1 -> "1 resultado cerca de ${estado.centro.nombre}"
                            else -> "$total resultados cerca de ${estado.centro.nombre}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    estado.aviso?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
                    if (estado.centro == null) {
                        Text("Usa tu ubicación o busca una colonia para ver lugares reales.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    } else {
                        if (veterinarias.isEmpty() && !estado.buscando) {
                            Text("No encontramos veterinarias a ${estado.radioKm} km.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                        if (campanas.isEmpty()) {
                            Text("No encontramos campañas activas cerca.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                    }
                    if (estado.buscando || localizando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (!estado.buscando && estado.centro != null && estado.radioKm < 10) {
                        TextButton(onClick = alAmpliar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ampliar radio a 10 km") }
                    }
                }
            }
            items(campanas, key = { "c-" + it.campana.id }) { cercana ->
                TarjetaResultado(
                    titulo = cercana.campana.nombre,
                    detalle = listOfNotNull(fechasDe(cercana.campana), cercana.distanciaKm?.let { textoViaje(it) }).joinToString(" · "),
                    etiqueta = "Campaña",
                    icono = Icons.Outlined.Campaign,
                    seleccionada = false,
                    alTocar = { alSeleccionar(puntoDe(cercana.campana)) },
                )
            }
            items(veterinarias, key = { "v-" + it.id }) { v ->
                val abierto = estadoApertura(v.horario, LocalDateTime.now())
                TarjetaResultado(
                    titulo = v.nombre,
                    detalle = listOfNotNull(v.distanciaKm?.let { textoViaje(it) }, v.direccion, abierto).joinToString(" · ")
                        .ifEmpty { "Sin dirección registrada" },
                    etiqueta = "Veterinaria",
                    icono = Icons.Outlined.LocalHospital,
                    seleccionada = false,
                    alTocar = { puntoDe(v)?.let(alSeleccionar) },
                )
            }
            item {
                val contexto = LocalContext.current
                TextButton(onClick = { abrirEnlace(contexto, "https://www.openstreetmap.org/copyright") }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Veterinarias © colaboradores de OpenStreetMap (ODbL)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun TarjetaResultado(
    titulo: String,
    detalle: String,
    etiqueta: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    seleccionada: Boolean,
    alTocar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = alTocar,
        shape = FormaTarjeta,
        color = c.surfaceContainerLow,
        border = BorderStroke(if (seleccionada) 2.dp else 1.dp, if (seleccionada) c.primary else c.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 72.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icono, contentDescription = etiqueta, tint = c.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                Etiqueta(etiqueta, icono, c.secondaryContainer, c.onSecondaryContainer)
            }
        }
    }
}

fun hayPermisoUbicacion(contexto: Context): Boolean =
    listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { ContextCompat.checkSelfPermission(contexto, it) == PackageManager.PERMISSION_GRANTED }

/** Ubicación aproximada actual (o la última conocida) con Fused Location. Null si el teléfono no la da en 15 s. */
@SuppressLint("MissingPermission")
private suspend fun ubicacionActual(contexto: Context): Pair<Double, Double>? = try {
    val cliente = LocationServices.getFusedLocationProviderClient(contexto)
    val punto = withTimeoutOrNull(15_000) { cliente.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await() }
        ?: cliente.lastLocation.await()
    punto?.let { it.latitude to it.longitude }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
