package com.petsalud.app.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalTime

/** Selector de hora en 24 horas, usado en los recordatorios y en las citas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoHora(inicial: LocalTime, alElegir: (LocalTime) -> Unit, alCerrar: () -> Unit) {
    // Material toma sus textos del idioma de la configuración: se fuerza español.
    ConIdiomaEspanol {
        val estado = rememberTimePickerState(initialHour = inicial.hour, initialMinute = inicial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = alCerrar,
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(estado) } },
            confirmButton = {
                TextButton(onClick = { alElegir(LocalTime.of(estado.hour, estado.minute)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Aceptar")
                }
            },
            dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
        )
    }
}
