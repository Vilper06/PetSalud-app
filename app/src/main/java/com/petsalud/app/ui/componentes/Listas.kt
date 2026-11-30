package com.petsalud.app.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Una fila de vacuna: ícono redondo, nombre y detalle. El significado va en el texto, el ícono acompaña. */
@Composable
fun FilaVacuna(
    forma: androidx.compose.ui.graphics.Shape,
    titulo: String,
    detalle: String,
    icono: ImageVector,
    descripcionIcono: String,
    fondoIcono: Color,
    colorIcono: Color,
    fondoFila: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    colorTexto: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(shape = forma, color = fondoFila, contentColor = colorTexto, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(fondoIcono), contentAlignment = Alignment.Center) {
                Icon(icono, contentDescription = descripcionIcono, tint = colorIcono, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
