package com.petsalud.app.avisos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.petsalud.app.MainActivity
import com.petsalud.app.R
import com.petsalud.app.contenedor
import com.petsalud.app.data.nube.Campana
import com.petsalud.app.domain.campanasParaAvisar
import com.petsalud.app.domain.claveCampana
import com.petsalud.app.domain.registroCampanasVigentes
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Avisos de campañas cercanas (HU-09). Revisa una vez al día. Solo avisa si el interruptor está activo,
 * hay permiso de ubicación y de notificaciones, y la campaña es verificada, compatible con alguna mascota,
 * está dentro del radio y no se avisó antes con el mismo `actualizadoEn`.
 * La ubicación nunca se pide aquí: se usa la última aproximada que el sistema ya conoce.
 */
class CampanasWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val contenedor = app.contenedor
        val ajustes = contenedor.ajustes
        if (!ajustes.avisosCampanas.first()) return Result.success()
        if (!permisoUbicacion(app) || !Notificaciones.permisoConcedido(app)) return Result.success()

        val hoy = LocalDate.now()
        val activas = contenedor.campanas.activas(hoy)
        val mascotas = contenedor.mascotas.todasLasMascotas().filter { it.recordatorios }
        val avisadas = ajustes.campanasAvisadas()
        val nuevas = campanasParaAvisar(
            campanas = activas,
            mascotas = mascotas,
            hoy = hoy,
            ubicacion = ultimaUbicacion(app),
            radioKm = ajustes.radioCampanasKm.first(),
            yaAvisadas = avisadas,
        )
        nuevas.forEach { Campanas.mostrar(app, it) }
        ajustes.guardarCampanasAvisadas(registroCampanasVigentes(avisadas + nuevas.map { claveCampana(it) }, activas))
        return Result.success()
    }
}

/** Notificaciones de campañas y programación de su revisión diaria. */
object Campanas {
    private const val CANAL_ID = "campanas_cercanas"
    private const val TRABAJO = "avisos_campanas"
    private val FormatoFecha = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-MX"))

    private fun crearCanal(context: Context) {
        val canal = NotificationChannel(CANAL_ID, "Campañas cercanas", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Campañas de vacunación gratuita cerca de ti" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /** Abre la campaña en la app (Destinos.CAMPANA). */
    @SuppressLint("MissingPermission") // se comprueba con permisoConcedido() antes de llamar
    fun mostrar(context: Context, campana: Campana) {
        if (!Notificaciones.permisoConcedido(context)) return
        crearCanal(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(Destinos.EXTRA_DESTINO, Destinos.CAMPANA)
            putExtra(Destinos.EXTRA_CAMPANA_ID, campana.id)
        }
        val abrir = PendingIntent.getActivity(
            context, claveCampana(campana).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(R.drawable.ic_stat_huella)
            .setContentTitle("Campaña cerca de ti: ${campana.nombre}")
            .setContentText("${campana.inicio.format(FormatoFecha)} · ${campana.direccion}")
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(claveCampana(campana).hashCode(), notificacion)
    }

    /** Activa o desactiva la revisión diaria. Llamar después de cambiar el interruptor en Ajustes. */
    fun sincronizar(context: Context, activos: Boolean) {
        val trabajo = WorkManager.getInstance(context)
        if (activos) {
            trabajo.enqueueUniquePeriodicWork(
                TRABAJO, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<CampanasWorker>(1, TimeUnit.DAYS).build(),
            )
            trabajo.enqueue(OneTimeWorkRequestBuilder<CampanasWorker>().build())
        } else {
            trabajo.cancelUniqueWork(TRABAJO)
        }
    }
}

private fun permisoUbicacion(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** La ubicación más reciente que el sistema tenga guardada (sin encender el GPS). Null si no hay ninguna. */
@SuppressLint("MissingPermission") // se comprueba con permisoUbicacion() antes de llamar
private fun ultimaUbicacion(context: Context): Pair<Double, Double>? {
    if (!permisoUbicacion(context)) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val proveedores = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    val ultima: Location? = proveedores
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
    return ultima?.let { it.latitude to it.longitude }
}
