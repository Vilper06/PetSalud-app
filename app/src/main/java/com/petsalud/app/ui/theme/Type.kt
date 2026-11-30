package com.petsalud.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.petsalud.app.R

// Dos familias de licencia libre (SIL OFL), incluidas en la app (sin red):
//  - Fredoka: redondeada y juguetona, para títulos y números grandes (la voz de la marca).
//  - Figtree: geométrica y muy legible, para el texto corrido y las etiquetas.
// Son fuentes variables: el grosor se pide con variationSettings.
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, peso: Int) =
    Font(res, FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso)))

val Fredoka = FontFamily(
    variable(R.font.fredoka, 400), variable(R.font.fredoka, 500),
    variable(R.font.fredoka, 600), variable(R.font.fredoka, 700),
)
val Figtree = FontFamily(
    variable(R.font.figtree, 400), variable(R.font.figtree, 500),
    variable(R.font.figtree, 600), variable(R.font.figtree, 700), variable(R.font.figtree, 800),
)

private fun titulo(tam: Int, alto: Int, peso: Int = 600, rastro: Double = 0.0) = TextStyle(
    fontFamily = Fredoka, fontWeight = FontWeight(peso), fontSize = tam.sp, lineHeight = alto.sp, letterSpacing = rastro.sp,
)

private fun cuerpo(tam: Int, alto: Int, peso: Int = 400, rastro: Double = 0.0) = TextStyle(
    fontFamily = Figtree, fontWeight = FontWeight(peso), fontSize = tam.sp, lineHeight = alto.sp, letterSpacing = rastro.sp,
)

val Tipografia = Typography(
    displayLarge = titulo(57, 62, 600, -0.5),
    displayMedium = titulo(45, 50, 600, -0.25),
    displaySmall = titulo(30, 36, 700),
    headlineLarge = titulo(32, 38, 600),
    headlineMedium = titulo(28, 34, 600),
    headlineSmall = titulo(24, 30, 600),
    titleLarge = titulo(22, 28, 600),
    titleMedium = cuerpo(18, 24, 700),
    titleSmall = cuerpo(16, 22, 700, 0.1),
    bodyLarge = cuerpo(16, 24, 400, 0.15),
    bodyMedium = cuerpo(16, 22, 400, 0.1),
    bodySmall = cuerpo(14, 20, 400, 0.2),
    labelLarge = cuerpo(16, 20, 700, 0.1),
    labelMedium = cuerpo(14, 18, 600, 0.2),
    labelSmall = cuerpo(14, 18, 600, 0.2),
)
