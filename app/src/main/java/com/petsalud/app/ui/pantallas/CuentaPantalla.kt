package com.petsalud.app.ui.pantallas

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.EstrategiaSync
import com.petsalud.app.domain.ResumenSync
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.ui.componentes.BotonPrincipal
import com.petsalud.app.ui.componentes.BotonTonal
import com.petsalud.app.ui.componentes.CampoTexto
import com.petsalud.app.ui.componentes.LogoPetSalud
import com.petsalud.app.ui.theme.ColumnaCentrada
import com.petsalud.app.ui.theme.FormaTarjetaGrande
import com.petsalud.app.ui.vm.EstadoCuenta

/**
 * Cuenta opcional: sin ella todo queda en el teléfono; con ella, además,
 * se guarda una copia en la nube para ver las mismas mascotas desde otro dispositivo.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CuentaPantalla(
    estado: EstadoCuenta,
    alIniciarSesion: (String, String) -> Unit,
    alCrearCuenta: (String, String) -> Unit,
    alRecuperar: (String) -> Unit,
    alCerrarSesion: () -> Unit,
    alSincronizar: () -> Unit,
    alElegirEstrategia: (EstrategiaSync) -> Unit,
    alCancelarConflicto: () -> Unit,
    /** Muestra "Continuar con Google" si la copia lo tiene configurado. */
    googleDisponible: Boolean = false,
    alIniciarConGoogle: (android.content.Context) -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    ColumnaCentrada(maximo = 640.dp) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Arriba, para que se vea aunque el formulario sea más alto que la pantalla.
            if (estado.trabajando) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(48.dp)) }
            }
            estado.mensaje?.let {
                Surface(shape = RoundedCornerShape(20.dp), color = c.secondaryContainer, contentColor = c.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null)
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            when {
                !estado.disponible -> {
                    Surface(shape = FormaTarjetaGrande, color = c.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(64.dp).clip(MaterialShapes.Cookie6Sided.toShape()).background(c.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.CloudOff, contentDescription = null, tint = c.onTertiaryContainer, modifier = Modifier.size(32.dp)) }
                            Text("Cuenta no disponible", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Puedes usar PetSalud sin cuenta: tus mascotas se guardan en este teléfono. " +
                                    "La copia en la nube se activará cuando se configure Firebase en esta copia de la app.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
                estado.usuario != null -> {
                    val correo = estado.usuario.correo
                    Surface(shape = FormaTarjetaGrande, color = c.primaryContainer, contentColor = c.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(72.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(c.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    (correo?.firstOrNull() ?: 'P').uppercaseChar().toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = c.onPrimary,
                                )
                            }
                            Text("Tu cuenta", style = MaterialTheme.typography.labelLarge)
                            Text(correo ?: "Sesión iniciada", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Tus mascotas se copian a la nube y puedes verlas iniciando sesión en otro dispositivo.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    BotonPrincipal("Sincronizar ahora", icono = Icons.Filled.Sync, onClick = alSincronizar)
                    BotonTonal("Cerrar sesión", icono = Icons.AutoMirrored.Filled.Logout, onClick = alCerrarSesion)
                }
                else -> {
                    if (googleDisponible) {
                        val actividad = androidx.compose.ui.platform.LocalContext.current
                        BotonTonal("Continuar con Google") { alIniciarConGoogle(actividad) }
                    }
                    FormularioAcceso(alIniciarSesion, alCrearCuenta, alRecuperar)
                }
            }
        }
    }

    estado.conflicto?.let { DialogoConflicto(it, alElegirEstrategia, alCancelarConflicto) }
}

@Composable
private fun FormularioAcceso(
    alIniciarSesion: (String, String) -> Unit,
    alCrearCuenta: (String, String) -> Unit,
    alRecuperar: (String) -> Unit,
) {
    var correo by rememberSaveable { mutableStateOf("") }
    var contrasena by rememberSaveable { mutableStateOf("") }
    var intento by rememberSaveable { mutableStateOf(false) }
    var verContrasena by rememberSaveable { mutableStateOf(false) }

    val errorCorreo = if (correo.isBlank()) "Escribe tu correo" else Entrada.error(TipoCampo.CORREO, correo)
    val errorContrasena = if (contrasena.length < 6) "Mínimo 6 caracteres" else null

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LogoPetSalud(56.dp)
        Column {
            Text("Guarda a tus peludos en la nube", style = MaterialTheme.typography.titleLarge)
        }
    }
    Text(
        "Es opcional. Sirve para ver tus mascotas desde otro dispositivo.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    CampoTexto(
        correo, { correo = Entrada.filtrar(TipoCampo.CORREO, it) }, "Correo",
        error = if (intento) errorCorreo else null,
        tipoTeclado = KeyboardType.Email,
        iconoInicial = Icons.Filled.Email,
        tipo = TipoCampo.CORREO,
    )
    OutlinedTextField(
        value = contrasena,
        // Una contraseña admite cualquier signo (si se filtrara, quien use @ o # no podría entrar):
        // solo se quitan caracteres de control y emojis.
        onValueChange = { nueva -> contrasena = nueva.filterNot { it.isISOControl() || it.isSurrogate() }.take(128) },
        label = { Text("Contraseña") },
        singleLine = true,
        isError = intento && errorContrasena != null,
        supportingText = if (intento && errorContrasena != null) ({ Text(errorContrasena) }) else null,
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { verContrasena = !verContrasena }, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (verContrasena) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (verContrasena) "Ocultar contraseña" else "Mostrar contraseña",
                )
            }
        },
        visualTransformation = if (verContrasena) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    BotonPrincipal("Iniciar sesión") {
        intento = true
        if (errorCorreo == null && errorContrasena == null) alIniciarSesion(correo, contrasena)
    }
    BotonTonal("Crear cuenta") {
        intento = true
        if (errorCorreo == null && errorContrasena == null) alCrearCuenta(correo, contrasena)
    }
    TextButton(
        onClick = {
            intento = true
            if (errorCorreo == null) alRecuperar(correo)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text("Olvidé mi contraseña", style = MaterialTheme.typography.titleSmall) }
}

/** Las tres opciones que pidió el equipo; las dos que borran datos piden una segunda confirmación. */
@Composable
internal fun DialogoConflicto(
    resumen: ResumenSync,
    alElegir: (EstrategiaSync) -> Unit,
    alCancelar: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var elegida by rememberSaveable { mutableStateOf(EstrategiaSync.COMBINAR.ordinal) }
    var confirmando by rememberSaveable { mutableStateOf(false) }
    val estrategia = EstrategiaSync.entries[elegida]

    if (confirmando) {
        AlertDialog(
            onDismissRequest = { confirmando = false },
            icon = { Icon(Icons.Filled.Info, contentDescription = null, tint = c.error, modifier = Modifier.size(32.dp)) },
            title = { Text("¿Seguro?", textAlign = TextAlign.Center) },
            text = { Text(textoDeConfirmacion(estrategia, resumen)) },
            confirmButton = {
                Button(
                    onClick = { confirmando = false; alElegir(estrategia) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = c.onError),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Sí, continuar") }
            },
            dismissButton = { TextButton(onClick = { confirmando = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Volver") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = {},
        icon = { Icon(Icons.Filled.CloudSync, contentDescription = null, tint = c.primary, modifier = Modifier.size(32.dp)) },
        title = { Text("Ya tienes datos en los dos lados", textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("En este teléfono hay ${resumen.enLocal} ${mascotas(resumen.enLocal)} y en tu cuenta hay ${resumen.enNube}. ¿Qué quieres hacer?")
                EstrategiaSync.entries.forEach { opcion ->
                    val marcada = elegida == opcion.ordinal
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (marcada) c.primaryContainer else c.surfaceContainerLowest,
                        contentColor = if (marcada) c.onPrimaryContainer else c.onSurface,
                        border = BorderStroke(if (marcada) 2.dp else 1.dp, if (marcada) c.primary else c.outline),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .selectable(selected = marcada, role = Role.RadioButton, onClick = { elegida = opcion.ordinal }),
                    ) {
                        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = marcada, onClick = null, modifier = Modifier.padding(12.dp))
                            Column(Modifier.padding(end = 12.dp)) {
                                Text(opcion.titulo, style = MaterialTheme.typography.titleSmall)
                                if (marcada && opcion == EstrategiaSync.COMBINAR) {
                                    Text("No se borra nada: se juntan las mascotas de los dos lados.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (estrategia.borraDatos) confirmando = true else alElegir(estrategia) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Continuar") }
        },
        dismissButton = { TextButton(onClick = alCancelar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } },
    )
}

private fun mascotas(n: Int) = if (n == 1) "mascota" else "mascotas"

private fun textoDeConfirmacion(estrategia: EstrategiaSync, r: ResumenSync): String = when (estrategia) {
    EstrategiaSync.REEMPLAZAR_LOCAL_CON_NUBE ->
        "Se borrarán ${r.enLocal} ${mascotas(r.enLocal)} de este teléfono y se conservarán ${r.enNube} ${mascotas(r.enNube)} de tu cuenta. No se puede deshacer."
    EstrategiaSync.REEMPLAZAR_NUBE_CON_LOCAL ->
        "Se borrarán ${r.enNube} ${mascotas(r.enNube)} de tu cuenta y se conservarán ${r.enLocal} ${mascotas(r.enLocal)} de este teléfono. No se puede deshacer."
    EstrategiaSync.COMBINAR -> ""
}

/** Estado de la sección de avisos de vacunas (HU-08, HU-11, HU-13). */
