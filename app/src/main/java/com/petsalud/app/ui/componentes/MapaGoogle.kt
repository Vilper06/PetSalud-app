package com.petsalud.app.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.petsalud.app.domain.PuntoMapa

/** Proveedor opcional: el mismo contrato con Google Maps (requiere MAPS_API_KEY en local.properties). */
object MapaGoogle : MapaVista {
    @Composable
    override fun Dibujar(
        modifier: Modifier,
        centro: PuntoMapa?,
        puntos: List<PuntoMapa>,
        seleccionadoId: String?,
        alSeleccionar: (String) -> Unit,
    ) {
        val inicio = centro?.let { LatLng(it.lat, it.lng) } ?: LatLng(19.4326, -99.1332)
        val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(inicio, 13f) }
        val objetivo = puntos.firstOrNull { it.id == seleccionadoId } ?: centro
        LaunchedEffect(objetivo?.id, objetivo?.lat, objetivo?.lng) {
            objetivo?.let {
                camara.move(CameraUpdateFactory.newLatLngZoom(LatLng(it.lat, it.lng), 14f))
            }
        }
        GoogleMap(
            modifier = modifier,
            cameraPositionState = camara,
            uiSettings = MapUiSettings(mapToolbarEnabled = false),
        ) {
            puntos.forEach { punto ->
                val icono = remember(punto.tipo, seleccionadoId == punto.id) {
                    BitmapDescriptorFactory.fromBitmap(pinMapa(punto.tipo, seleccionadoId == punto.id))
                }
                Marker(
                    state = rememberUpdatedMarkerState(LatLng(punto.lat, punto.lng)),
                    title = punto.nombre,
                    icon = icono,
                    onClick = { if (punto.id != "yo") alSeleccionar(punto.id); true },
                )
            }
        }
    }
}
