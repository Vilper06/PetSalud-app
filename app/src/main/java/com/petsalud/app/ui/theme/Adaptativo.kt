package com.petsalud.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Clases de ancho de ventana de Material (compacta < 600 dp, media < 840 dp, expandida >= 840 dp). */
enum class ClaseAncho { Compacta, Media, Expandida }

fun claseDeAncho(ancho: Dp): ClaseAncho = when {
    ancho < 600.dp -> ClaseAncho.Compacta
    ancho < 840.dp -> ClaseAncho.Media
    else -> ClaseAncho.Expandida
}

/** Se calcula una sola vez en la raíz (con el tamaño real de la ventana) y se lee donde haga falta. */
val LocalClaseAncho = compositionLocalOf { ClaseAncho.Compacta }

/** Centra el contenido y le pone un ancho máximo legible en pantallas anchas (formularios, perfil). */
@Composable
fun ColumnaCentrada(maximo: Dp = 640.dp, contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maximo).fillMaxHeight()) { contenido() }
    }
}
