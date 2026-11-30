package com.petsalud.app.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Si el sistema pide "quitar animaciones", la app no se mueve (resortes, transiciones y rebotes se apagan). */
val LocalReducirMovimiento = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PetSaludTheme(content: @Composable () -> Unit) {
    val contexto = LocalContext.current
    val oscuro = isSystemInDarkTheme()
    // Sin color dinámico a propósito: se conserva la paleta aprobada de los mockups, con contrastes medidos.
    val esquema = if (oscuro) EsquemaOscuro else EsquemaClaro
    val reducir = remember {
        runCatching { Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)
    }
    CompositionLocalProvider(LocalReducirMovimiento provides reducir) {
        MaterialExpressiveTheme(
            colorScheme = esquema,
            motionScheme = MotionScheme.expressive(),
            shapes = Formas,
            typography = Tipografia,
            content = content,
        )
    }
}
