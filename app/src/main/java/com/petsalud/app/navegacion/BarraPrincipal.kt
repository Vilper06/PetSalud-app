package com.petsalud.app.navegacion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.petsalud.app.ui.theme.azulMarca
import com.petsalud.app.ui.theme.sobreAzulMarca

/** Los cinco destinos principales, en el orden de la barra inferior: Inicio al centro. */
enum class Destino(val ruta: String, val etiqueta: String, val icono: ImageVector) {
    AJUSTES("ajustes", "Ajustes", Icons.Outlined.Settings),
    MAPA("mapa", "Mapa", Icons.Outlined.Map),
    INICIO("inicio", "Inicio", Icons.Outlined.Home),
    CARTILLA("carnet", "Cartilla", Icons.Outlined.Badge),
    ASISTENTE("asistente", "Asistente", Icons.Outlined.AutoAwesome),
}

/** En el riel van de arriba abajo con Inicio primero. */
private val OrdenRiel = listOf(Destino.INICIO, Destino.CARTILLA, Destino.MAPA, Destino.ASISTENTE, Destino.AJUSTES)

/** Duración compartida para el cambio de Inicio (barra y riel). */
private const val TRANSICION_MS = 240

/** Inicio: círculo tonal y sin sombra cuando no está activo; azul y elevado cuando lo está. */
@Composable
private fun IconoInicio(elegido: Boolean, tamano: Dp, icono: ImageVector) {
    val c = MaterialTheme.colorScheme
    val fondo by animateColorAsState(
        targetValue = if (elegido) c.azulMarca else c.surfaceContainerHigh,
        animationSpec = tween(TRANSICION_MS),
        label = "fondo-inicio",
    )
    val tono by animateColorAsState(
        targetValue = if (elegido) c.sobreAzulMarca else c.onSurfaceVariant,
        animationSpec = tween(TRANSICION_MS),
        label = "tono-inicio",
    )
    val elevacion by animateDpAsState(
        targetValue = if (elegido) 6.dp else 0.dp,
        animationSpec = tween(TRANSICION_MS),
        label = "sombra-inicio",
    )
    Box(
        Modifier.size(tamano).shadow(elevacion, CircleShape).clip(CircleShape).background(fondo),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icono,
            contentDescription = null,
            tint = tono,
            modifier = Modifier.size((tamano.value * 0.55f).dp),
        )
    }
}

/** Barra de teléfono: Inicio destaca solo cuando es el destino activo. */
@Composable
fun BarraPrincipal(seccion: String?, alElegir: (Destino) -> Unit) {
    val c = MaterialTheme.colorScheme
    val densidad = LocalDensity.current
    // Las etiquetas no crecen más de 1.15x: con letra al 150 % se cortarían.
    CompositionLocalProvider(LocalDensity provides Density(densidad.density, minOf(densidad.fontScale, 1.15f))) {
        Box(Modifier.fillMaxWidth()) {
            Surface(color = c.surfaceContainer, modifier = Modifier.matchParentSize().padding(top = 18.dp)) {}
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 6.dp).selectableGroup(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Destino.entries.forEach { d ->
                    val elegido = seccion == d.ruta
                    val centro = d == Destino.INICIO
                    Column(
                        Modifier.weight(1f).heightIn(min = 56.dp)
                            .selectable(selected = elegido, role = Role.Tab, onClick = { alElegir(d) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (centro) {
                            IconoInicio(elegido, 58.dp, d.icono)
                        } else {
                            // El elegido se marca con una píldora además del color y del texto.
                            Box(
                                Modifier.padding(top = 4.dp).clip(CircleShape)
                                    .background(if (elegido) c.primaryContainer else c.surfaceContainer)
                                    .padding(horizontal = 14.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    d.icono, contentDescription = null, modifier = Modifier.size(24.dp),
                                    tint = if (elegido) c.onPrimaryContainer else c.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            d.etiqueta,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (elegido) c.primary else c.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RielPrincipal(seccion: String?, alElegir: (Destino) -> Unit) {
    val c = MaterialTheme.colorScheme
    NavigationRail(containerColor = c.surfaceContainer) {
        OrdenRiel.forEach { d ->
            val elegido = seccion == d.ruta
            val centro = d == Destino.INICIO
            NavigationRailItem(
                selected = elegido,
                onClick = { alElegir(d) },
                icon = {
                    if (centro) {
                        IconoInicio(elegido, 40.dp, d.icono)
                    } else {
                        Icon(d.icono, contentDescription = null)
                    }
                },
                label = { Text(d.etiqueta, style = MaterialTheme.typography.labelMedium) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    // El riel usa el mismo círculo que la barra: nada de pastillas ni sombras extra.
                    indicatorColor = Color.Transparent,
                    selectedIconColor = if (centro) Color.Unspecified else c.onPrimaryContainer,
                    unselectedIconColor = c.onSurfaceVariant,
                    selectedTextColor = if (elegido) c.primary else c.onSurfaceVariant,
                    unselectedTextColor = c.onSurfaceVariant,
                ),
                modifier = Modifier.heightIn(min = 64.dp),
            )
        }
    }
}
