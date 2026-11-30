package com.petsalud.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Escala de formas única: 8 / 12 / 20 / 28 / 36 dp. Botones, chips y selectores son píldora (CircleShape).
 * Campos de texto 12 dp; tarjetas 20 dp; tarjetas grandes, hojas y diálogos 28 dp.
 */
val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Forma de las tarjetas comunes (listas, estados, avisos). */
val FormaTarjeta = RoundedCornerShape(20.dp)

/** Forma de las tarjetas grandes (mosaicos, mapa, bloques de lista). */
val FormaTarjetaGrande = RoundedCornerShape(28.dp)

/**
 * "Pétalo": esquinas opuestas grandes y las otras pequeñas. Es el gesto de marca y se usa SOLO en las tres
 * tarjetas hero: "Mis mascotas" de Inicio, la cabecera del perfil y "Próxima vacuna".
 */
val Petalo = RoundedCornerShape(topStart = 44.dp, topEnd = 14.dp, bottomEnd = 44.dp, bottomStart = 14.dp)
