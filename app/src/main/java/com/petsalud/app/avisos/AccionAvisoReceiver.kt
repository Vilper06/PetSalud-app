package com.petsalud.app.avisos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.petsalud.app.contenedor
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Acción "Recordar mañana" de un aviso (HU-08). Guarda la posposición en AjustesRepo hasta el inicio del día
 * siguiente, quita la notificación y no abre la app. "Ya la apliqué" no pasa por aquí: abre la app directamente.
 */
class AccionAvisoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACCION_RECORDAR_MANANA) return
        val clave = intent.getStringExtra(EXTRA_CLAVE) ?: return
        // El guardado es asíncrono (DataStore): se avisa al sistema que aún hay trabajo en curso.
        val pendiente = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val manana = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                context.applicationContext.contenedor.ajustes.posponerAviso(clave, manana)
                NotificationManagerCompat.from(context).cancel(clave.hashCode())
            } finally {
                pendiente.finish()
            }
        }
    }

    companion object {
        const val ACCION_RECORDAR_MANANA = "com.petsalud.app.avisos.RECORDAR_MANANA"
        const val EXTRA_CLAVE = "clave"
    }
}
