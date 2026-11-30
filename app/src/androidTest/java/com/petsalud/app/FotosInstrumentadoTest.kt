package com.petsalud.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.petsalud.app.data.FotosMascota
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FotosInstrumentadoTest {
    private val contexto = ApplicationProvider.getApplicationContext<Context>()

    private fun imagen(ancho: Int, alto: Int): Uri {
        val archivo = File(contexto.cacheDir, "origen_${ancho}x$alto.jpg")
        FileOutputStream(archivo).use { Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return Uri.fromFile(archivo)
    }

    @Test fun unaFotoGrandeSeReduceA1024YSeGuardaEnLaCarpetaPrivada() = runBlocking {
        val ruta = FotosMascota.guardar(contexto, imagen(3000, 2000))
        assertNotNull(ruta)
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, medidas)
        assertEquals(1024, medidas.outWidth)
        assertTrue(medidas.outHeight in 680..685) // conserva la proporción 3:2
        assertTrue(ruta!!.startsWith(File(contexto.filesDir, "fotos").absolutePath))
        FotosMascota.borrar(contexto, ruta)
    }

    @Test fun unaFotoPequenaNoSeAgranda() = runBlocking {
        val ruta = FotosMascota.guardar(contexto, imagen(200, 100))!!
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, medidas)
        assertEquals(200, medidas.outWidth)
        FotosMascota.borrar(contexto, ruta)
    }

    @Test fun unArchivoQueNoEsImagenDevuelveNuloSinCerrarLaApp() = runBlocking {
        val basura = File(contexto.cacheDir, "no_es_imagen.jpg").apply { writeText("hola") }
        assertNull(FotosMascota.guardar(contexto, Uri.fromFile(basura)))
    }

    @Test fun cargarDevuelveLaImagenYBorrarLaElimina() = runBlocking {
        val ruta = FotosMascota.guardar(contexto, imagen(300, 300))!!
        assertNotNull(FotosMascota.cargar(ruta))
        FotosMascota.borrar(contexto, ruta)
        assertFalse(File(ruta).exists())
    }

    @Test fun borrarNoTocaArchivosFueraDeLaCarpetaDeFotos() {
        val ajeno = File(contexto.cacheDir, "ajeno.txt").apply { writeText("x") }
        FotosMascota.borrar(contexto, ajeno.absolutePath)
        assertTrue(ajeno.exists())
        FotosMascota.borrar(contexto, null) // no truena
    }
}
