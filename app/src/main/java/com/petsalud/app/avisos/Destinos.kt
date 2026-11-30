package com.petsalud.app.avisos

/**
 * Lo que viaja en el Intent que abre MainActivity desde una notificación, el widget o un acceso directo.
 * MainActivity no es de confianza: el Intent puede venir de otra app, así que sus extras se validan con
 * [destinoValido] e [idValido] antes de navegar.
 */
object Destinos {
    /** Igual que [Notificaciones.EXTRA_MASCOTA_ID] (se conserva por compatibilidad). */
    val EXTRA_MASCOTA_ID get() = Notificaciones.EXTRA_MASCOTA_ID
    const val EXTRA_DESTINO = "destino"

    const val CARTILLA = "cartilla"
    const val REGISTRAR_VACUNA = "registrar_vacuna"
    const val MOSTRAR_QR = "mostrar_qr"
    const val CAMPANA = "campana"
    const val EXTRA_CAMPANA_ID = "campanaId"

    private val DESTINOS = setOf(CARTILLA, REGISTRAR_VACUNA, MOSTRAR_QR, CAMPANA)
    private val ID = Regex("[A-Za-z0-9_-]{1,64}")

    /** Solo se aceptan los destinos que la app conoce; cualquier otro texto se ignora. */
    fun destinoValido(valor: String?): Boolean = valor in DESTINOS

    /** Los ids que genera la app (UUID o identificadores de campañas): letras, dígitos, guion y guion bajo. */
    fun idValido(valor: String?): Boolean = valor != null && ID.matches(valor)
}
