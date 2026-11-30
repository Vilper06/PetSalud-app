package com.petsalud.app.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.petsalud.app.BuildConfig
import com.petsalud.app.domain.PuntoMapa

/**
 * Contrato común de los dos mapas. La pantalla solo conoce puntos, centro y selección: el proveedor
 * (MapLibre por defecto o Google) decide cómo dibujarlos.
 */
interface MapaVista {
    @Composable
    fun Dibujar(
        modifier: Modifier,
        centro: PuntoMapa?,
        puntos: List<PuntoMapa>,
        seleccionadoId: String?,
        alSeleccionar: (String) -> Unit,
    )
}

/** Se elige en tiempo de compilación con `MAPA_PROVEEDOR` de local.properties. */
object ProveedorMapa {
    val vista: MapaVista by lazy {
        if (BuildConfig.MAPA_PROVEEDOR.equals("google", ignoreCase = true)) MapaGoogle else MapaMapLibre
    }
}
