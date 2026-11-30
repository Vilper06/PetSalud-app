package com.petsalud.app.domain

import java.util.Locale

// Cada campo solo admite los caracteres que le corresponden (sin @, !, emojis, etc. donde no van).
// La pantalla filtra cada entrada con `Entrada.filtrar(TipoCampo.X, texto)`.

enum class TipoCampo {
    NOMBRE_MASCOTA,   // letras (con acentos y ñ), espacios, apóstrofo y guion
    RAZA,             // letras, espacios, guion
    NOTAS,            // texto libre: letras, números, espacios, signos de puntuación comunes; sin emojis ni controles
    MICROCHIP,        // A–Z y 0–9 (se pasa a mayúsculas)
    PESO,             // dígitos y un separador decimal (. o ,)
    LOTE,             // A–Z, 0–9, guion y diagonal (mayúsculas)
    LUGAR,            // letras, números, espacios, . , # - ' (clínica, profesional, dirección)
    NOMBRE_PERSONA,   // letras, espacios, apóstrofo, guion y punto
    TELEFONO,         // dígitos, espacios y un "+" inicial
    CORREO,           // caracteres válidos de correo (sin espacios)
    BUSQUEDA,         // letras, números, espacios, . , # -
}

/** Tipo de teclado sugerido (la UI lo traduce a KeyboardOptions). */
enum class Teclado { TEXTO, NOMBRE, NUMERO, DECIMAL, TELEFONO, CORREO, MAYUSCULAS }

/**
 * Reglas de entrada de texto. Cada tipo define qué caracteres acepta, si pasa a mayúsculas y su largo máximo.
 * Ningún tipo acepta emojis ni caracteres de control.
 */
object Entrada {
    private const val LETRAS_ASCII = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val DIGITOS = "0123456789"
    private const val PUNTUACION_NOTAS = ".,;:¿?¡!()-'\"/%&°+"
    private const val CARACTERES_CORREO = "$LETRAS_ASCII$DIGITOS._%+-@"

    private val mayusculas = setOf(TipoCampo.MICROCHIP, TipoCampo.LOTE)

    /** Quita los caracteres no admitidos, pasa a mayúsculas si corresponde y respeta el largo máximo. */
    fun filtrar(tipo: TipoCampo, texto: String): String {
        var salida = when (tipo) {
            TipoCampo.PESO -> filtrarPeso(texto)
            TipoCampo.TELEFONO -> filtrarTelefono(texto)
            TipoCampo.CORREO -> filtrarCorreo(texto)
            else -> texto.filter { permitido(tipo, it) }
        }
        if (tipo in mayusculas) salida = salida.uppercase(Locale.ROOT)
        maximo(tipo)?.let { if (salida.length > it) salida = salida.take(it) }
        return salida
    }

    /** Tipo de teclado sugerido para el campo. */
    fun teclado(tipo: TipoCampo): Teclado = when (tipo) {
        TipoCampo.NOMBRE_MASCOTA, TipoCampo.RAZA, TipoCampo.NOMBRE_PERSONA -> Teclado.NOMBRE
        TipoCampo.NOTAS, TipoCampo.LUGAR, TipoCampo.BUSQUEDA -> Teclado.TEXTO
        TipoCampo.MICROCHIP, TipoCampo.LOTE -> Teclado.MAYUSCULAS
        TipoCampo.PESO -> Teclado.DECIMAL
        TipoCampo.TELEFONO -> Teclado.TELEFONO
        TipoCampo.CORREO -> Teclado.CORREO
    }

    /** Largo máximo del campo, o null si no tiene. Coherente con los límites del dominio. */
    fun maximo(tipo: TipoCampo): Int? = when (tipo) {
        TipoCampo.NOMBRE_MASCOTA -> 40
        TipoCampo.RAZA -> RAZA_MAX
        TipoCampo.NOTAS -> NOTAS_MAX
        TipoCampo.MICROCHIP -> MICROCHIP_MAX
        TipoCampo.PESO -> 6
        TipoCampo.LOTE -> 20
        TipoCampo.LUGAR -> 80
        TipoCampo.NOMBRE_PERSONA -> 60
        TipoCampo.TELEFONO -> 16
        TipoCampo.CORREO -> 254
        TipoCampo.BUSQUEDA -> 60
    }

    /**
     * Mensaje en español si [texto] no cumple las reglas del campo, o null si es válido. No recorta: el texto se valida
     * tal cual (los espacios de los extremos no cuentan; quien llama puede pasarle `trim()`).
     */
    fun error(tipo: TipoCampo, texto: String): String? {
        val limpio = texto.trim()
        if (limpio.isEmpty()) return null
        maximo(tipo)?.let { if (limpio.length > it) return "Hasta ${it} caracteres" }
        val invalido = when (tipo) {
            TipoCampo.PESO -> limpio.count { it == '.' || it == ',' } > 1 || limpio.any { !(it.isDigit() || it == '.' || it == ',') }
            TipoCampo.TELEFONO -> (limpio.startsWith("+").not() && limpio.contains('+')) || limpio.drop(1).contains('+') ||
                limpio.any { !(it.isDigit() || it == ' ' || it == '+') }
            TipoCampo.CORREO -> !correoValido(limpio)
            else -> limpio.any { !permitido(tipo, it) }
        }
        if (!invalido) return null
        return mensajeError(tipo)
    }

    private fun mensajeError(tipo: TipoCampo): String = when (tipo) {
        TipoCampo.NOMBRE_MASCOTA -> "El nombre solo puede tener letras, espacios, apóstrofo y guion"
        TipoCampo.RAZA -> "La raza solo puede tener letras, espacios y guion"
        TipoCampo.NOTAS -> "Las notas no pueden tener emojis ni caracteres especiales"
        TipoCampo.MICROCHIP -> "El microchip solo lleva letras y números, sin espacios ni guiones"
        TipoCampo.PESO -> "El peso solo lleva números y un punto o una coma decimal"
        TipoCampo.LOTE -> "El lote solo lleva letras, números, guion y diagonal"
        TipoCampo.LUGAR -> "Solo se permiten letras, números, espacios y . , # - '"
        TipoCampo.NOMBRE_PERSONA -> "El nombre solo puede tener letras, espacios, apóstrofo, guion y punto"
        TipoCampo.TELEFONO -> "El teléfono solo lleva números, espacios y un + al inicio"
        TipoCampo.CORREO -> "Escribe un correo válido, sin espacios"
        TipoCampo.BUSQUEDA -> "La búsqueda solo admite letras, números, espacios y . , # -"
    }

    /** Si un carácter es válido para el tipo (para los tipos que filtran carácter por carácter). */
    private fun permitido(tipo: TipoCampo, c: Char): Boolean {
        if (c.isISOControl()) return false
        return when (tipo) {
            TipoCampo.NOMBRE_MASCOTA -> c.isLetter() || c == ' ' || c == '\'' || c == '’' || c == '-'
            TipoCampo.RAZA -> c.isLetter() || c == ' ' || c == '-'
            TipoCampo.NOTAS -> c.isLetterOrDigit() || c == ' ' || PUNTUACION_NOTAS.indexOf(c) >= 0
            TipoCampo.MICROCHIP -> c in LETRAS_ASCII || c in DIGITOS
            TipoCampo.LOTE -> c in LETRAS_ASCII || c in DIGITOS || c == '-' || c == '/'
            TipoCampo.LUGAR -> c.isLetterOrDigit() || c == ' ' || c in ".,#-'’"
            TipoCampo.NOMBRE_PERSONA -> c.isLetter() || c == ' ' || c in "'’-."
            TipoCampo.BUSQUEDA -> c.isLetterOrDigit() || c == ' ' || c in ".,#-"
            // PESO, TELEFONO y CORREO se filtran con reglas de posición (ver filtrar).
            TipoCampo.PESO -> c.isDigit() || c == '.' || c == ','
            TipoCampo.TELEFONO -> c.isDigit() || c == ' ' || c == '+'
            TipoCampo.CORREO -> c in CARACTERES_CORREO
        }
    }

    private fun filtrarPeso(texto: String): String {
        var separador = false
        val sb = StringBuilder()
        for (c in texto) {
            when {
                c.isDigit() && c.code < 128 -> sb.append(c)
                (c == '.' || c == ',') && !separador -> {
                    separador = true
                    sb.append(c)
                }
            }
        }
        return sb.toString()
    }

    private fun filtrarTelefono(texto: String): String {
        val sb = StringBuilder()
        for ((i, c) in texto.withIndex()) {
            when {
                c.isDigit() && c.code < 128 -> sb.append(c)
                c == ' ' -> sb.append(c)
                c == '+' && i == 0 -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun filtrarCorreo(texto: String): String {
        val sb = StringBuilder()
        var arroba = false
        for (c in texto) {
            if (c == ' ' || c.isWhitespace()) continue
            if (c == '@') {
                if (arroba) continue
                arroba = true
            }
            if (c in CARACTERES_CORREO) sb.append(c)
        }
        return sb.toString()
    }

    /** Correo sencillo: una sola @, parte local y dominio no vacíos, y un punto en el dominio que no esté al borde. */
    private fun correoValido(c: String): Boolean {
        if (c.count { it == '@' } != 1) return false
        val (local, dominio) = c.split('@')
        if (local.isEmpty() || dominio.isEmpty()) return false
        return dominio.contains('.') && !dominio.startsWith('.') && !dominio.endsWith('.') && !dominio.contains("..")
    }
}
