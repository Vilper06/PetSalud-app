package com.petsalud.app.ui.componentes

import androidx.compose.ui.draw.scale
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.petsalud.app.domain.Especie
import com.petsalud.app.ui.theme.LocalReducirMovimiento

// Ilustraciones dibujadas con Canvas (sin imágenes ni red). Todo el color viene de los roles del tema.

/** Carita de perro o gato en un cuadro cuadrado. */
@Composable
fun CaraMascota(
    especie: Especie,
    modifier: Modifier = Modifier,
    cabeza: Color,
    orejas: Color,
    detalle: Color,
    hocico: Color,
) {
    Canvas(modifier) {
        val s = size.minDimension
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        if (especie == Especie.PERRO) {
            // Orejas caídas, detrás de la cabeza.
            rotate(18f, p(0.2f, 0.5f)) {
                drawRoundRect(orejas, p(0.1f, 0.3f), Size(0.2f * s, 0.4f * s), CornerRadius(0.1f * s))
            }
            rotate(-18f, p(0.8f, 0.5f)) {
                drawRoundRect(orejas, p(0.7f, 0.3f), Size(0.2f * s, 0.4f * s), CornerRadius(0.1f * s))
            }
            drawOval(cabeza, p(0.2f, 0.22f), Size(0.6f * s, 0.62f * s))
            drawOval(hocico, p(0.34f, 0.5f), Size(0.32f * s, 0.26f * s))
            drawOval(detalle, p(0.435f, 0.5f), Size(0.13f * s, 0.09f * s))
            drawCircle(detalle, 0.04f * s, p(0.38f, 0.42f))
            drawCircle(detalle, 0.04f * s, p(0.62f, 0.42f))
            // Boca
            val boca = Path().apply {
                moveTo(0.5f * s, 0.59f * s); lineTo(0.5f * s, 0.64f * s)
                quadraticTo(0.46f * s, 0.69f * s, 0.42f * s, 0.66f * s)
                moveTo(0.5f * s, 0.64f * s)
                quadraticTo(0.54f * s, 0.69f * s, 0.58f * s, 0.66f * s)
            }
            drawPath(boca, detalle, style = Stroke(0.02f * s, cap = StrokeCap.Round))
        } else {
            fun oreja(izq: Boolean) {
                fun x(v: Float) = (if (izq) v else 1f - v) * s
                val ext = Path().apply {
                    moveTo(x(0.2f), 0.5f * s); lineTo(x(0.22f), 0.12f * s); lineTo(x(0.48f), 0.3f * s); close()
                }
                drawPath(ext, cabeza)
                val int = Path().apply {
                    moveTo(x(0.27f), 0.4f * s); lineTo(x(0.285f), 0.24f * s); lineTo(x(0.4f), 0.32f * s); close()
                }
                drawPath(int, orejas)
            }
            oreja(true); oreja(false)
            drawOval(cabeza, p(0.16f, 0.28f), Size(0.68f * s, 0.56f * s))
            drawOval(hocico, p(0.36f, 0.55f), Size(0.28f * s, 0.2f * s))
            drawOval(detalle, p(0.37f, 0.4f), Size(0.07f * s, 0.11f * s))
            drawOval(detalle, p(0.56f, 0.4f), Size(0.07f * s, 0.11f * s))
            val nariz = Path().apply {
                moveTo(0.46f * s, 0.54f * s); lineTo(0.54f * s, 0.54f * s); lineTo(0.5f * s, 0.585f * s); close()
            }
            drawPath(nariz, orejas)
            val trazo = Stroke(0.016f * s, cap = StrokeCap.Round)
            val bigotes = Path().apply {
                moveTo(0.34f * s, 0.6f * s); lineTo(0.14f * s, 0.57f * s)
                moveTo(0.34f * s, 0.64f * s); lineTo(0.14f * s, 0.66f * s)
                moveTo(0.66f * s, 0.6f * s); lineTo(0.86f * s, 0.57f * s)
                moveTo(0.66f * s, 0.64f * s); lineTo(0.86f * s, 0.66f * s)
            }
            drawPath(bigotes, detalle, style = trazo)
        }
    }
}

/** Insignia de marca: la huella dentro de una galleta de 12 puntas. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LogoPetSalud(tamano: Dp, modifier: Modifier = Modifier) {
    val forma = MaterialShapes.Cookie12Sided.toShape()
    Box(
        modifier.size(tamano).clip(forma).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Pets, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(tamano * 0.52f))
    }
}

/** Ilustración del estado vacío: huella grande rodeada de formas que giran despacio. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IlustracionVacia(modifier: Modifier = Modifier, tamano: Dp = 200.dp) {
    val reducir = LocalReducirMovimiento.current
    // Una sola entrada suave: sin giros continuos que gasten batería ni distraigan.
    var visible by remember { mutableStateOf(reducir) }
    LaunchedEffect(Unit) { visible = true }
    val entrada by animateFloatAsState(if (visible) 1f else 0.85f, tween(if (reducir) 0 else 300), label = "entrada")
    val grande = MaterialShapes.Cookie9Sided.toShape()
    val sol = MaterialShapes.Sunny.toShape()
    val flor = MaterialShapes.Flower.toShape()
    val c = MaterialTheme.colorScheme
    Box(modifier.size(tamano).scale(entrada), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(grande).background(c.primaryContainer))
        Icon(Icons.Filled.Pets, contentDescription = null, tint = c.primary, modifier = Modifier.size(tamano * 0.42f))
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 6.dp).size(tamano * 0.26f)
                .clip(sol).background(c.secondary),
        )
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = 2.dp, y = (-2).dp).size(tamano * 0.24f)
                .clip(flor).background(c.tertiary),
        )
    }
}
