package com.petsalud.app.ui.componentes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.petsalud.app.domain.TipoMarcador

/** Pines dibujados una vez y compartidos por MapLibre y Google: mismo color y misma selección. */
fun pinMapa(tipo: TipoMarcador, seleccionado: Boolean): Bitmap {
    val tamano = if (seleccionado) 96 else 72
    val mapa = Bitmap.createBitmap(tamano, tamano, Bitmap.Config.ARGB_8888)
    val lienzo = Canvas(mapa)
    val x = tamano / 2f
    val y = tamano * 0.38f
    val radio = tamano * 0.27f
    val color = when (tipo) {
        TipoMarcador.VETERINARIA -> Color.parseColor("#335ACF")
        TipoMarcador.CAMPAÑA -> Color.parseColor("#FE854F")
        TipoMarcador.UBICACION -> Color.parseColor("#1A73E8")
    }
    val relleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    if (tipo != TipoMarcador.UBICACION) {
        val cola = Path().apply {
            moveTo(x - radio * 0.45f, y + radio * 0.75f)
            lineTo(x, tamano - 6f)
            lineTo(x + radio * 0.45f, y + radio * 0.75f)
            close()
        }
        lienzo.drawPath(cola, relleno)
    }
    // Borde blanco grueso: el pin elegido se distingue incluso con el mapa oscuro.
    lienzo.drawCircle(x, y, radio + if (seleccionado) 6f else 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color.WHITE
        style = Paint.Style.FILL
    })
    lienzo.drawCircle(x, y, radio, relleno)
    if (tipo != TipoMarcador.UBICACION) {
        val letra = if (tipo == TipoMarcador.VETERINARIA) "V" else "C"
        val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = radio * 1.05f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        lienzo.drawText(letra, x, y + radio * 0.36f, texto)
    }
    return mapa
}
