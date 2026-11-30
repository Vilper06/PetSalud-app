package com.petsalud.app

import android.app.Application
import android.content.Context
import com.petsalud.app.data.FotosMascota
import com.petsalud.app.data.MascotasRepository
import com.petsalud.app.data.Sincronizador
import com.petsalud.app.data.db.PetSaludDatabase
import com.petsalud.app.data.prefs.AjustesRepo
import com.petsalud.app.data.nube.AsistenteGemini
import com.petsalud.app.data.nube.AsistenteIA
import com.petsalud.app.data.nube.AsistenteNoDisponible
import com.petsalud.app.data.nube.ARCHIVO_CAMPANAS_OFICIALES
import com.petsalud.app.data.nube.CampanasOficiales
import com.petsalud.app.data.nube.CuentaNoDisponible
import com.petsalud.app.data.nube.FirestoreCampanas
import com.petsalud.app.data.nube.FuenteCampanas
import com.petsalud.app.data.nube.proveedorAppCheck
import com.petsalud.app.data.nube.FirebaseCuenta
import com.petsalud.app.data.nube.FirestoreNube
import com.petsalud.app.data.nube.NubeDatos
import com.petsalud.app.data.nube.ServicioCuenta
import com.petsalud.app.domain.EstrategiaSync
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.petsalud.app.widget.ProximaVacunaWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Arma las piezas compartidas de la app una sola vez (sin framework de inyección). */
class ContenedorApp(context: Context) {
    private val baseDatos = PetSaludDatabase.crear(context)
    val mascotas = MascotasRepository(baseDatos, borrarFoto = { FotosMascota.borrar(context.applicationContext, it) })
    val ajustes = AjustesRepo(context.applicationContext)
    val contexto: Context = context.applicationContext

    // Firebase solo existe si el proyecto está configurado (google-services.json); si no, la app
    // funciona igual con Room y la pantalla de cuenta avisa que no está disponible.
    private val firebaseListo = FirebaseApp.getApps(context).isNotEmpty()
    val cuenta: ServicioCuenta = if (firebaseListo) FirebaseCuenta(context.applicationContext) else CuentaNoDisponible
    private val nube: NubeDatos = if (firebaseListo) FirestoreNube() else CuentaNoDisponible
    val sincronizador = Sincronizador(mascotas, nube)

    // La UI solo usa las interfaces. Sin google-services.json quedan las alternativas locales.
    val asistente: AsistenteIA = if (firebaseListo) AsistenteGemini() else AsistenteNoDisponible
    val campanas: FuenteCampanas = CampanasOficiales(
        leer = { context.applicationContext.assets.open(ARCHIVO_CAMPANAS_OFICIALES).bufferedReader().use { it.readText() } },
        remota = if (firebaseListo) FirestoreCampanas() else null,
    )

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        // Cada cambio local refresca el widget y, con sesión iniciada, se copia a la nube sin hacer esperar.
        // COMBINAR nunca borra: las opciones que borran solo se ejecutan desde el aviso de conflicto.
        mascotas.alCambiarDatos = {
            alcance.launch { runCatching { ProximaVacunaWidget.actualizar(this@ContenedorApp.contexto) } }
            if (firebaseListo) {
                alcance.launch {
                    val usuario = cuenta.usuario.first() ?: return@launch
                    runCatching { sincronizador.ejecutar(usuario.uid, EstrategiaSync.COMBINAR) }
                }
            }
        }
    }
}

class PetSaludAplicacion : Application() {
    val contenedor: ContenedorApp by lazy { ContenedorApp(this) }

    override fun onCreate() {
        super.onCreate()
        // App Check debe instalarse antes de usar cualquier servicio de Firebase (AI Logic lo exige).
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            Firebase.appCheck.installAppCheckProviderFactory(proveedorAppCheck())
        }
    }
}

val Context.contenedor: ContenedorApp
    get() = (applicationContext as PetSaludAplicacion).contenedor
