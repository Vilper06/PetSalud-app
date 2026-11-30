package com.petsalud.app.domain

// El formulario guarda "producto", "indicación" y "refuerzo" juntos en las observaciones; para corregir una
// aplicación hay que volver a separarlos sin perder nada de lo escrito.

data class PartesObservaciones(val producto: String = "", val indicacion: String = "", val refuerzo: Boolean = false)

private const val SEPARADOR = " · "
private const val PRODUCTO = "Producto: "
private const val INDICACION = "Indicación: "
private const val REFUERZO = "Refuerzo"

fun unirObservaciones(partes: PartesObservaciones): String = buildList {
    if (partes.producto.isNotBlank()) add(PRODUCTO + partes.producto.trim())
    if (partes.indicacion.isNotBlank()) add(INDICACION + partes.indicacion.trim())
    if (partes.refuerzo) add(REFUERZO)
}.joinToString(SEPARADOR)

/** Lo que no tenga etiqueta (texto libre o de otra versión) se conserva como indicación. */
fun separarObservaciones(texto: String?): PartesObservaciones {
    var producto = ""
    var refuerzo = false
    val resto = mutableListOf<String>()
    texto.orEmpty().split(SEPARADOR).filter { it.isNotBlank() }.forEach { parte ->
        when {
            parte == REFUERZO -> refuerzo = true
            parte.startsWith(PRODUCTO) && producto.isEmpty() -> producto = parte.removePrefix(PRODUCTO)
            else -> resto.add(parte.removePrefix(INDICACION))
        }
    }
    return PartesObservaciones(producto, resto.joinToString(SEPARADOR), refuerzo)
}
