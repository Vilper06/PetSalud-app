package com.petsalud.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fotos de las mascotas, guardadas en el almacenamiento privado de la app (opcionales, HU-01).
 * Se reducen a 1024 px y se guardan como JPEG para que ocupen poco; no se suben a ninguna nube.
 */
object FotosMascota {
    private const val LADO_MAXIMO = 1024

    /** Archivo temporal donde la cámara dejará la foto, y el Uri seguro para entregárselo. */
    fun nuevaFotoTemporal(context: Context): Pair<File, Uri> {
        val carpeta = File(context.cacheDir, "fotos_tmp").apply { mkdirs() }
        val archivo = File(carpeta, "${UUID.randomUUID()}.jpg")
        return archivo to FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    }

    /** Copia la imagen elegida (galería o cámara) reducida y bien girada. Devuelve la ruta o null si falla. */
    suspend fun guardar(context: Context, origen: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(origen)?.use { BitmapFactory.decodeStream(it, null, medidas) }
            var muestra = 1
            while (max(medidas.outWidth, medidas.outHeight) / muestra > LADO_MAXIMO * 2) muestra *= 2
            val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
            val original = resolver.openInputStream(origen)?.use { BitmapFactory.decodeStream(it, null, opciones) }
                ?: return@runCatching null

            val giro = resolver.openInputStream(origen)?.use { grados(ExifInterface(it)) } ?: 0f
            val escala = minOf(1f, LADO_MAXIMO.toFloat() / max(original.width, original.height))
            val matriz = Matrix().apply { postScale(escala, escala); postRotate(giro) }
            val final = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matriz, true)

            val carpeta = File(context.filesDir, "fotos").apply { mkdirs() }
            val destino = File(carpeta, "${UUID.randomUUID()}.jpg")
            FileOutputStream(destino).use { final.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            destino.absolutePath
        }.getOrNull()
    }

    suspend fun cargar(ruta: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching { BitmapFactory.decodeFile(ruta)?.asImageBitmap() }.getOrNull()
    }

    /** Borra una foto propia de la app; ignora rutas que no estén en su carpeta de fotos. */
    fun borrar(context: Context, ruta: String?) {
        if (ruta == null) return
        val carpeta = File(context.filesDir, "fotos").canonicalFile
        val archivo = File(ruta).canonicalFile
        if (archivo.parentFile == carpeta) archivo.delete()
    }

    private fun grados(exif: ExifInterface): Float = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
}
