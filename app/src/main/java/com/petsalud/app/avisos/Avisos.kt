package com.petsalud.app.avisos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import com.petsalud.app.domain.Aviso
import com.petsalud.app.domain.CalculadoraAvisos
import com.petsalud.app.domain.retrasoHastaHora
import com.petsalud.app.widget.ProximaVacunaWidget
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object Notificaciones {
    private const val CANAL_ID = "avisos_vacunas"
    const val EXTRA_MASCOTA_ID = "mascotaId"

    /** Desde Android 13 hay que pedir permiso; antes no hace falta. */
    fun permisoConcedido(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun crearCanal(context: Context) {
        val canal = NotificationChannel(CANAL_ID, "Avisos de vacunas", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Recordatorios de vacunas próximas o pendientes de tus mascotas" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /**
     * Publica el aviso con tres toques posibles (HU-08):
     * - tocar la notificación: abre la cartilla de esa mascota ([Destinos.CARTILLA]);
     * - "Ya la apliqué": abre Registrar vacuna para esa mascota ([Destinos.REGISTRAR_VACUNA]);
     * - "Recordar mañana": lo guarda en AjustesRepo y no vuelve a avisar hasta mañana (ver [AccionAvisoReceiver]).
     */
    @SuppressLint("MissingPermission") // se comprueba con permisoConcedido() antes de llamar
    fun mostrar(context: Context, aviso: Aviso) {
        if (!permisoConcedido(context)) return
        crearCanal(context)
        val base = aviso.clave.hashCode()
        val abrirCartilla = actividad(context, base, Destinos.CARTILLA, aviso.mascotaId)
        val registrar = actividad(context, base + 1, Destinos.REGISTRAR_VACUNA, aviso.mascotaId)
        val posponer = PendingIntent.getBroadcast(
            context, base + 2,
            Intent(context, AccionAvisoReceiver::class.java).apply {
                action = AccionAvisoReceiver.ACCION_RECORDAR_MANANA
                putExtra(AccionAvisoReceiver.EXTRA_CLAVE, aviso.clave)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(R.drawable.ic_stat_huella)
            .setContentTitle(aviso.titulo)
            .setContentText(aviso.texto)
            .setContentIntent(abrirCartilla)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_stat_huella, "Ya la apliqué", registrar)
            .addAction(R.drawable.ic_stat_huella, "Recordar mañana", posponer)
            .build()
        NotificationManagerCompat.from(context).notify(base, notificacion)
    }

    /** Abre la app en [destino] para la mascota [mascotaId] (cartilla o registro de vacuna). */
    private fun actividad(context: Context, codigo: Int, destino: String, mascotaId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MASCOTA_ID, mascotaId)
            putExtra(Destinos.EXTRA_DESTINO, destino)
        }
        return PendingIntent.getActivity(context, codigo, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Revisa una vez al día qué vacunas toca avisar y publica solo los avisos que todavía no se enviaron. */
class AvisosWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        // El widget "Próxima vacuna" se refresca en cada revisión diaria, aunque los avisos estén apagados.
        runCatching { ProximaVacunaWidget.actualizar(applicationContext) }
        val contenedor = applicationContext.contenedor
        val ajustes = contenedor.ajustes
        if (!ajustes.avisosActivos.first()) return Result.success()

        val ahora = System.currentTimeMillis()
        val avisos = CalculadoraAvisos.calcular(
            mascotas = contenedor.mascotas.todasLasMascotas(),
            aplicaciones = contenedor.mascotas.todasLasAplicaciones(),
            hoy = LocalDate.now(),
            diasAnticipacion = ajustes.diasAnticipacion.first(),
        )
        val yaEnviados = ajustes.avisosEnviados()
        // Los pospuestos ("Recordar mañana") no se envían hoy ni se marcan como enviados: vuelven cuando venza la posposición.
        val pospuestos = ajustes.avisosPospuestos(ahora)
        val enviadosAhora = mutableSetOf<String>()
        // Sin permiso no se marca nada como enviado: se avisará en cuanto el usuario lo conceda.
        if (Notificaciones.permisoConcedido(applicationContext)) {
            CalculadoraAvisos.nuevos(avisos, yaEnviados)
                .filter { it.clave !in pospuestos }
                .forEach {
                    Notificaciones.mostrar(applicationContext, it)
                    enviadosAhora += it.clave
                }
        }
        ajustes.guardarAvisosEnviados(CalculadoraAvisos.registroActualizado(avisos, yaEnviados, enviadosAhora))
        return Result.success()
    }
}

/**
 * Programa la revisión diaria de vacunas a la hora que el usuario eligió (AjustesRepo, 9:00 por defecto).
 * El trabajo se reemplaza cada vez que cambia la hora o se activan los avisos, así que la primera corrida
 * siempre cae a la hora guardada.
 */
object ProgramadorAvisos {
    private const val TRABAJO = "avisos_vacunas"
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Activa o desactiva la revisión diaria. Lee la hora guardada en segundo plano. */
    fun sincronizar(context: Context, activos: Boolean) {
        val app = context.applicationContext
        alcance.launch {
            val hora = app.contenedor.ajustes.horaAvisos.first()
            programar(app, activos, hora, revisarYa = activos)
        }
    }

    /**
     * Cambia la hora de los avisos diarios: la guarda y reprograma la revisión (si los avisos están activos).
     * La UI debe llamar esta función, no `AjustesRepo.guardarHoraAvisos`, para que el trabajo se reprograme.
     */
    suspend fun cambiarHora(context: Context, hora: LocalTime) {
        val app = context.applicationContext
        val ajustes = app.contenedor.ajustes
        ajustes.guardarHoraAvisos(hora)
        if (ajustes.avisosActivos.first()) programar(app, activos = true, hora = hora, revisarYa = false)
    }

    private fun programar(context: Context, activos: Boolean, hora: LocalTime, revisarYa: Boolean) {
        val trabajo = WorkManager.getInstance(context)
        if (!activos) {
            trabajo.cancelUniqueWork(TRABAJO)
            return
        }
        val retraso = retrasoHastaHora(LocalDateTime.now(), hora)
        trabajo.enqueueUniquePeriodicWork(
            TRABAJO, ExistingPeriodicWorkPolicy.REPLACE,
            PeriodicWorkRequestBuilder<AvisosWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
                .build(),
        )
        // Al activar los avisos se revisa también de inmediato (no al cambiar la hora).
        if (revisarYa) trabajo.enqueue(OneTimeWorkRequestBuilder<AvisosWorker>().build())
    }
}
