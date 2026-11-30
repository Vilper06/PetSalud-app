package com.petsalud.app.ui.componentes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.petsalud.app.domain.enlaceWhatsApp
import com.petsalud.app.domain.telefonoPrincipal
import java.time.LocalDateTime
import java.time.ZoneId

// Salidas a otras apps. PetSalud nunca envía ni reserva nada: deja todo listo para que el usuario confirme.

/** Abre [intencion]; si ninguna app puede, lo dice y devuelve false. */
fun abrirExterno(contexto: Context, intencion: Intent): Boolean = try {
    contexto.startActivity(intencion)
    true
} catch (e: ActivityNotFoundException) {
    Toast.makeText(contexto, "No hay una app para abrir esto.", Toast.LENGTH_LONG).show()
    false
}

fun abrirEnlace(contexto: Context, url: String) = abrirExterno(contexto, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

fun marcar(contexto: Context, telefono: String) =
    abrirExterno(contexto, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", telefonoPrincipal(telefono) ?: telefono, null)))

fun abrirWhatsApp(contexto: Context, telefono: String?, texto: String) = abrirEnlace(contexto, enlaceWhatsApp(telefono, texto))

fun abrirSms(contexto: Context, telefono: String?, texto: String) = abrirExterno(
    contexto,
    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(telefonoPrincipal(telefono).orEmpty()))).putExtra("sms_body", texto),
)

/** Cómo llegar: app de mapas del teléfono o, si no hay, el navegador. */
fun abrirRuta(contexto: Context, lat: Double?, lng: Double?, nombre: String, direccion: String?) {
    val destino = if (lat != null && lng != null) "$lat,$lng" else listOfNotNull(nombre, direccion).joinToString(", ")
    val geo = if (lat != null && lng != null) "geo:$destino?q=$destino(${Uri.encode(nombre)})" else "geo:0,0?q=${Uri.encode(destino)}"
    try {
        contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(geo)))
    } catch (e: ActivityNotFoundException) {
        abrirEnlace(contexto, "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destino)}")
    }
}

/** Calendario del teléfono con el evento ya rellenado; el usuario lo guarda allí. No pide permisos. */
fun abrirCalendario(contexto: Context, titulo: String, inicio: LocalDateTime?, lugar: String?): Boolean {
    val intencion = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, titulo)
    if (inicio != null) {
        val milis = inicio.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        intencion.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, milis)
        intencion.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, milis + 30 * 60 * 1000)
    }
    if (!lugar.isNullOrBlank()) intencion.putExtra(CalendarContract.Events.EVENT_LOCATION, lugar)
    return abrirExterno(contexto, intencion)
}

/** Etiqueta corta de estado: siempre ícono + texto. */
@Composable
fun Etiqueta(texto: String, icono: ImageVector, fondo: Color, contenido: Color, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = fondo, contentColor = contenido, modifier = modifier) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium)
        }
    }
}
