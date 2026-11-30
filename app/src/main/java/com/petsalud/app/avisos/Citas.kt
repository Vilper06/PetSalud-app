package com.petsalud.app.avisos

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.petsalud.app.MainActivity
import com.petsalud.app.R
import com.petsalud.app.contenedor
import com.petsalud.app.domain.claveCita
import com.petsalud.app.domain.retrasoAvisoCita
import com.petsalud.app.domain.textoCuando
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

// Recordatorio local de cita. Es un aviso de una sola vez, sin nube ni internet.

private const val CANAL_CITAS = "citas"
private const val KEY_CLAVE = "clave"
private const val KEY_MASCOTA = "mascotaId"
private const val KEY_MOTIVO = "motivo"
private const val KEY_CUANDO = "cuando"

/**
 * Programa un aviso local para una cita. Sale [com.petsalud.app.domain.ANTICIPACION_CITA_MINUTOS] antes de [cuando]
 * (o enseguida, si ya faltan menos minutos). Si la cita ya pasó, no programa nada.
 *
 * Devuelve la clave del recordatorio, que sirve para [cancelarRecordatorioCita], o null si no se programó.
 * Si [mascotaId] no es null, tocar la notificación abre la cartilla de esa mascota; si es null, abre la app.
 * Programar otra vez la misma cita (mismo día, hora, motivo y mascota) la reemplaza.
 */
fun programarRecordatorioCita(
    context: Context,
    mascotaId: String?,
    motivo: String,
    cuando: LocalDateTime,
    ahora: LocalDateTime = LocalDateTime.now(),
): String? {
    val motivoLimpio = motivo.trim().ifEmpty { "Cita" }
    val clave = claveCita(mascotaId, cuando, motivoLimpio)
    val retraso = retrasoAvisoCita(cuando, ahora) ?: return null
    val trabajo = OneTimeWorkRequestBuilder<RecordatorioCitaWorker>()
        .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
        .setInputData(
            workDataOf(
                KEY_CLAVE to clave,
                KEY_MASCOTA to (mascotaId ?: ""),
                KEY_MOTIVO to motivoLimpio,
                KEY_CUANDO to cuando.toString(),
            ),
        )
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(clave, ExistingWorkPolicy.REPLACE, trabajo)
    return clave
}

/** Cancela un recordatorio de cita programado con [programarRecordatorioCita]. Si ya salió, no hace nada. */
fun cancelarRecordatorioCita(context: Context, clave: String) {
    WorkManager.getInstance(context).cancelUniqueWork(clave)
}

/** Publica la notificación de la cita. Sin permiso de notificaciones no hace nada. */
class RecordatorioCitaWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val clave = inputData.getString(KEY_CLAVE) ?: return Result.failure()
        val cuando = inputData.getString(KEY_CUANDO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            ?: return Result.failure()
        val motivo = inputData.getString(KEY_MOTIVO).orEmpty().ifEmpty { "Cita" }
        val mascotaId = inputData.getString(KEY_MASCOTA)?.takeIf { it.isNotEmpty() }
        if (!Notificaciones.permisoConcedido(app)) return Result.success()

        // Si la mascota ya no existe (o está eliminada), la notificación no abre su cartilla.
        val nombre = mascotaId?.let { id ->
            app.contenedor.mascotas.todasLasMascotas().firstOrNull { it.id == id && !it.eliminada }?.nombre
        }
        val titulo = "Cita" + (nombre?.let { " de $it" }.orEmpty()) + ": $motivo"
        mostrarCita(app, clave, mascotaId?.takeIf { nombre != null }, titulo, textoCuando(cuando, LocalDate.now()))
        return Result.success()
    }
}

@SuppressLint("MissingPermission") // se comprueba con Notificaciones.permisoConcedido() antes de llamar
private fun mostrarCita(context: Context, clave: String, mascotaId: String?, titulo: String, texto: String) {
    val canal = NotificationChannel(CANAL_CITAS, "Citas", NotificationManager.IMPORTANCE_DEFAULT)
        .apply { description = "Recordatorios de tus citas con el veterinario" }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (mascotaId != null) {
            putExtra(Destinos.EXTRA_MASCOTA_ID, mascotaId)
            putExtra(Destinos.EXTRA_DESTINO, Destinos.CARTILLA)
        }
    }
    val abrir = PendingIntent.getActivity(
        context, clave.hashCode(), intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notificacion = NotificationCompat.Builder(context, CANAL_CITAS)
        .setSmallIcon(R.drawable.ic_stat_huella)
        .setContentTitle(titulo)
        .setContentText(texto)
        .setContentIntent(abrir)
        .setAutoCancel(true)
        .build()
    NotificationManagerCompat.from(context).notify(clave.hashCode(), notificacion)
}
