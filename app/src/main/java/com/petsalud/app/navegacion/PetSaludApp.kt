package com.petsalud.app.navegacion

import com.petsalud.app.ui.carnet.retirarCarnetEnLinea
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.petsalud.app.Apertura
import com.petsalud.app.avisos.Destinos
import com.petsalud.app.contenedor
import com.petsalud.app.data.mapa.Overpass
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.armarCarnet
import com.petsalud.app.domain.campanasVisibles
import com.petsalud.app.domain.contextoAsistente
import com.petsalud.app.ui.carnet.MostrarQrPantalla
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.LocalBarrasFijas
import com.petsalud.app.ui.pantallas.AjustesPantalla
import com.petsalud.app.ui.pantallas.AsistentePantalla
import com.petsalud.app.ui.pantallas.AyudaPantalla
import com.petsalud.app.ui.pantallas.CalendarioPantalla
import com.petsalud.app.ui.pantallas.CarnetPantalla
import com.petsalud.app.ui.pantallas.CuentaPantalla
import com.petsalud.app.ui.pantallas.DetalleCampanaPantalla
import com.petsalud.app.ui.pantallas.DetalleVeterinariaPantalla
import com.petsalud.app.ui.pantallas.InicioPantalla
import com.petsalud.app.ui.pantallas.MapaPantalla
import com.petsalud.app.ui.pantallas.NotificacionesPantalla
import com.petsalud.app.ui.pantallas.PrivacidadPantalla
import com.petsalud.app.ui.pantallas.RegistrarMascotaPantalla
import com.petsalud.app.ui.pantallas.RegistrarVacunaPantalla
import com.petsalud.app.ui.pantallas.borrarComprobante
import com.petsalud.app.ui.theme.ClaseAncho
import com.petsalud.app.ui.theme.LocalClaseAncho
import com.petsalud.app.ui.theme.LocalReducirMovimiento
import com.petsalud.app.ui.theme.claseDeAncho
import com.petsalud.app.ui.vm.AgendaViewModel
import com.petsalud.app.ui.vm.AsistenteViewModel
import com.petsalud.app.ui.vm.CartillaViewModel
import com.petsalud.app.ui.vm.MapaViewModel
import com.petsalud.app.ui.vm.MascotasViewModel
import com.petsalud.app.ui.vm.vmCuenta
import com.petsalud.app.ui.vm.vmPetSalud
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Cinco destinos (Ajustes · Mapa · Inicio · Cartilla · Asistente) con Inicio al centro. En teléfono la barra va
// abajo; desde 600 dp, un riel. Lo demás son pantallas de segundo nivel con flecha de regreso y sin barra.
object Ruta {
    const val CALENDARIO = "calendario"
    const val NOTIFICACIONES = "notificaciones"
    const val REGISTRAR = "registrar"
    const val EDITAR = "editar/{id}"
    const val REGISTRAR_VACUNA = "registrar_vacuna/{id}?aplicacion={aplicacion}"
    const val MOSTRAR_QR = "carnet/qr/{mascotaId}"
    const val CUENTA = "cuenta"
    const val PRIVACIDAD = "privacidad"
    const val AYUDA = "ayuda"
    const val VETERINARIA = "veterinaria/{id}"
    const val CAMPANA = "campana/{id}"

    fun editar(id: String) = "editar/$id"
    fun registrarVacuna(id: String) = "registrar_vacuna/$id"
    fun corregirVacuna(id: String, aplicacion: String) = "registrar_vacuna/$id?aplicacion=$aplicacion"
    fun mostrarQr(id: String) = "carnet/qr/$id"
    fun veterinaria(id: String) = "veterinaria/$id"
    fun campana(id: String) = "campana/$id"
}

private val Principales = Destino.entries.map { it.ruta }.toSet()

private fun entreHermanos(a: String?, b: String?) = a in Principales && b in Principales

private fun titulo(ruta: String?): String = when (ruta) {
    Ruta.CALENDARIO -> "Calendario"
    Ruta.NOTIFICACIONES -> "Notificaciones"
    Ruta.REGISTRAR -> "Registrar mascota"
    Ruta.EDITAR -> "Editar mascota"
    Ruta.REGISTRAR_VACUNA -> "Registrar vacuna"
    Ruta.MOSTRAR_QR -> "Mostrar QR"
    Ruta.CUENTA -> "Cuenta"
    Ruta.PRIVACIDAD -> "Privacidad"
    Ruta.AYUDA -> "Ayuda"
    Ruta.VETERINARIA -> "Veterinaria"
    Ruta.CAMPANA -> "Campaña"
    else -> ""
}

/** La barra resalta la sección de origen, aunque la pantalla actual sea de segundo nivel. */
private fun seccionDe(ruta: String?): String = when {
    ruta == null -> Destino.INICIO.ruta
    ruta in Principales -> ruta
    ruta == Ruta.CALENDARIO || ruta == Ruta.NOTIFICACIONES || ruta == Ruta.REGISTRAR -> Destino.INICIO.ruta
    ruta == Ruta.CUENTA || ruta == Ruta.PRIVACIDAD || ruta == Ruta.AYUDA -> Destino.AJUSTES.ruta
    ruta == Ruta.VETERINARIA || ruta == Ruta.CAMPANA -> Destino.MAPA.ruta
    // Registrar vacuna, corregirla, editar la mascota y el QR salen del carnet.
    else -> Destino.CARTILLA.ruta
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PetSaludApp(apertura: Apertura? = null, alAbrirListo: () -> Unit = {}) {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val ruta = entrada?.destination?.route
    val corrutinas = rememberCoroutineScope()
    val contexto = LocalContext.current
    val contenedor = contexto.contenedor
    // El host vive en el Scaffold, encima de la barra y de los botones fijos que registran despejarSnackbar().
    val snackbar = remember { SnackbarHostState() }
    val barrasFijas = remember { SnapshotStateMap<Any, Int>() }
    // La mascota elegida en Inicio manda en Cartilla, Mapa y Asistente.
    var elegida by rememberSaveable { mutableStateOf<String?>(null) }
    var pestanaCarnet by rememberSaveable { mutableIntStateOf(0) }
    var filtroMapa by rememberSaveable { mutableIntStateOf(0) }
    var consultaMapa by rememberSaveable { mutableStateOf<String?>(null) }
    // Acceso directo sin mascota ("Registrar vacuna" o "Mostrar QR"): se pregunta cuál.
    var elegirPara by rememberSaveable { mutableStateOf<String?>(null) }
    // Evita guardar dos veces la misma aplicación si se toca el botón repetidamente.
    var guardandoVacuna by remember { mutableStateOf(false) }
    // Ids que ya existían al pulsar "Registrar": al aparecer uno nuevo se abre su carnet (HU-01 -> HU-03).
    var idsAntes by rememberSaveable { mutableStateOf<List<String>?>(null) }

    val vmMascotas = vmPetSalud { MascotasViewModel(it) }
    val mascotas by vmMascotas.mascotas.collectAsStateWithLifecycle()
    // Un solo modelo de cuenta, mapa y asistente para toda la actividad.
    val cuenta = vmCuenta()
    val estadoCuenta by cuenta.estado.collectAsStateWithLifecycle()
    val mapa: MapaViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MapaViewModel(Overpass(File(contenedor.contexto.cacheDir, "veterinarias")), contenedor.campanas)
            }
        },
    )
    val estadoMapa by mapa.estado.collectAsStateWithLifecycle()
    val asistente: AsistenteViewModel = viewModel(factory = viewModelFactory { initializer { AsistenteViewModel(contenedor.asistente) } })
    val dueno by contenedor.ajustes.dueno.collectAsStateWithLifecycle(null)
    val reducir = LocalReducirMovimiento.current
    val mascota = mascotas?.let { lista -> lista.firstOrNull { it.id == elegida } ?: lista.firstOrNull() }

    fun irA(destino: Destino) {
        if (destino == Destino.INICIO) {
            nav.popBackStack(Destino.INICIO.ruta, inclusive = false)
        } else {
            nav.navigate(destino.ruta) { popUpTo(Destino.INICIO.ruta) { inclusive = false }; launchSingleTop = true }
        }
    }
    fun verCarnet(id: String, pestana: Int = 0) {
        elegida = id
        pestanaCarnet = pestana
        irA(Destino.CARTILLA)
    }
    fun verMapa(filtro: Int, consulta: String? = null) {
        filtroMapa = filtro
        consultaMapa = consulta
        irA(Destino.MAPA)
    }
    fun registrarMascota() = nav.navigate(Ruta.REGISTRAR) { launchSingleTop = true }

    // Avisos, widget y accesos directos: se espera a tener las mascotas para saber adónde ir.
    LaunchedEffect(apertura, mascotas) {
        val pedido = apertura ?: return@LaunchedEffect
        val lista = mascotas ?: return@LaunchedEffect
        alAbrirListo()
        val id = pedido.mascotaId?.takeIf { buscado -> lista.any { it.id == buscado } }
        when (pedido.destino) {
            Destinos.CARTILLA -> id?.let { verCarnet(it) }
            Destinos.CAMPANA -> pedido.campanaId?.let {
                mapa.cargarCampanas()
                nav.navigate(Ruta.campana(it))
            } ?: verMapa(2)
            Destinos.REGISTRAR_VACUNA, Destinos.MOSTRAR_QR -> {
                val unica = id ?: lista.singleOrNull()?.id
                when {
                    lista.isEmpty() -> {
                        registrarMascota()
                        corrutinas.launch { snackbar.showSnackbar("Primero registra a tu mascota") }
                    }
                    unica == null -> elegirPara = pedido.destino
                    else -> {
                        elegida = unica
                        nav.navigate(if (pedido.destino == Destinos.MOSTRAR_QR) Ruta.mostrarQr(unica) else Ruta.registrarVacuna(unica))
                    }
                }
            }
        }
    }

    // Tras registrar una mascota queda elegida y se abre su carnet.
    LaunchedEffect(mascotas, idsAntes) {
        val antes = idsAntes ?: return@LaunchedEffect
        val nueva = mascotas?.firstOrNull { it.id !in antes } ?: return@LaunchedEffect
        idsAntes = null
        verCarnet(nueva.id)
    }

    elegirPara?.let { destino ->
        AlertDialog(
            onDismissRequest = { elegirPara = null },
            title = { Text("¿De qué mascota?") },
            text = {
                Column {
                    mascotas.orEmpty().forEach { m ->
                        TextButton(
                            onClick = {
                                elegirPara = null
                                elegida = m.id
                                nav.navigate(if (destino == Destinos.MOSTRAR_QR) Ruta.mostrarQr(m.id) else Ruta.registrarVacuna(m.id))
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(m.nombre) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { elegirPara = null }) { Text("Cancelar") } },
        )
    }

    // El diseño se decide con el tamaño real de la ventana, no con las medidas de un teléfono.
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val clase = claseDeAncho(maxWidth)
        val alturaCorta = maxHeight < 480.dp
        // Barra inferior en teléfono; riel desde 600 dp de ancho o si la pantalla es baja (teléfono de lado).
        val conRiel = clase != ClaseAncho.Compacta || alturaCorta
        // Los dos paneles necesitan además altura.
        val claseEfectiva = if (clase == ClaseAncho.Expandida && alturaCorta) ClaseAncho.Media else clase
        // La navegación está siempre menos en "Mostrar QR" (pantalla completa) y con el teclado abierto.
        val tecladoVisible = WindowInsets.isImeVisible
        val sinBarra = ruta == Ruta.MOSTRAR_QR || tecladoVisible
        val seccion = seccionDe(ruta)

        CompositionLocalProvider(LocalClaseAncho provides claseEfectiva, LocalBarrasFijas provides barrasFijas) {
            Row(Modifier.fillMaxSize()) {
                if (conRiel && !sinBarra) RielPrincipal(seccion, ::irA)
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentWindowInsets = if (conRiel) WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)
                    else WindowInsets.systemBars,
                    snackbarHost = {
                        val libre = with(LocalDensity.current) { (barrasFijas.values.maxOrNull() ?: 0).toDp() }
                        SnackbarHost(snackbar, Modifier.padding(bottom = libre))
                    },
                    topBar = {
                        // Los cinco destinos principales traen su propio encabezado.
                        if (ruta !in Principales && ruta != null) {
                            TopAppBar(
                                title = {
                                    val corrigiendo = ruta == Ruta.REGISTRAR_VACUNA && entrada?.arguments?.getString("aplicacion") != null
                                    Text(if (corrigiendo) "Corregir vacuna" else titulo(ruta), style = MaterialTheme.typography.headlineSmall)
                                },
                                navigationIcon = {
                                    IconButton(onClick = { nav.popBackStack() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                            )
                        }
                    },
                    bottomBar = { if (!conRiel && !sinBarra) BarraPrincipal(seccion, ::irA) },
                ) { padding ->
                    val resorte = spring<IntOffset>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
                    NavHost(
                        nav,
                        startDestination = Destino.INICIO.ruta,
                        modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
                        // Entre destinos principales: fundido. Hacia pantallas de segundo nivel: deslizamiento corto.
                        enterTransition = { if (reducir) EnterTransition.None else if (entreHermanos(initialState.destination.route, targetState.destination.route)) fadeIn(tween(200)) else slideInHorizontally(resorte) { it / 6 } + fadeIn(tween(220)) },
                        exitTransition = { if (reducir) ExitTransition.None else if (entreHermanos(initialState.destination.route, targetState.destination.route)) fadeOut(tween(100)) else slideOutHorizontally(resorte) { -it / 10 } + fadeOut(tween(120)) },
                        popEnterTransition = { if (reducir) EnterTransition.None else if (entreHermanos(initialState.destination.route, targetState.destination.route)) fadeIn(tween(200)) else slideInHorizontally(resorte) { -it / 10 } + fadeIn(tween(220)) },
                        popExitTransition = { if (reducir) ExitTransition.None else if (entreHermanos(initialState.destination.route, targetState.destination.route)) fadeOut(tween(100)) else slideOutHorizontally(resorte) { it / 6 } + fadeOut(tween(120)) },
                    ) {
                        composable(Destino.INICIO.ruta) {
                            val lista = mascotas
                            if (lista == null) {
                                Cargando()
                            } else {
                                val agenda = vmPetSalud { AgendaViewModel(it) }
                                val eventos by agenda.eventos.collectAsStateWithLifecycle()
                                val aplicaciones = aplicacionesDe(mascota)
                                val carnet = remember(mascota, aplicaciones) {
                                    mascota?.let { armarCarnet(it, aplicaciones, null, LocalDate.now()) }
                                }
                                InicioPantalla(
                                    mascotas = lista,
                                    elegida = mascota,
                                    // El nombre sale de la cuenta o de los datos del carnet; sin sesión solo se saluda.
                                    nombreUsuario = estadoCuenta.usuario?.let { (it.nombre ?: dueno?.nombre)?.substringBefore(' ') },
                                    carnet = carnet,
                                    eventos = eventos.orEmpty(),
                                    campana = campanasVisibles(
                                        estadoMapa.campanas, mascota?.especie,
                                        estadoMapa.centro?.let { it.lat to it.lng }, LocalDate.now(),
                                    ).firstOrNull(),
                                    alElegir = { elegida = it },
                                    alRegistrarMascota = ::registrarMascota,
                                    alNotificaciones = { nav.navigate(Ruta.NOTIFICACIONES) },
                                    alVerCarnet = { irA(Destino.CARTILLA) },
                                    alResolver = { id -> elegida = id; nav.navigate(Ruta.registrarVacuna(id)) },
                                    alCalendario = { nav.navigate(Ruta.CALENDARIO) },
                                    alVerCampana = { nav.navigate(Ruta.campana(it)) },
                                    alVeterinarias = { verMapa(1) },
                                    alCampanas = { verMapa(2) },
                                )
                            }
                        }
                        composable(Destino.CARTILLA.ruta) {
                            val lista = mascotas
                            when {
                                                                lista == null -> Cargando()
                                mascota == null -> SinMascotas(::registrarMascota)
                                else -> {
                                    val vm = vmPetSalud(key = "cartilla-${mascota.id}") { CartillaViewModel(it, mascota.id) }
                                    val cartilla by vm.cartilla.collectAsStateWithLifecycle()
                                    cartilla?.let { c ->
                                        CarnetPantalla(
                                            mascotas = lista,
                                            cartilla = c,
                                            dueno = dueno,
                                            pestana = pestanaCarnet,
                                            alCambiarPestana = { pestanaCarnet = it },
                                            alElegir = { elegida = it },
                                            alRegistrarVacuna = { nav.navigate(Ruta.registrarVacuna(c.mascota.id)) },
                                            alCorregir = { nav.navigate(Ruta.corregirVacuna(c.mascota.id, it)) },
                                            alEditar = { nav.navigate(Ruta.editar(c.mascota.id)) },
                                            alCambiarPeso = { id, peso ->
                                                corrutinas.launch {
                                                    runCatching { contenedor.mascotas.cambiarPeso(id, peso) }
                                                        .onFailure { snackbar.showSnackbar("No se pudo guardar el peso. Intenta de nuevo.") }
                                                }
                                            },
                                            alMostrarQr = { nav.navigate(Ruta.mostrarQr(c.mascota.id)) },
                                            alDondeVacunar = { verMapa(1) },
                                            alVerFuentes = { nav.navigate(Ruta.AYUDA) },
                                            alFallar = { corrutinas.launch { snackbar.showSnackbar(it) } },
                                        )
                                    } ?: Cargando()
                                }
                            }
                        }
                        composable(Destino.MAPA.ruta) {
                            MapaPantalla(
                                vm = mapa,
                                especie = mascota?.especie,
                                filtro = filtroMapa,
                                alCambiarFiltro = { filtroMapa = it },
                                consultaInicial = consultaMapa,
                                alUsarConsulta = { consultaMapa = null },
                                alAbrirVeterinaria = { nav.navigate(Ruta.veterinaria(it)) },
                                alAbrirCampana = { nav.navigate(Ruta.campana(it)) },
                            )
                        }
                        composable(Destino.ASISTENTE.ruta) {
                            val aplicaciones = aplicacionesDe(mascota)
                            val todas by produceTodas(mascotas)
                            AsistentePantalla(
                                vm = asistente,
                                mascotas = mascotas.orEmpty(),
                                elegida = mascota,
                                aplicaciones = aplicaciones,
                                contextoMascotas = contextoAsistente(mascotas.orEmpty(), todas, LocalDate.now()),
                                veterinarias = estadoMapa.veterinarias,
                                alVerCartilla = { verCarnet(it) },
                                alBuscarVeterinarias = { verMapa(1, it) },
                            )
                        }
                        composable(Destino.AJUSTES.ruta) {
                            AjustesPantalla(
                                mascotas = mascotas,
                                cuenta = estadoCuenta,
                                googleDisponible = cuenta.googleDisponible,
                                alIniciarConGoogle = cuenta::iniciarConGoogle,
                                alEntrarConCorreo = { nav.navigate(Ruta.CUENTA) },
                                alSincronizar = cuenta::sincronizarAhora,
                                alCerrarSesion = cuenta::cerrarSesion,
                                alEliminarCuenta = cuenta::eliminarCuenta,
                                alElegirEstrategia = cuenta::elegirEstrategia,
                                alCancelarConflicto = cuenta::cancelarConflicto,
                                alPrivacidad = { nav.navigate(Ruta.PRIVACIDAD) },
                                alAyuda = { nav.navigate(Ruta.AYUDA) },
                            )
                        }
                        composable(Ruta.CALENDARIO) {
                            CalendarioPantalla(alAbrirCartilla = { verCarnet(it) }, alDondeVacunar = { verMapa(1) })
                        }
                        composable(Ruta.NOTIFICACIONES) {
                            NotificacionesPantalla(alAbrirCartilla = { verCarnet(it) }, alConfigurar = { irA(Destino.AJUSTES) })
                        }
                        composable(Ruta.PRIVACIDAD) { PrivacidadPantalla() }
                        composable(Ruta.AYUDA) { AyudaPantalla(alMapa = { verMapa(1) }) }
                        composable(Ruta.MOSTRAR_QR, listOf(navArgument("mascotaId") { type = NavType.StringType })) { e ->
                            MostrarQrPantalla(e.arguments?.getString("mascotaId").orEmpty(), alVolver = { nav.popBackStack() })
                        }
                        composable(Ruta.REGISTRAR) {
                            RegistrarMascotaPantalla(
                                inicial = null,
                                textoBoton = "Registrar mascota",
                                alGuardar = { datos, aprox, foto ->
                                    // Se recuerdan las mascotas actuales; cuando aparezca la nueva se abre su perfil.
                                    idsAntes = mascotas.orEmpty().map { it.id }
                                    val nombre = datos.nombre.trim()
                                    vmMascotas.guardar(datos, aprox, id = null, foto = foto) {
                                        corrutinas.launch { snackbar.showSnackbar("Se registró a «$nombre»") }
                                    }
                                },
                            )
                        }
                        composable(Ruta.EDITAR, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                            val id = e.arguments?.getString("id")
                            val mascota = mascotas?.firstOrNull { it.id == id }
                            if (mascota == null) {
                                Cargando()
                            } else {
                                RegistrarMascotaPantalla(
                                    inicial = mascota,
                                    textoBoton = "Guardar cambios",
                                    alGuardar = { datos, aprox, foto ->
                                        vmMascotas.guardar(datos, aprox, id = mascota.id, foto = foto) {
                                            nav.popBackStack()
                                            corrutinas.launch { snackbar.showSnackbar("Cambios guardados") }
                                        }
                                    },
                                    alEliminar = {
                                        corrutinas.launch {
                                            // La base de datos no sabe de archivos: se anotan antes y se borran después de eliminar.
                                            val comprobantes = contexto.contenedor.mascotas.observarAplicaciones(mascota.id)
                                                .first().mapNotNull { it.comprobanteUri }
                                            // Su carnet publicado no debe seguir en internet (sin red caduca solo a los 30 días).
                                            launch { runCatching { retirarCarnetEnLinea(contexto, mascota.id) } }
                                            vmMascotas.eliminar(mascota.id) {
                                                comprobantes.forEach { borrarComprobante(contexto, it) }
                                                nav.popBackStack(Destino.INICIO.ruta, inclusive = false)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        composable(
                            Ruta.REGISTRAR_VACUNA,
                            listOf(
                                navArgument("id") { type = NavType.StringType },
                                navArgument("aplicacion") { type = NavType.StringType; nullable = true; defaultValue = null },
                            ),
                        ) { e ->
                            val id = e.arguments?.getString("id").orEmpty()
                            val aCorregir = e.arguments?.getString("aplicacion")
                            val vm = vmPetSalud(key = "cartilla-$id") { CartillaViewModel(it, id) }
                            val cartilla by vm.cartilla.collectAsStateWithLifecycle()
                            val repositorio = contexto.contenedor.mascotas
                            cartilla?.let { c ->
                                val anterior = c.aplicaciones.firstOrNull { it.id == aCorregir }
                                RegistrarVacunaPantalla(c.mascota, c.aplicaciones, inicial = anterior) { datos, comprobante ->
                                    if (guardandoVacuna) return@RegistrarVacunaPantalla
                                    guardandoVacuna = true
                                    corrutinas.launch {
                                        // Se guarda con la misma tabla de siempre; el comprobante ya existe en la entidad.
                                        val guardado = runCatching {
                                            // Mismo id al corregir: el repositorio fija corregidaEn y conserva creadaEn.
                                            repositorio.registrarAplicacion(
                                                VacunaAplicada(
                                                    id = anterior?.id ?: UUID.randomUUID().toString(),
                                                    mascotaId = c.mascota.id,
                                                    vacunaId = requireNotNull(datos.vacunaId),
                                                    fecha = requireNotNull(datos.fecha),
                                                    dosis = datos.dosisTexto.trim().toIntOrNull(),
                                                    lote = datos.lote.trim().ifEmpty { null },
                                                    clinica = datos.clinica.trim().ifEmpty { null },
                                                    comprobanteUri = comprobante,
                                                    observaciones = datos.observaciones.trim().ifEmpty { null },
                                                ),
                                            )
                                        }
                                        guardandoVacuna = false
                                        if (guardado.isSuccess) {
                                            // El comprobante reemplazado o quitado ya no lo usa nadie.
                                            anterior?.comprobanteUri?.takeIf { it != comprobante }?.let { borrarComprobante(contexto, it) }
                                            nav.popBackStack()
                                            snackbar.showSnackbar(if (anterior == null) "Vacuna registrada" else "Registro corregido")
                                        } else {
                                            snackbar.showSnackbar("No se pudo guardar. Intenta de nuevo.")
                                        }
                                    }
                                }
                            } ?: Cargando()
                        }
                        composable(Ruta.VETERINARIA, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                            val id = e.arguments?.getString("id").orEmpty()
                            DetalleVeterinariaPantalla(estadoMapa.let { mapa.veterinaria(id) }, mascota?.especie)
                        }
                        composable(Ruta.CAMPANA, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                            val id = e.arguments?.getString("id")
                            DetalleCampanaPantalla(estadoMapa.campanas.firstOrNull { it.id == id })
                        }
                        composable(Ruta.CUENTA) {
                            CuentaPantalla(
                                estado = estadoCuenta,
                                alIniciarSesion = cuenta::iniciarSesion,
                                alCrearCuenta = cuenta::crearCuenta,
                                alRecuperar = cuenta::recuperarContrasena,
                                alCerrarSesion = cuenta::cerrarSesion,
                                alSincronizar = cuenta::sincronizarAhora,
                                alElegirEstrategia = cuenta::elegirEstrategia,
                                alCancelarConflicto = cuenta::cancelarConflicto,
                                googleDisponible = cuenta.googleDisponible,
                                alIniciarConGoogle = cuenta::iniciarConGoogle,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dosis registradas de una mascota (vacío mientras no hay mascota). */
@Composable
private fun aplicacionesDe(mascota: Mascota?): List<VacunaAplicada> {
    if (mascota == null) return emptyList()
    val vm = vmPetSalud(key = "cartilla-${mascota.id}") { CartillaViewModel(it, mascota.id) }
    val cartilla by vm.cartilla.collectAsStateWithLifecycle()
    return cartilla?.takeIf { it.mascota.id == mascota.id }?.aplicaciones.orEmpty()
}

/** Todas las dosis, para el contexto del asistente. */
@Composable
private fun produceTodas(mascotas: List<Mascota>?): androidx.compose.runtime.State<List<VacunaAplicada>> {
    val repositorio = LocalContext.current.contenedor.mascotas
    return androidx.compose.runtime.produceState(emptyList<VacunaAplicada>(), mascotas) { value = repositorio.todasLasAplicaciones() }
}

@Composable
private fun SinMascotas(alRegistrar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Registra una mascota para ver su carnet.", style = MaterialTheme.typography.titleLarge)
        BotonPrincipal("Registrar mascota", icono = Icons.Filled.Add, onClick = alRegistrar)
    }
}

@Composable
private fun Cargando() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
