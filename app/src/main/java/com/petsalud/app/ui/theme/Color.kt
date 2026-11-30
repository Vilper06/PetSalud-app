package com.petsalud.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Esquema "Azul Pétalo": paleta de los mockups aprobados (azul #335ACF, naranja #FE854F, verde #7ED957,
// lila #A9B7E0, gris azulado #C8D1D9) con neutros fríos. Todos los pares texto/fondo se midieron
// (WCAG 2.x). Reglas fijas:
//  - blanco solo sobre el azul #335ACF; sobre naranja y verde el texto es tinta oscura;
//  - el naranja y el verde claros jamás son texto: para texto/ícono se usan textoNaranja / textoVerde.

val EsquemaClaro = lightColorScheme(
    primary = Color(0xFF335ACF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA9B7E0),
    onPrimaryContainer = Color(0xFF0F1E52),
    secondary = Color(0xFFFE854F),
    onSecondary = Color(0xFF261000),
    secondaryContainer = Color(0xFFFFD9C4),
    onSecondaryContainer = Color(0xFF5C2300),
    tertiary = Color(0xFF7ED957),
    onTertiary = Color(0xFF0B2A00),
    tertiaryContainer = Color(0xFFD5F5C3),
    onTertiaryContainer = Color(0xFF163A0B),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF191C24),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF191C24),
    surfaceVariant = Color(0xFFE1E5F2),
    onSurfaceVariant = Color(0xFF434654),
    outline = Color(0xFF5C6475),
    outlineVariant = Color(0xFFC8D1D9),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2E313B),
    inverseOnSurface = Color(0xFFEFF0FA),
    inversePrimary = Color(0xFFB6C4FF),
    surfaceDim = Color(0xFFD9DBE5),
    surfaceBright = Color(0xFFF8F9FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F4FC),
    surfaceContainer = Color(0xFFECEFF9),
    surfaceContainerHigh = Color(0xFFE4E8F3),
    surfaceContainerHighest = Color(0xFFDDE1EE),
)

val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFFB6C4FF),
    onPrimary = Color(0xFF00257A),
    primaryContainer = Color(0xFF2B3F7E),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFFFE854F),
    onSecondary = Color(0xFF261000),
    secondaryContainer = Color(0xFF8A3A0B),
    onSecondaryContainer = Color(0xFFFFDBCB),
    tertiary = Color(0xFF7ED957),
    onTertiary = Color(0xFF0B2A00),
    tertiaryContainer = Color(0xFF275E0E),
    onTertiaryContainer = Color(0xFFC2F5A0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF10131A),
    onBackground = Color(0xFFE1E2EC),
    surface = Color(0xFF10131A),
    onSurface = Color(0xFFE1E2EC),
    surfaceVariant = Color(0xFF434654),
    onSurfaceVariant = Color(0xFFC4C6D4),
    outline = Color(0xFF8E91A0),
    outlineVariant = Color(0xFF434654),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE1E2EC),
    inverseOnSurface = Color(0xFF2E313B),
    inversePrimary = Color(0xFF335ACF),
    surfaceDim = Color(0xFF10131A),
    surfaceBright = Color(0xFF363A44),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF161922),
    surfaceContainer = Color(0xFF1A1D26),
    surfaceContainerHigh = Color(0xFF242732),
    surfaceContainerHighest = Color(0xFF2F323D),
)

/** Azul de marca #335ACF con texto blanco (5.99:1) en claro Y oscuro: tarjetas hero (Mis mascotas, Próxima vacuna). En oscuro
 *  el rol `primary` pasa a lila (#B6C4FF) para texto/enlaces; las tarjetas de marca conservan el azul del mockup (3.10:1 contra el fondo #10131A). */
val ColorScheme.azulMarca: Color get() = Color(0xFF335ACF)
val ColorScheme.sobreAzulMarca: Color get() = Color(0xFFFFFFFF)

/** Azul medio de los mockups (#7893E2): orejitas de las caritas y otros detalles decorativos (no lleva texto). */
val AzulChip = Color(0xFF7893E2)

private val EsClaro: ColorScheme.() -> Boolean = { background.luminance() > 0.5f }

/** Naranja apto para texto e íconos sobre las superficies de la app (6.1:1 en claro, 9.9:1 en oscuro). */
val ColorScheme.textoNaranja: Color get() = if (EsClaro()) Color(0xFFA33F00) else Color(0xFFFFB595)

/** Verde apto para texto e íconos sobre las superficies de la app (6.4:1 en claro, 10.6:1 en oscuro). */
val ColorScheme.textoVerde: Color get() = if (EsClaro()) Color(0xFF1D6A12) else Color(0xFF7ED957)
