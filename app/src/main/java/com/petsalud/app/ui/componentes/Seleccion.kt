package com.petsalud.app.ui.componentes

import com.petsalud.app.ui.theme.FormaTarjeta
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Campo de formulario con etiqueta encima y una lista de opciones (vacuna, dosis, refuerzo).
 * El error va debajo con ícono y texto, como el resto de los campos.
 */
@Composable
fun CampoSeleccion(
    etiqueta: String,
    valor: String?,
    marcador: String,
    opciones: List<String>,
    alElegir: (Int) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    var abierto by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.titleSmall)
        Box {
            Surface(
                onClick = { abierto = true },
                shape = MaterialTheme.shapes.small,
                color = c.surfaceContainerLowest,
                contentColor = c.onSurface,
                border = BorderStroke(if (error != null) 2.dp else 1.dp, if (error != null) c.error else c.outline),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        valor ?: marcador,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (valor == null) c.onSurfaceVariant else c.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Elegir $etiqueta")
                }
            }
            DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                opciones.forEachIndexed { i, opcion ->
                    DropdownMenuItem(
                        text = { Text(opcion, style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            abierto = false
                            alElegir(i)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        if (error != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(16.dp))
                Text(error, color = c.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Fila de ajuste: título, detalle y valor a la derecha. Toda la fila es el objetivo táctil. */
@Composable
fun FilaAjuste(
    titulo: String,
    detalle: String? = null,
    valor: String? = null,
    icono: ImageVector? = null,
    alTocar: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    // En pantallas angostas el valor baja de línea; al lado, partiría el título a media palabra.
    val angosta = LocalConfiguration.current.screenWidthDp < 360
    val textoValor: @Composable (String) -> Unit = {
        Text(it, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
    }
    val contenido: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (icono != null) Icon(icono, contentDescription = null, tint = c.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                if (valor != null && angosta) textoValor(valor)
            }
            if (valor != null && !angosta) textoValor(valor)
            if (alTocar != null) Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.onSurfaceVariant)
        }
    }
    if (alTocar != null) {
        Surface(onClick = alTocar, shape = FormaTarjeta, color = c.surfaceContainerLow, modifier = modifier.fillMaxWidth()) { contenido() }
    } else {
        Surface(shape = FormaTarjeta, color = c.surfaceContainerLow, modifier = modifier.fillMaxWidth()) { contenido() }
    }
}
