package com.petsalud.app.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged

/** Alturas (px) de lo que las pantallas dejan fijo abajo; el Snackbar se coloca por encima de la mayor. */
val LocalBarrasFijas = staticCompositionLocalOf { SnapshotStateMap<Any, Int>() }

/** Para barras de botones o FAB anclados abajo. Va antes del `padding` exterior para que también se cuente. */
@Composable
fun Modifier.despejarSnackbar(): Modifier {
    val barras = LocalBarrasFijas.current
    val clave = remember { Any() }
    DisposableEffect(barras) { onDispose { barras.remove(clave) } }
    return onSizeChanged { barras[clave] = it.height }
}
