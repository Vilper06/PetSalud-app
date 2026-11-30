package com.petsalud.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.petsalud.app.avisos.Destinos
import com.petsalud.app.navegacion.PetSaludApp
import com.petsalud.app.ui.theme.PetSaludTheme

/** Adónde ir al abrir desde una notificación, el widget o un acceso directo (ver [Destinos]). */
data class Apertura(val destino: String, val mascotaId: String?, val campanaId: String?)

/**
 * Los extras pueden venir de otra app, así que solo pasan destinos conocidos e ids bien formados.
 * Los avisos antiguos solo traían la mascota: se entienden como "abrir su cartilla".
 */
private fun Intent.apertura(): Apertura? {
    val mascota = getStringExtra(Destinos.EXTRA_MASCOTA_ID)?.takeIf(Destinos::idValido)
    val destino = getStringExtra(Destinos.EXTRA_DESTINO) ?: if (mascota != null) Destinos.CARTILLA else return null
    if (!Destinos.destinoValido(destino)) return null
    return Apertura(destino, mascota, getStringExtra(Destinos.EXTRA_CAMPANA_ID)?.takeIf(Destinos::idValido))
}

class MainActivity : ComponentActivity() {
    private var pendiente by mutableStateOf<Apertura?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // PetSalud es una app en español: fechas y selector de fecha (meses, días) salen en español de México.
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("es-MX"))
        // Solo la primera vez: al girar la pantalla no se vuelve a abrir.
        if (savedInstanceState == null) pendiente = intent.apertura()
        setContent {
            PetSaludTheme {
                PetSaludApp(apertura = pendiente, alAbrirListo = { pendiente = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendiente = intent.apertura()
    }
}
