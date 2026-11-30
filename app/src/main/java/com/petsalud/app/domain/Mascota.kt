package com.petsalud.app.domain

import java.time.LocalDate
import java.time.Period

// Lógica pura (sin Android): se prueba en la JVM y no depende de pantallas ni de la base de datos.

enum class Especie(val etiqueta: String) { PERRO("Perro"), GATO("Gato") }

enum class Sexo(val etiqueta: String) { HEMBRA("Hembra"), MACHO("Macho") }

/** Una mascota ya registrada. Room la guardará con estos mismos campos (HU-01). */
data class Mascota(
    /** UUID: sirve igual en el teléfono y en la nube, así dos dispositivos nunca repiten un id. */
    override val id: String,
    val nombre: String,
    val especie: Especie,
    val sexo: Sexo,
    val nacimiento: LocalDate,
    /** Verdadero cuando el dueño no conoce la fecha exacta (HU-01: "edad estimada"). */
    val nacimientoAproximado: Boolean,
    val pesoKg: Double? = null,
    val fotoUri: String? = null,
    /** Opcional (HU-01). Null si el dueño no la escribió. */
    val raza: String? = null,
    /** Opcional (HU-01): alergias, carácter, indicaciones, etc. */
    val notas: String? = null,
    /** Opcional: número de microchip, solo dígitos/letras, hasta 23 caracteres. */
    val microchip: String? = null,
    /** Opcional: null = no se sabe. */
    val esterilizada: Boolean? = null,
    /** HU-08: recordatorios activos para esta mascota. */
    val recordatorios: Boolean = true,
    /** Milisegundos de la última modificación; decide quién gana al sincronizar. */
    override val actualizadoEn: Long = 0,
    /** Lápida de borrado (ver [Sincronizable.eliminada]); la app nunca muestra una mascota eliminada. */
    override val eliminada: Boolean = false,
) : Sincronizable

/** Lo que el formulario de registro tiene capturado; todavía puede estar incompleto. */
data class DatosMascota(
    val nombre: String = "",
    val especie: Especie? = null,
    val sexo: Sexo? = null,
    val nacimiento: LocalDate? = null,
    val pesoTexto: String = "",
    val raza: String = "",
    val notas: String = "",
    val microchip: String = "",
    val esterilizada: Boolean? = null,
)

data class ErroresMascota(
    val nombre: String? = null,
    val especie: String? = null,
    val sexo: String? = null,
    val nacimiento: String? = null,
    val peso: String? = null,
    val raza: String? = null,
    val notas: String? = null,
    val microchip: String? = null,
) {
    val hayErrores: Boolean
        get() = listOf(nombre, especie, sexo, nacimiento, peso, raza, notas, microchip).any { it != null }
}

const val PESO_MAXIMO_KG = 100.0
const val RAZA_MAX = 40
const val NOTAS_MAX = 300
const val MICROCHIP_MAX = 23

/**
 * Convierte "8", "8.5" o "8,5" a kilogramos con 2 decimales como máximo.
 * Devuelve null si el texto está vacío o no es un número positivo.
 */
fun parsearPeso(texto: String): Double? {
    val limpio = texto.trim().replace(',', '.')
    if (limpio.isEmpty()) return null
    val valor = limpio.toDoubleOrNull() ?: return null
    if (!valor.isFinite() || valor <= 0.0) return null
    return Math.round(valor * 100) / 100.0
}

/** Reglas de HU-01: nombre, especie, sexo y fecha de nacimiento son obligatorios; peso, raza y notas son opcionales. */
fun validarMascota(datos: DatosMascota, hoy: LocalDate): ErroresMascota = ErroresMascota(
    // El texto también debe cumplir las reglas de su campo (Entrada): sin @, !, emojis ni dígitos en el nombre.
    nombre = when {
        datos.nombre.isBlank() -> "Escribe el nombre de tu mascota"
        else -> Entrada.error(TipoCampo.NOMBRE_MASCOTA, datos.nombre)
    },
    especie = if (datos.especie == null) "Elige perro o gato" else null,
    sexo = if (datos.sexo == null) "Elige hembra o macho" else null,
    nacimiento = when {
        datos.nacimiento == null -> "Elige la fecha de nacimiento"
        datos.nacimiento.isAfter(hoy) -> "La fecha no puede ser futura"
        else -> null
    },
    peso = when {
        datos.pesoTexto.isBlank() -> null
        else -> {
            val peso = parsearPeso(datos.pesoTexto)
            if (peso == null || peso > PESO_MAXIMO_KG) "Escribe un peso válido en kg" else null
        }
    },
    // Raza y notas son opcionales: vacías son válidas. Se mide el texto recortado (sin espacios a los lados).
    raza = when {
        datos.raza.trim().length > RAZA_MAX -> "La raza puede tener hasta $RAZA_MAX caracteres"
        else -> Entrada.error(TipoCampo.RAZA, datos.raza)
    },
    notas = when {
        datos.notas.trim().length > NOTAS_MAX -> "Las notas pueden tener hasta $NOTAS_MAX caracteres"
        else -> Entrada.error(TipoCampo.NOTAS, datos.notas)
    },
    microchip = errorMicrochip(datos.microchip),
)

/**
 * Microchip: opcional. Si se escribe, son solo letras (A-Z) y números (0-9) sin espacios ni guiones,
 * de hasta [MICROCHIP_MAX] caracteres. Devuelve el mensaje en español, o null si es válido.
 */
fun errorMicrochip(texto: String): String? {
    val limpio = texto.trim()
    return when {
        limpio.isEmpty() -> null
        limpio.length > MICROCHIP_MAX -> "El microchip puede tener hasta $MICROCHIP_MAX caracteres"
        !limpio.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } ->
            "El microchip solo lleva letras y números, sin espacios ni guiones"
        else -> null
    }
}

/** Edad para mostrar: "2 años", "5 meses" o "Menos de 1 mes"; con "≈" si la fecha es aproximada. */
fun edadTexto(nacimiento: LocalDate, hoy: LocalDate, aproximada: Boolean = false): String {
    val periodo = Period.between(nacimiento, hoy)
    val base = when {
        periodo.isNegative -> "Aún no nace"
        periodo.years >= 1 -> if (periodo.years == 1) "1 año" else "${periodo.years} años"
        periodo.months >= 1 -> if (periodo.months == 1) "1 mes" else "${periodo.months} meses"
        else -> "Menos de 1 mes"
    }
    return if (aproximada && !periodo.isNegative) "≈ $base" else base
}
