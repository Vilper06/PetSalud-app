package com.petsalud.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.petsalud.app.MainActivity
import com.petsalud.app.avisos.Destinos
import com.petsalud.app.contenedor
import com.petsalud.app.domain.EventoAgenda
import com.petsalud.app.domain.proximaVacuna
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Lo que muestra el widget, ya calculado fuera de la composición. */
internal data class DatosWidget(
    val hayMascotas: Boolean,
    val evento: EventoAgenda?,
)

internal suspend fun cargarDatosWidget(context: Context, hoy: LocalDate = LocalDate.now()): DatosWidget {
    val repositorio = context.applicationContext.contenedor.mascotas
    val mascotas = repositorio.todasLasMascotas().filter { !it.eliminada }
    val aplicaciones = repositorio.todasLasAplicaciones()
    return DatosWidget(hayMascotas = mascotas.isNotEmpty(), evento = proximaVacuna(mascotas, aplicaciones, hoy))
}

/**
 * Widget "Próxima vacuna" (Glance): la mascota, la vacuna y la fecha más urgentes. Al tocarlo abre la cartilla
 * de esa mascota. Sin mascotas invita a registrar una; sin pendientes, dice que todo está al día.
 */
class ProximaVacunaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val datos = cargarDatosWidget(context)
        provideContent { Contenido(context, datos) }
    }

    companion object {
        /** Vuelve a dibujar el widget con los datos actuales. Lo llaman los avisos diarios y los cambios de datos. */
        suspend fun actualizar(context: Context) {
            ProximaVacunaWidget().updateAll(context)
        }
    }
}

/** Receptor que Android usa para el widget (declarado en el manifiesto con res/xml/widget_proxima_vacuna.xml). */
class ProximaVacunaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ProximaVacunaWidget()
}

@Composable
private fun Contenido(context: Context, datos: DatosWidget) {
    val fondo = ColorProvider(day = Color(0xFFF8F9FF), night = Color(0xFF10131A))
    val titulo = ColorProvider(day = Color(0xFF335ACF), night = Color(0xFFB6C8FF))
    val cuerpo = ColorProvider(day = Color(0xFF1A1C22), night = Color(0xFFE2E2E9))
    val evento = datos.evento
    val intencion = when {
        !datos.hayMascotas || evento == null -> Intent(context, MainActivity::class.java)
        else -> intentDe(context, evento.mascotaId, Destinos.CARTILLA)
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(fondo)
            .padding(14.dp)
            .clickable(actionStartActivity(intencion)),
    ) {
        when {
            !datos.hayMascotas -> {
                Text("Registra a tu mascota", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = titulo))
                Text("Toca para empezar tu cartilla.", style = TextStyle(fontSize = 13.sp, color = cuerpo))
            }
            evento == null -> {
                Text("Todo al día", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = titulo))
                Text("Toca para ver tus mascotas.", style = TextStyle(fontSize = 13.sp, color = cuerpo))
            }
            else -> {
                Text(evento.mascotaNombre, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = titulo))
                Text(evento.vacunaNombre, style = TextStyle(fontSize = 14.sp, color = cuerpo))
                Text(textoFecha(evento), style = TextStyle(fontSize = 13.sp, color = cuerpo))
            }
        }
    }
}

private fun textoFecha(evento: EventoAgenda): String {
    val formato = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-MX"))
    return evento.fecha?.let { "${it.format(formato)} · ${evento.detalle}" } ?: evento.detalle
}

/** Intent que abre la app en [destino] para la mascota indicada (mismo formato que las notificaciones). */
internal fun intentDe(context: Context, mascotaId: String, destino: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(Destinos.EXTRA_MASCOTA_ID, mascotaId)
        putExtra(Destinos.EXTRA_DESTINO, destino)
    }
