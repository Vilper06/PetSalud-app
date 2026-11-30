package com.petsalud.app.ui.componentes

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

val LocaleMx: Locale = Locale.forLanguageTag("es-MX")

/**
 * Los textos internos de Material (selector de fecha, descripciones de accesibilidad) salen en el idioma del
 * teléfono. PetSalud es una app en español: con esto el selector de fecha siempre sale en español.
 */
@Composable
fun ConIdiomaEspanol(contenido: @Composable () -> Unit) {
    val contexto = LocalContext.current
    val config = remember(contexto) { Configuration(contexto.resources.configuration).apply { setLocale(LocaleMx) } }
    val contextoEs = remember(contexto, config) { contexto.createConfigurationContext(config) }
    CompositionLocalProvider(LocalContext provides contextoEs, LocalConfiguration provides config, LocalResources provides contextoEs.resources) { contenido() }
}
