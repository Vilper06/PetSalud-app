package com.petsalud.app.ui.carnet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.MotorVacunas
import com.petsalud.app.domain.edadTexto
import com.petsalud.app.domain.filasAplicadasCarnet
import com.petsalud.app.domain.filasPendientesCarnet
import java.time.LocalDate
import java.util.Locale

// Carnet en hoja Carta: 612 x 792 pt, márgenes de 36 pt.
// Si las filas no caben, se agregan páginas ("Página i de n"); nunca se recortan.
// El mismo diseño sirve para el PDF (todas las páginas) y para la imagen PNG (la primera página, escalada).

internal const val CARTA_ANCHO = 612f
internal const val CARTA_ALTO = 792f
/** Ancho de la imagen PNG (px). El alto sale de mantener la proporción de la hoja. */
internal const val IMAGEN_ANCHO_PX = 1080

private const val MARGEN = 36f
private const val ANCHO_UTIL = CARTA_ANCHO - 2 * MARGEN
/** Hasta aquí se escribe contenido; el resto de la hoja es para el pie de página. */
private const val LIMITE_CONTENIDO = CARTA_ALTO - 60f
private const val QR_LADO = 130f
private const val TINTA_SOBRE_NARANJA = 0xFF261000.toInt()

private const val AZUL = 0xFF335ACF.toInt()
private const val AZUL_SUAVE = 0xFFB6C8FF.toInt()
private const val NARANJA_ACENTO = 0xFFFE854F.toInt()
private const val TEXTO = 0xFF1A1C22.toInt()
private const val GRIS = 0xFF5B5F6B.toInt()
private const val GRIS_CLARO = 0xFFC4C7D0.toInt()
private const val TEXTO_NARANJA = 0xFFA33F00.toInt()

/** Texto exacto del pie (plantilla, sección 2). */
private const val PIE_LEGAL =
    "Documento informativo generado por PetSalud; no sustituye el certificado firmado por el médico veterinario " +
        "ni la constancia de vacunación antirrábica de la Secretaría de Salud. Las fechas de próxima dosis son " +
        "orientativas: confírmalas con tu veterinario."

private const val AVISO_CORTO = "Documento informativo; no sustituye el certificado firmado por el médico veterinario."

private val LOCALE_MX: Locale = Locale.forLanguageTag("es-MX")

/**
 * Diseño del carnet por páginas. Se arma una sola vez: cada página es una lista de órdenes de dibujo.
 * [dibujar] pinta una página sobre un lienzo cualquiera (PDF o bitmap).
 */
internal class DisenoCarnet(
    private val datos: DatosCarnet,
    private val qr: Bitmap,
    /** Texto junto al QR: "Escanea para abrir el carnet en línea" si está publicado, o el resumen si no. */
    private val leyendaQr: String = "Escanea para ver el resumen",
    /** Aviso bajo la leyenda (p. ej. "Sin conexión: el QR contiene el resumen"); null si no hay. */
    private val aviso: String? = null,
) {
    private val paginas = mutableListOf<MutableList<(Canvas) -> Unit>>()
    private var y = MARGEN

    val totalPaginas: Int get() = paginas.size

    init {
        nuevaPagina(primera = true)
        construir()
    }

    fun dibujar(indice: Int, lienzo: Canvas) {
        paginas[indice].forEach { it(lienzo) }
        val numero = indice + 1
        lienzo.drawText(AVISO_CORTO, MARGEN, CARTA_ALTO - 38f, pintura(GRIS, 7.5f))
        lienzo.drawText("PetSalud · ${datos.mascota.nombre}", MARGEN, CARTA_ALTO - 22f, pintura(GRIS, 7.5f))
        lienzo.drawText("Página $numero de $totalPaginas", CARTA_ANCHO - MARGEN, CARTA_ALTO - 22f, pintura(GRIS, 7.5f, alineacion = Paint.Align.RIGHT))
    }

    // --- Construcción ---

    private fun construir() {
        val m = datos.mascota
        // 1. Encabezado pequeño con la marca; el nombre en grande con su galleta.
        texto(MARGEN, MARGEN + 12f, "PETSALUD · CARNET DE VACUNACIÓN", 8f, AZUL, negrita = true)
        texto(CARTA_ANCHO - MARGEN, MARGEN + 12f, "Emitido el ${fmt(datos.emitido)}", 8f, GRIS, alineacion = Paint.Align.RIGHT)
        val cx = MARGEN + 30f
        val cy = MARGEN + 62f
        cmd { l -> l.drawCircle(cx, cy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NARANJA_ACENTO }) }
        val inicial = m.nombre.firstOrNull()?.uppercase(LOCALE_MX) ?: "?"
        texto(cx, cy + 9f, inicial, 24f, TINTA_SOBRE_NARANJA, negrita = true, alineacion = Paint.Align.CENTER)
        texto(MARGEN + 72f, cy + 11f, m.nombre, 30f, TEXTO, negrita = true)
        y = MARGEN + 100f

        // 2. Especie, raza, sexo y edad.
        campos(
            listOf(
                "Especie" to m.especie.etiqueta,
                "Raza" to m.raza,
                "Sexo" to m.sexo.etiqueta,
                "Edad" to edadTexto(m.nacimiento, datos.emitido, m.nacimientoAproximado),
            ),
            columnas = 4,
        )

        // 3. QR con su leyenda (y el aviso de sin conexión, si lo hay).
        asegurar(QR_LADO + 16f)
        val qrY = y
        cmd { l -> l.drawBitmap(qr, null, RectF(MARGEN, qrY, MARGEN + QR_LADO, qrY + QR_LADO), sinFiltro()) }
        texto(MARGEN + QR_LADO + 16f, qrY + 16f, leyendaQr, 10f, TEXTO, negrita = true)
        aviso?.let { texto(MARGEN + QR_LADO + 16f, qrY + 34f, it, 8f, TEXTO_NARANJA) }
        y = qrY + QR_LADO + 16f

        // 4. Estado: aplicadas, pendientes y la próxima vacuna.
        seccion("Estado")
        campos(
            listOf(
                "Aplicadas" to "${datos.aplicadas} de ${datos.total}",
                "Pendientes" to datos.pendientes.toString(),
                "Próxima" to proximaCarnet(),
            ),
            columnas = 3,
        )

        // 4. Vacunas aplicadas: antirrábica primero; de la más reciente a la más antigua.
        seccion("Vacunas aplicadas")
        val aplicadas = filasAplicadasCarnet(datos)
        if (aplicadas.isEmpty()) {
            asegurar(18f)
            texto(MARGEN, y + 11f, "Aún no hay vacunas aplicadas registradas.", 9f, GRIS)
            y += 18f
        } else {
            val ultimas = aplicadas.distinctBy { it.vacunaNombre }.toSet()
            tabla(
                encabezados = listOf("Fecha", "Vacuna", "Dosis", "Lote", "Clínica", "Próxima¹", "MVZ²"),
                anchos = listOf(62f, 110f, 40f, 60f, 100f, 88f, 80f),
                filas = aplicadas.map { f ->
                    listOf(
                        f.fechaAplicacion?.let { fmt(it) } ?: "—",
                        f.vacunaNombre,
                        f.dosis?.toString() ?: "—",
                        f.lote ?: "—",
                        f.clinica ?: "—",
                        if (f in ultimas) f.proximaFecha?.let { fmt(it) } ?: "—" else "—",
                        "",
                    )
                },
            )
            parrafo("¹ Próxima (orientativa): solo en la aplicación más reciente de cada vacuna.", 7.5f, GRIS, 10f)
            parrafo("² Columna vacía para iniciales o etiqueta del biológico.", 7.5f, GRIS, 10f)
            y += 4f
        }

        // 5. Pendientes o por revisar.
        seccion("Pendientes o por revisar")
        val pendientes = filasPendientesCarnet(datos)
        if (pendientes.isEmpty()) {
            asegurar(16f)
            texto(MARGEN, y + 11f, "Ninguna por ahora.", 9f, GRIS)
            y += 16f
        }
        pendientes.forEach { f ->
            asegurar(16f)
            val estado = when (f.estado) {
                Estado.REQUIERE_REVISION -> "Requiere revisión: consulta con tu veterinario"
                else -> f.proximaFecha?.let { "Pendiente desde el ${fmt(it)}" } ?: "Pendiente"
            }
            texto(MARGEN, y + 11f, "! ${f.vacunaNombre} — $estado", 9f, TEXTO_NARANJA, negrita = true)
            y += 16f
        }
        y += 6f

        // 6. Identificación: fecha de nacimiento, microchip, esterilizada y peso; color y señas a mano.
        seccion("Identificación")
        campos(
            listOf(
                "Fecha de nacimiento" to (fmt(m.nacimiento) + if (m.nacimientoAproximado) " (aproximada)" else ""),
                "Microchip" to m.microchip,
                "Esterilizada" to m.esterilizada?.let { if (it) "Sí" else "No" },
                "Peso" to m.pesoKg?.let { formatearKg(it) },
            ),
            columnas = 4,
        )
        porEscribir("Color y señas particulares:" to 330f)

        // 7. Dueño: datos del dueño si el usuario los incluyó; si no, líneas en blanco.
        seccion("Dueño")
        val d = datos.dueno
        if (d == null) {
            porEscribir("Nombre:" to 150f, "Teléfono:" to 150f)
            porEscribir("Correo:" to 220f)
        } else {
            campos(listOf("Nombre" to d.nombre, "Teléfono" to d.telefono, "Correo" to d.correo), columnas = 3)
        }
        porEscribir("Domicilio:" to 380f)

        // Para el médico veterinario: solo líneas para escribir a mano.
        // El bloque del veterinario (tres renglones) va entero.
        seccion("Para el médico veterinario", minimo = 84f)
        porEscribir("Nombre del MVZ:" to 150f, "Cédula profesional:" to 160f)
        porEscribir("Laboratorio y caducidad (última vacuna):" to 300f)
        porEscribir("Vigencia indicada hasta:" to 120f, "Firma y sello:" to 200f)
        y += 6f

        // 7. Notas (solo si hay; nunca van en el QR).
        m.notas?.takeIf { it.isNotBlank() }?.let {
            seccion("Notas")
            parrafo(it, 9f, TEXTO, 12f)
            y += 4f
        }

        // 8. Pie (texto exacto de la plantilla).
        asegurar(40f)
        y += 6f
        val rayaPie = y
        cmd { l -> l.drawLine(MARGEN, rayaPie, MARGEN + ANCHO_UTIL, rayaPie, linea(GRIS_CLARO, 0.8f)) }
        y += 8f
        parrafo(PIE_LEGAL, 7.5f, GRIS, 10f)
        parrafo("Esquema: ${datos.fuente} · Emitido el ${fmt(datos.emitido)}.", 7.5f, GRIS, 10f)
    }

    // --- Piezas ---

    private fun nuevaPagina(primera: Boolean = false) {
        paginas.add(mutableListOf())
        y = MARGEN
        if (!primera) {
            // Página 2 en adelante: una línea de identificación arriba.
            texto(MARGEN, MARGEN + 8f, "Carnet de vacunación · ${datos.mascota.nombre}", 8f, GRIS)
            y = MARGEN + 22f
        }
    }

    /** Si no cabe [alto] en la página, pasa a una nueva. Devuelve true si cambió de página. */
    private fun asegurar(alto: Float): Boolean {
        if (y + alto <= LIMITE_CONTENIDO) return false
        nuevaPagina()
        return true
    }

    private fun cmd(orden: (Canvas) -> Unit) {
        paginas.last().add(orden)
    }

    private fun texto(
        x: Float,
        base: Float,
        s: String,
        tam: Float,
        color: Int = TEXTO,
        negrita: Boolean = false,
        alineacion: Paint.Align = Paint.Align.LEFT,
    ) {
        cmd { l -> l.drawText(s, x, base, pintura(color, tam, negrita, alineacion)) }
    }

    private fun seccion(titulo: String, minimo: Float = 30f) {
        // El título nunca queda solo al final de una hoja: debe caber también lo primero que le sigue.
        asegurar(24f + minimo)
        texto(MARGEN, y + 10f, titulo.uppercase(LOCALE_MX), 9f, AZUL, negrita = true)
        val raya = y + 16f
        cmd { l -> l.drawLine(MARGEN, raya, MARGEN + ANCHO_UTIL, raya, linea(AZUL_SUAVE, 0.8f)) }
        y += 24f
    }

    /** Filas de datos: etiqueta chica arriba y valor debajo; "—" cuando la app no tiene el dato. */
    private fun campos(items: List<Pair<String, String?>>, columnas: Int) {
        val ancho = ANCHO_UTIL / columnas
        items.chunked(columnas).forEach { fila ->
            asegurar(30f)
            fila.forEachIndexed { i, (etiqueta, valor) ->
                val x = MARGEN + i * ancho
                texto(x, y + 9f, etiqueta, 7.5f, GRIS)
                val mostrado = valor?.takeIf { it.isNotBlank() } ?: "—"
                texto(x, y + 23f, recortar(mostrado, 10f, ancho - 8f), 10f, TEXTO)
            }
            y += 30f
        }
        y += 4f
    }

    /** Campos para escribir a mano: etiqueta y una línea de [largo] pt después de ella. */
    private fun porEscribir(vararg partes: Pair<String, Float>) {
        asegurar(26f)
        var x = MARGEN
        partes.forEach { (etiqueta, largo) ->
            val ancho = medir(etiqueta, 9f)
            texto(x, y + 12f, etiqueta, 9f, GRIS)
            val inicio = x + ancho + 6f
            val fin = inicio + largo
            val base = y + 14f
            cmd { l -> l.drawLine(inicio, base, fin, base, linea(GRIS, 0.8f)) }
            x = fin + 18f
        }
        y += 26f
    }

    private fun parrafo(s: String, tam: Float, color: Int, alturaLinea: Float, negrita: Boolean = false) {
        ajustarTexto(s, pintura(color, tam, negrita), ANCHO_UTIL).forEach { renglon ->
            asegurar(alturaLinea)
            texto(MARGEN, y + tam, renglon, tam, color, negrita)
            y += alturaLinea
        }
    }

    /** Tabla con bordes. Las celdas se ajustan en varias líneas; la cabecera se repite en cada página nueva. */
    private fun tabla(encabezados: List<String>, anchos: List<Float>, filas: List<List<String>>) {
        val alturaLinea = 10f
        fun encabezado() {
            val alto = 16f
            var x = MARGEN
            encabezados.forEachIndexed { i, h ->
                val xi = x
                val ancho = anchos[i]
                val yi = y
                cmd { l -> l.drawRect(xi, yi, xi + ancho, yi + alto, linea(GRIS_CLARO, 0.6f)) }
                texto(xi + 3f, yi + 11f, h, 8f, AZUL, negrita = true)
                x += ancho
            }
            y += alto
        }
        asegurar(30f)
        encabezado()
        for (fila in filas) {
            val celdas = fila.mapIndexed { i, s -> ajustarTexto(s, pintura(TEXTO, 8f), anchos[i] - 6f) }
            val lineas = celdas.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val alto = lineas * alturaLinea + 6f
            if (y + alto > LIMITE_CONTENIDO) {
                nuevaPagina()
                encabezado()
            }
            var x = MARGEN
            val yi = y
            celdas.forEachIndexed { i, renglones ->
                val xi = x
                val ancho = anchos[i]
                cmd { l -> l.drawRect(xi, yi, xi + ancho, yi + alto, linea(GRIS_CLARO, 0.6f)) }
                renglones.forEachIndexed { k, s -> texto(xi + 3f, yi + 9f + k * alturaLinea, s, 8f) }
                x += ancho
            }
            y += alto
        }
        y += 6f
    }

    /** La próxima fecha más cercana del carnet ("Vacuna · dd/mm/aaaa"), o "—" si no hay ninguna. */
    private fun proximaCarnet(): String {
        val proxima = datos.filas
            .mapNotNull { f -> f.proximaFecha?.let { f to it } }
            .minByOrNull { it.second }
            ?: return "—"
        return "${proxima.first.vacunaNombre} · ${fmt(proxima.second)}"
    }

    private fun fmt(fecha: LocalDate): String = MotorVacunas.formatoFecha(fecha)

    private fun formatearKg(kg: Double): String = (if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()) + " kg"
}

/** Dibuja el carnet como imagen PNG de la primera página (escalada a [IMAGEN_ANCHO_PX] de ancho). */
internal fun dibujarPrimeraPaginaPng(lienzo: Canvas, diseno: DisenoCarnet) {
    val escala = IMAGEN_ANCHO_PX / CARTA_ANCHO
    lienzo.scale(escala, escala)
    diseno.dibujar(0, lienzo)
}

/**
 * Código QR del texto con un número entero de píxeles por módulo (así no hay bordes borrosos): el lado queda cerca
 * de [lado] px y el fondo es blanco, también en modo oscuro.
 */
internal fun bitmapQr(texto: String, lado: Int): Bitmap {
    val matriz = generarMatrizQr(texto, 0)
    val modulos = matriz.width
    val escala = (lado / modulos).coerceAtLeast(1)
    val tam = modulos * escala
    val pixeles = IntArray(tam * tam) { Color.WHITE }
    for (x in 0 until modulos) for (y in 0 until modulos) {
        if (!matriz.get(x, y)) continue
        for (dx in 0 until escala) for (dy in 0 until escala) {
            pixeles[(y * escala + dy) * tam + (x * escala + dx)] = Color.BLACK
        }
    }
    return Bitmap.createBitmap(pixeles, tam, tam, Bitmap.Config.ARGB_8888)
}

private fun sinFiltro(): Paint = Paint().apply {
    isFilterBitmap = false
    isAntiAlias = false
}

private fun pintura(color: Int, tamano: Float, negrita: Boolean = false, alineacion: Paint.Align = Paint.Align.LEFT): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = tamano
        typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textAlign = alineacion
    }

private fun linea(color: Int, grosor: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    strokeWidth = grosor
    // Sin esto drawRect rellena las celdas.
    style = Paint.Style.STROKE
}

private fun medir(s: String, tamano: Float): Float = pintura(TEXTO, tamano).measureText(s)

/** Recorta [s] con "…" para que quepa en [ancho] pt. */
private fun recortar(s: String, tamano: Float, ancho: Float): String {
    val p = pintura(TEXTO, tamano)
    if (p.measureText(s) <= ancho) return s
    var fin = s.length
    while (fin > 0 && p.measureText(s.substring(0, fin) + "…") > ancho) fin--
    return s.substring(0, fin) + "…"
}

/** Parte un texto en renglones que caben en [ancho], por palabras. */
private fun ajustarTexto(texto: String, p: Paint, ancho: Float): List<String> {
    val renglones = mutableListOf<String>()
    var actual = ""
    texto.split(" ").filter { it.isNotEmpty() }.forEach { palabra ->
        val candidato = if (actual.isEmpty()) palabra else "$actual $palabra"
        if (p.measureText(candidato) <= ancho) {
            actual = candidato
        } else {
            if (actual.isNotEmpty()) renglones += actual
            actual = palabra
        }
    }
    if (actual.isNotEmpty()) renglones += actual
    return renglones
}
