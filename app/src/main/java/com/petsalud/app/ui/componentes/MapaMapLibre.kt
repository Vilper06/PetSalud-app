@file:Suppress(
    "DEPRECATION", // MapLibre 13 mantiene estas APIs de marcadores como único medio de dibujar pines con bitmap.
    // Sustituirlas exige otro módulo de anotaciones y cambiar la interacción; se conservan a propósito.
)

package com.petsalud.app.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.petsalud.app.domain.PuntoMapa
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Proveedor por defecto: MapLibre con el estilo gratuito de OpenFreeMap (sin clave de API). */
object MapaMapLibre : MapaVista {
    private const val ESTILO = "https://tiles.openfreemap.org/styles/liberty"

    @Composable
    override fun Dibujar(
        modifier: Modifier,
        centro: PuntoMapa?,
        puntos: List<PuntoMapa>,
        seleccionadoId: String?,
        alSeleccionar: (String) -> Unit,
    ) {
        val contexto = LocalContext.current
        val propietario = LocalLifecycleOwner.current
        val vista = remember(contexto) {
            // Inicialización obligatoria antes de crear el MapView.
            MapLibre.getInstance(contexto)
            MapView(contexto).apply { onCreate(null) }
        }
        var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
        var estiloListo by remember { mutableStateOf(false) }

        DisposableEffect(vista, propietario) {
            val observador = LifecycleEventObserver { _, evento ->
                when (evento) {
                    Lifecycle.Event.ON_START -> vista.onStart()
                    Lifecycle.Event.ON_RESUME -> vista.onResume()
                    Lifecycle.Event.ON_PAUSE -> vista.onPause()
                    Lifecycle.Event.ON_STOP -> vista.onStop()
                    Lifecycle.Event.ON_DESTROY -> if (!vista.isDestroyed) vista.onDestroy()
                    else -> Unit
                }
            }
            propietario.lifecycle.addObserver(observador)
            onDispose {
                propietario.lifecycle.removeObserver(observador)
                if (!vista.isDestroyed) vista.onDestroy()
            }
        }
        DisposableEffect(vista) {
            vista.getMapAsync { mapa = it }
            onDispose { }
        }
        LaunchedEffect(mapa) {
            mapa?.let { m ->
                // La atribución propia se pone en Compose, legible incluso con la hoja abierta.
                m.uiSettings.setAttributionEnabled(false)
                // Sin ubicación ni búsqueda, empezar en la Ciudad de México y no en el mapa del mundo.
                if (centro == null) m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(19.4326, -99.1332), 10.0))
                m.setStyle(Style.Builder().fromUri(ESTILO)) { estiloListo = true }
            }
        }

        val objetivo = puntos.firstOrNull { it.id == seleccionadoId } ?: centro
        LaunchedEffect(mapa, objetivo?.id, objetivo?.lat, objetivo?.lng) {
            val punto = objetivo
            if (mapa != null && punto != null) {
                mapa!!.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(punto.lat, punto.lng), 14.0))
            }
        }
        LaunchedEffect(mapa, estiloListo, puntos, seleccionadoId) {
            val m = mapa
            if (m == null || !estiloListo) return@LaunchedEffect
            m.removeAnnotations()
            val fabrica = IconFactory.getInstance(contexto)
            puntos.forEach { punto ->
                m.addMarker(
                    MarkerOptions()
                        .position(LatLng(punto.lat, punto.lng))
                        .title(punto.nombre)
                        // El id viaja en el snippet: es lo que devuelve el listener al tocar el pin.
                        .snippet(punto.id)
                        .icon(fabrica.fromBitmap(pinMapa(punto.tipo, punto.id == seleccionadoId))),
                )
            }
            m.setOnMarkerClickListener { marcador ->
                val id = marcador.snippet
                if (id != null && id != "yo") alSeleccionar(id)
                true
            }
        }

        Box(modifier) {
            AndroidView(factory = { vista }, modifier = Modifier.matchParentSize())
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = MaterialTheme.shapes.small,
                onClick = { abrirEnlace(contexto, "https://www.openstreetmap.org/copyright") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).heightIn(min = 48.dp),
            ) {
                Text(
                    "© OpenStreetMap · OpenFreeMap",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}
