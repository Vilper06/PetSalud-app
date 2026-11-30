package com.petsalud.app.ui.componentes

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.petsalud.app.data.FotosMascota
import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.ResumenEstado
import com.petsalud.app.domain.Teclado
import com.petsalud.app.domain.TipoCampo
import com.petsalud.app.ui.theme.LocalReducirMovimiento
import com.petsalud.app.ui.theme.AzulChip
import com.petsalud.app.ui.theme.FormaTarjetaGrande

// ---------------------------------------------------------------------------------------------
// Movimiento
// ---------------------------------------------------------------------------------------------

/** Al presionar, el elemento se encoge con un resorte y rebota al soltar (si el sistema permite animaciones). */
@Composable
fun Modifier.rebote(origen: MutableInteractionSource, hundido: Float = 0.96f): Modifier {
    val reducir = LocalReducirMovimiento.current
    val presionado by origen.collectIsPressedAsState()
    val escala by animateFloatAsState(
        if (presionado && !reducir) hundido else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "rebote",
    )
    return this.scale(escala)
}

// ---------------------------------------------------------------------------------------------
// Mascotas: foto, formas y colores
// ---------------------------------------------------------------------------------------------

/** Cada mascota recibe una forma de galleta y un trío de colores según su id: así se reconocen de un vistazo. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun formaDeMascota(id: String): Shape {
    val formas = remember {
        listOf(
            MaterialShapes.Cookie9Sided, MaterialShapes.Flower, MaterialShapes.Clover4Leaf, MaterialShapes.Cookie6Sided,
        )
    }
    return formas[Math.floorMod(id.hashCode(), formas.size)].toShape()
}

fun grupoColorDe(id: String): Int = Math.floorMod(id.hashCode() / 7, 3)

/** Colores de una mascota sin foto (carita ilustrada). */
data class PaletaMascota(val fondo: Color, val cabeza: Color, val orejas: Color, val detalle: Color, val hocico: Color)

@Composable
fun paletaDeMascota(grupo: Int): PaletaMascota {
    // La carita es una ilustración, no una superficie de la interfaz: usa colores fijos (iguales en claro y oscuro).
    // Con los roles del tema, en oscuro la cabeza quedaba marrón oscuro con ojos claros y hocico negro (parecía otro animal).
    // Contraste de los rasgos (ojos/nariz) sobre cabeza: >= 7:1 en los tres grupos.
    return when (grupo) {
        0 -> PaletaMascota(Color(0xFF335ACF), Color(0xFFA9B7E0), AzulChip, Color(0xFF0F1E52), Color(0xFFFFFFFF))
        1 -> PaletaMascota(Color(0xFFFE854F), Color(0xFFFFD9C4), Color(0xFFFFB38F), Color(0xFF3B1500), Color(0xFFFFFFFF))
        else -> PaletaMascota(Color(0xFF7ED957), Color(0xFFD5F5C3), Color(0xFFB2E69A), Color(0xFF163A0B), Color(0xFFFFFFFF))
    }
}

/**
 * Foto de la mascota recortada con su forma. Sin foto muestra su carita (perro o gato) o la huella.
 * [insignia] es el botón de la cámara que se apoya en la esquina.
 */
@Composable
fun FotoMascota(
    tamano: Dp,
    modifier: Modifier = Modifier,
    ruta: String? = null,
    especie: Especie? = null,
    id: String = "",
    insignia: ImageVector? = null,
    descripcionInsignia: String? = null,
    alTocarInsignia: () -> Unit = {},
) {
    val forma = formaDeMascota(id)
    val paleta = paletaDeMascota(grupoColorDe(id))
    Box(modifier.size(tamano)) {
        Box(Modifier.size(tamano).clip(forma).background(paleta.fondo), contentAlignment = Alignment.Center) {
            val foto by produceState<ImageBitmap?>(initialValue = null, ruta) { value = ruta?.let { FotosMascota.cargar(it) } }
            val imagen = foto
            if (imagen != null) {
                Image(imagen, contentDescription = "Foto de la mascota", contentScale = ContentScale.Crop, modifier = Modifier.size(tamano))
            } else if (especie != null) {
                CaraMascota(
                    especie, Modifier.size(tamano * 0.78f).clearAndSetSemantics { },
                    paleta.cabeza, paleta.orejas, paleta.detalle, paleta.hocico,
                )
            } else {
                Icon(Icons.Filled.Pets, contentDescription = null, tint = paleta.cabeza, modifier = Modifier.size(tamano / 2))
            }
        }
        if (insignia != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shadowElevation = 3.dp,
                modifier = Modifier.align(Alignment.BottomEnd).size(52.dp),
            ) {
                IconButton(onClick = alTocarInsignia, modifier = Modifier.size(52.dp)) {
                    Icon(insignia, contentDescription = descripcionInsignia, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Botones y campos
// ---------------------------------------------------------------------------------------------

@Composable
fun BotonPrincipal(
    texto: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    compacto: Boolean = false,
    onClick: () -> Unit,
) {
    val origen = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = habilitado,
        interactionSource = origen,
        // Acción principal: naranja con tinta oscura (7.5:1); el blanco sobre naranja no pasa (2.4:1).
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
        contentPadding = if (compacto) androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 6.dp) else PaddingBoton,
        modifier = modifier.fillMaxWidth().heightIn(min = if (compacto) 48.dp else 56.dp),
    ) { ContenidoBoton(texto, icono) }
}

@Composable
fun BotonTonal(
    texto: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    compacto: Boolean = false,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = if (compacto) androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 6.dp) else PaddingBoton,
        modifier = modifier.fillMaxWidth().heightIn(min = if (compacto) 48.dp else 56.dp),
    ) { ContenidoBoton(texto, icono) }
}

private val PaddingBoton = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 12.dp)

/** Traduce el contrato puro [Teclado] al teclado de Compose. */
fun tipoTecladoDe(tipo: TipoCampo): KeyboardType = when (Entrada.teclado(tipo)) {
    Teclado.NUMERO -> KeyboardType.Number
    Teclado.DECIMAL -> KeyboardType.Decimal
    Teclado.TELEFONO -> KeyboardType.Phone
    Teclado.CORREO -> KeyboardType.Email
    Teclado.TEXTO, Teclado.NOMBRE, Teclado.MAYUSCULAS -> KeyboardType.Text
}

/** Opciones de teclado de un campo: tipo, mayúsculas y acción, según [Entrada.teclado]. */
fun opcionesDeEntrada(
    tipo: TipoCampo,
    imeAction: ImeAction = ImeAction.Done,
    forzarTeclado: KeyboardType? = null,
): KeyboardOptions {
    val teclado = Entrada.teclado(tipo)
    return KeyboardOptions(
        keyboardType = forzarTeclado ?: tipoTecladoDe(tipo),
        imeAction = imeAction,
        autoCorrectEnabled = teclado == Teclado.TEXTO,
        capitalization = when (teclado) {
            Teclado.MAYUSCULAS -> KeyboardCapitalization.Characters
            Teclado.NOMBRE -> KeyboardCapitalization.Words
            else -> KeyboardCapitalization.None
        },
    )
}

@Composable
private fun ContenidoBoton(texto: String, icono: ImageVector?) {
    if (icono != null) {
        Icon(icono, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
    }
    // Rol M3 de etiqueta de botón: labelLarge (Figtree 16 sp negrita).
    Text(texto, style = MaterialTheme.typography.labelLarge)
}

/** Campo de texto de formulario: esquinas grandes, fondo casi blanco, borde con contraste y el error debajo. */
@Composable
fun CampoTexto(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    tipoTeclado: KeyboardType = KeyboardType.Text,
    sufijo: String? = null,
    iconoInicial: ImageVector? = null,
    imeAction: ImeAction = ImeAction.Default,
    /** Líneas visibles cuando el campo es de varias líneas (3 a 6 para Notas). */
    minLineas: Int = 1,
    maxLineas: Int = 1,
    /** Texto secundario a la derecha, p. ej. el contador "12/300". */
    contador: String? = null,
    /** Si se indica, el campo filtra con las reglas de [Entrada] y usa su teclado. */
    tipo: TipoCampo? = null,
) {
    OutlinedTextField(
        value = valor,
        // Entrada estricta: el campo solo llama al código de la pantalla con caracteres permitidos.
        onValueChange = { alCambiar(if (tipo != null) Entrada.filtrar(tipo, it) else it) },
        label = { Text(etiqueta) },
        singleLine = maxLineas == 1,
        minLines = minLineas,
        maxLines = maxLineas,
        isError = error != null,
        supportingText = if (error != null || contador != null) {
            {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (error != null) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(error, modifier = Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (contador != null) {
                        Text(contador, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else null,
        suffix = sufijo?.let { { Text(it) } },
        leadingIcon = iconoInicial?.let { { Icon(it, contentDescription = null) } },
        keyboardOptions = if (tipo == null) {
            KeyboardOptions(keyboardType = tipoTeclado, imeAction = imeAction)
        } else {
            opcionesDeEntrada(
                tipo,
                imeAction,
                // Los formularios que piden explícitamente otro teclado (número, decimal, contraseña) mandan.
                tipoTeclado.takeIf { it != KeyboardType.Text },
            )
        },
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Título de sección del formulario ("Datos de tu mascota"). */
@Composable
fun TituloSeccion(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}


/** Mosaico de elección de especie: carita grande, nombre y una palomita cuando está elegido. */
@Composable
fun MosaicoEspecie(
    especie: Especie,
    seleccionada: Boolean,
    alElegir: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val forma = FormaTarjetaGrande
    val origen = remember { MutableInteractionSource() }
    Surface(
        shape = forma,
        color = if (seleccionada) c.primaryContainer else c.surfaceContainerLowest,
        contentColor = if (seleccionada) c.onPrimaryContainer else c.onSurface,
        border = BorderStroke(if (seleccionada) 3.dp else 1.5.dp, if (seleccionada) c.primary else c.outline),
        modifier = modifier
            .rebote(origen)
            .heightIn(min = 120.dp)
            .selectable(selected = seleccionada, interactionSource = origen, indication = null, role = Role.RadioButton, onClick = alElegir),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val p = paletaDeMascota(if (especie == Especie.PERRO) 0 else 1)
            Box(Modifier.size(64.dp).clip(CircleShape).background(p.fondo), contentAlignment = Alignment.Center) {
                CaraMascota(especie, Modifier.size(54.dp).clearAndSetSemantics { }, p.cabeza, p.orejas, p.detalle, p.hocico)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (seleccionada) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(especie.etiqueta, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Estado de la cartilla (perfil y cartilla): siempre ícono + texto, nunca solo color
// ---------------------------------------------------------------------------------------------

data class VistaEstado(val icono: ImageVector, val fondo: Color, val contenido: Color, val mensaje: String)

@Composable
fun vistaDeEstado(resumen: ResumenEstado): VistaEstado {
    val c = MaterialTheme.colorScheme
    return when (resumen) {
        ResumenEstado.AL_DIA -> VistaEstado(Icons.Filled.CheckCircle, c.tertiaryContainer, c.onTertiaryContainer, "Todo en orden por ahora.")
        ResumenEstado.PROXIMA -> VistaEstado(Icons.Filled.Schedule, c.primaryContainer, c.onPrimaryContainer, "Pronto toca una vacuna.")
        ResumenEstado.PENDIENTE -> VistaEstado(Icons.Filled.NotificationsActive, c.secondaryContainer, c.onSecondaryContainer, "Conviene vacunar pronto.")
        ResumenEstado.REQUIERE_REVISION -> VistaEstado(Icons.Filled.MedicalServices, c.surfaceContainerHighest, c.onSurface, "Mejor consúltalo con tu veterinario.")
    }
}


