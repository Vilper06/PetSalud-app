package com.petsalud.app.ui.pantallas

import com.petsalud.app.ui.componentes.DialogoHora
import com.petsalud.app.domain.HORA_AVISOS_POR_DEFECTO
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petsalud.app.avisos.Campanas
import com.petsalud.app.avisos.Notificaciones
import com.petsalud.app.avisos.ProgramadorAvisos
import com.petsalud.app.contenedor
import com.petsalud.app.data.prefs.AjustesRepo
import com.petsalud.app.domain.Catalogo
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.BotonTonal
import com.petsalud.app.ui.componentes.CampoTexto
import com.petsalud.app.ui.componentes.FilaAjuste
import com.petsalud.app.ui.componentes.TituloSeccion
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjeta
import com.petsalud.app.ui.theme.FormaTarjetaGrande
import com.petsalud.app.ui.vm.EstadoCuenta
import com.petsalud.app.ui.vm.vmAjustes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Ajustes: cuenta primero (para encontrar el inicio de sesión), preferencias, datos del carnet y ayuda.

@Composable
fun AjustesPantalla(
    mascotas: List<Mascota>?,
    cuenta: EstadoCuenta,
    googleDisponible: Boolean,
    alIniciarConGoogle: (Context) -> Unit,
    alEntrarConCorreo: () -> Unit,
    alSincronizar: () -> Unit,
    alCerrarSesion: () -> Unit,
    alEliminarCuenta: () -> Unit,
    alElegirEstrategia: (EstrategiaSync) -> Unit,
    alCancelarConflicto: () -> Unit,
    alPrivacidad: () -> Unit,
    alAyuda: () -> Unit,
) {
    ColumnaCentrada(maximo = 640.dp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            TarjetaCuenta(cuenta, googleDisponible, alIniciarConGoogle, alEntrarConCorreo, alSincronizar, alCerrarSesion, alEliminarCuenta)
            Preferencias(mascotas.orEmpty())
            DatosDelCarnet()
            FilaAjuste(titulo = "Privacidad", icono = Icons.Filled.Shield, alTocar = alPrivacidad)
            FilaAjuste(titulo = "Ayuda y acerca de", icono = Icons.AutoMirrored.Filled.HelpOutline, alTocar = alAyuda)
        }
    }
    cuenta.conflicto?.let { DialogoConflicto(it, alElegirEstrategia, alCancelarConflicto) }
}

@Composable
private fun Tarjeta(contenido: @Composable () -> Unit) {
    Surface(shape = FormaTarjetaGrande, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { contenido() }
    }
}

@Composable
private fun TarjetaCuenta(
    estado: EstadoCuenta,
    googleDisponible: Boolean,
    alIniciarConGoogle: (Context) -> Unit,
    alEntrarConCorreo: () -> Unit,
    alSincronizar: () -> Unit,
    alCerrarSesion: () -> Unit,
    alEliminarCuenta: () -> Unit,
) {
    val contexto = LocalContext.current
    val c = MaterialTheme.colorScheme
    var confirmar by rememberSaveable { mutableStateOf(false) }
    Tarjeta {
        Text(
            if (estado.usuario != null) "Tu cuenta" else "Inicia sesión para respaldar a tus mascotas",
            style = MaterialTheme.typography.titleLarge,
        )
        if (estado.trabajando) LinearProgressIndicator(Modifier.fillMaxWidth())
        estado.mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.primary) }
        val usuario = estado.usuario
        when {
            !estado.disponible -> Text("Esta copia no tiene la cuenta configurada.", style = MaterialTheme.typography.bodyMedium)
            usuario != null -> {
                Text(usuario.correo ?: "Sesión iniciada", style = MaterialTheme.typography.bodyLarge)
                BotonPrincipal("Sincronizar ahora", compacto = true, habilitado = !estado.trabajando, onClick = alSincronizar)
                BotonTonal("Cerrar sesión", compacto = true, onClick = alCerrarSesion)
                TextButton(onClick = { confirmar = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Eliminar cuenta", color = c.error)
                }
            }
            else -> {
                if (googleDisponible) {
                    BotonPrincipal("Continuar con Google", compacto = true, habilitado = !estado.trabajando) { alIniciarConGoogle(contexto) }
                }
                BotonTonal("Entrar con correo", compacto = true, onClick = alEntrarConCorreo)
            }
        }
        Text("Guardado en este teléfono · funciona sin internet", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("¿Eliminar tu cuenta?") },
            text = {
                Text(
                    "Se borran la cuenta y la copia en la nube; no se puede deshacer. Las mascotas de este teléfono se conservan.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmar = false; alEliminarCuenta() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Sí, eliminar", color = c.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun FilaSwitch(titulo: String, linea: String?, marcado: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(value = marcado, role = Role.Switch, onValueChange = alCambiar),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            if (linea != null) Text(linea, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = marcado, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Preferencias(mascotas: List<Mascota>) {
    val contexto = LocalContext.current
    val contenedor = contexto.contenedor
    val alcance = rememberCoroutineScope()
    val ajustes = vmAjustes()
    val activos by ajustes.avisosActivos.collectAsStateWithLifecycle()
    val dias by ajustes.diasAnticipacion.collectAsStateWithLifecycle()
    val campanas by contenedor.ajustes.avisosCampanas.collectAsStateWithLifecycle(false)
    val radio by contenedor.ajustes.radioCampanasKm.collectAsStateWithLifecycle(AjustesRepo.RADIO_CAMPANAS_POR_DEFECTO)
    val notificaciones = alReanudar { Notificaciones.permisoConcedido(contexto) }
    val ubicacion = alReanudar { hayPermisoUbicacion(contexto) }

    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ajustes.cambiarAvisos(it) }
    fun cambiarCampanas(activar: Boolean) {
        alcance.launch {
            contenedor.ajustes.cambiarAvisosCampanas(activar)
            Campanas.sincronizar(contexto, activar)
        }
    }
    // Las campañas necesitan los dos permisos: avisar y saber qué hay cerca.
    val pedirParaCampanas = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (Notificaciones.permisoConcedido(contexto) && hayPermisoUbicacion(contexto)) cambiarCampanas(true)
    }
    val pedirUbicacion = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val hora by contenedor.ajustes.horaAvisos.collectAsStateWithLifecycle(HORA_AVISOS_POR_DEFECTO)
    var eligiendoHora by rememberSaveable { mutableStateOf(false) }
    if (eligiendoHora) {
        DialogoHora(
            inicial = hora,
            alElegir = { elegida ->
                eligiendoHora = false
                alcance.launch { ProgramadorAvisos.cambiarHora(contexto, elegida) }
            },
            alCerrar = { eligiendoHora = false },
        )
    }

    Tarjeta {
        TituloSeccion("Preferencias")
        FilaSwitch("Recordatorios de vacunas", "Una revisión al día; pide permiso de notificaciones.", activos && notificaciones) { activar ->
            if (activar && !notificaciones) pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
            else ajustes.cambiarAvisos(activar)
        }
        if (activos && notificaciones) {
            Text("Avisar con anticipación de", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AjustesRepo.OPCIONES_DIAS.forEach { d ->
                    FilterChip(d == dias, { ajustes.cambiarDias(d) }, { Text("$d días") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            TextButton(onClick = { eligiendoHora = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Hora: %02d:%02d (aproximada)".format(hora.hour, hora.minute))
            }
            mascotas.forEach { m ->
                FilaSwitch(m.nombre, null, m.recordatorios) { activar ->
                    alcance.launch {
                        contenedor.mascotas.cambiarRecordatorios(m.id, activar)
                        ProgramadorAvisos.sincronizar(contexto, true)
                    }
                }
            }
        }
        HorizontalDivider()
        FilaSwitch("Campañas cercanas", "Avisa de campañas verificadas; usa tu ubicación aproximada.", campanas && notificaciones && ubicacion) { activar ->
            if (activar && !(notificaciones && ubicacion)) {
                pedirParaCampanas.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ACCESS_COARSE_LOCATION))
            } else {
                cambiarCampanas(activar)
            }
        }
        if (campanas && notificaciones && ubicacion) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AjustesRepo.OPCIONES_RADIO_KM.forEach { km ->
                    FilterChip(
                        km == radio,
                        {
                            alcance.launch {
                                contenedor.ajustes.cambiarRadioCampanas(km)
                                Campanas.sincronizar(contexto, true)
                            }
                        },
                        { Text("$km km") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
    FilaAjuste(
        titulo = "Notificaciones",
        detalle = "Para avisarte de vacunas y campañas.",
        valor = if (notificaciones) "Permitidas" else "Sin permiso",
        icono = Icons.Filled.Notifications,
        alTocar = { abrirAjustesApp(contexto) },
    )
    FilaAjuste(
        titulo = "Ubicación",
        detalle = "Solo para buscar veterinarias y campañas cerca.",
        valor = if (ubicacion) "Permitida" else "Sin permiso",
        icono = Icons.Filled.LocationOn,
        alTocar = {
            if (ubicacion) abrirAjustesApp(contexto) else pedirUbicacion.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        },
    )
}

/** Nombre y teléfono del responsable (DataStore). Solo salen en el carnet si el interruptor está activo. */
@Composable
private fun DatosDelCarnet() {
    val repositorio = LocalContext.current.contenedor.ajustes
    val alcance = rememberCoroutineScope()
    val incluir by repositorio.incluirDueno.collectAsStateWithLifecycle(false)
    var nombre by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var leido by rememberSaveable { mutableStateOf(false) }
    // Los campos solo se pueden leer con el interruptor encendido; se cargan una vez.
    LaunchedEffect(incluir) {
        if (incluir && !leido) {
            val dueno = repositorio.dueno.first()
            nombre = dueno?.nombre.orEmpty()
            telefono = dueno?.telefono.orEmpty()
            leido = true
        }
    }
    fun guardar() { alcance.launch { repositorio.guardarDatosDueno(nombre, telefono) } }
    Tarjeta {
        TituloSeccion("Carnet")
        FilaSwitch("Incluir mis datos de contacto", "Aparecen en el carnet y en su QR.", incluir) {
            alcance.launch { repositorio.cambiarIncluirDueno(it) }
        }
        if (incluir && leido) {
            CampoTexto(nombre, { nombre = Entrada.filtrar(TipoCampo.NOMBRE_PERSONA, it); guardar() }, "Nombre", tipo = TipoCampo.NOMBRE_PERSONA)
            CampoTexto(
                telefono, { telefono = Entrada.filtrar(TipoCampo.TELEFONO, it); guardar() }, "Teléfono",
                tipoTeclado = KeyboardType.Phone,
                tipo = TipoCampo.TELEFONO,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Privacidad y ayuda
// ---------------------------------------------------------------------------------------------

@Composable
fun PrivacidadPantalla() {
    val contexto = LocalContext.current
    Pagina {
        Bloque(
            "Qué se guarda y dónde",
            "Mascotas, vacunas y comprobantes se guardan en este teléfono. Con cuenta, las mascotas y las vacunas se " +
                "copian a la nube; las fotos y los comprobantes no. La copia de seguridad de Android puede incluirlos.",
        )
        Bloque(
            "Ubicación",
            "Se pide al usar el mapa o los avisos de campañas. Para buscar veterinarias se envían a OpenStreetMap " +
                "(Overpass) coordenadas redondeadas a unos 100 m. El mapa se descarga de OpenFreeMap. Una búsqueda por " +
                "colonia o CP la resuelve el teléfono o, si no puede, Nominatim (OpenStreetMap).",
        )
        Bloque(
            "Asistente",
            "Usa Gemini, de Google, mediante Firebase. Envía el nombre de la mascota, especie, edad, estados de " +
                "vacunas y lo que escribas; nunca tus datos de contacto. En el nivel gratuito Google puede usarlo " +
                "para mejorar sus productos y puede haber revisión humana: no escribas datos personales. Para mayores de 18 años.",
        )
        Bloque(
            "Carnet y QR",
            "Al compartir el carnet o tocar Mostrar QR se publica una copia en internet: quien tenga el enlace puede " +
                "verla 30 días. Incluye datos de la mascota y sus vacunas, nunca las notas; tus datos de contacto solo " +
                "si los activas. Puedes borrarla en Compartir > Retirar enlace. Sin conexión, el QR es solo texto.",
        )
        Bloque(
            "Eliminar",
            "Una mascota se elimina desde Editar. La cuenta se elimina en Ajustes; lo del teléfono se conserva.",
        )
        BotonTonal("Abrir ajustes del teléfono", icono = Icons.Filled.Settings) { abrirAjustesApp(contexto) }
    }
}

@Composable
fun AyudaPantalla(alMapa: () -> Unit) {
    Pagina {
        Bloque("Registrar una vacuna", "Abre Cartilla y toca Registrar vacuna. Puedes adjuntar el comprobante; nada se sobrescribe.")
        Bloque("“Revisar” o “consulta con tu veterinario”", "Sin historial suficiente la app no inventa fechas.")
        Bloque("Carnet y QR", "Compartir genera un PDF, una imagen o un texto, y el QR abre el carnet en una página. No sustituye el certificado firmado por el veterinario.")
        Bloque("Mapa", "Los datos de veterinarias vienen de OpenStreetMap y pueden estar incompletos. Confirma antes de ir.")
        Bloque(
            "Fuentes del esquema",
            "Catálogo ${Catalogo.VERSION}. " +
                Catalogo.vacunas.flatMap { it.fuentes }.distinct()
                    .joinToString("; ") { it.nombre + if (it.verificada) "" else " (solo resumen)" } +
                ". Revisión veterinaria pendiente. ${Catalogo.ADVERTENCIA}",
        )
        BotonTonal("Ver veterinarias", onClick = alMapa)
        Bloque("Acerca de", "PetSalud · proyecto académico de programación móvil. Para una urgencia, acude a tu veterinario.")
    }
}

@Composable
private fun Pagina(contenido: @Composable () -> Unit) {
    ColumnaCentrada(maximo = 640.dp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { contenido() }
    }
}

@Composable
private fun Bloque(titulo: String, texto: String) {
    Surface(shape = FormaTarjeta, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(titulo, style = MaterialTheme.typography.titleMedium)
            }
            Text(texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Permisos
// ---------------------------------------------------------------------------------------------

/** Valor que se vuelve a leer cada vez que la pantalla regresa (p. ej. de los ajustes del teléfono). */
@Composable
private fun alReanudar(leer: () -> Boolean): Boolean {
    val propietario = LocalLifecycleOwner.current
    var valor by remember { mutableStateOf(leer()) }
    DisposableEffect(propietario) {
        val observador = LifecycleEventObserver { _, evento -> if (evento == Lifecycle.Event.ON_RESUME) valor = leer() }
        propietario.lifecycle.addObserver(observador)
        onDispose { propietario.lifecycle.removeObserver(observador) }
    }
    return valor
}

private fun abrirAjustesApp(contexto: Context) {
    val detalles = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${contexto.packageName}"))
    runCatching { contexto.startActivity(detalles) }
}
