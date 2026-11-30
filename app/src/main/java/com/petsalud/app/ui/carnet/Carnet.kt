package com.petsalud.app.ui.carnet

import kotlinx.coroutines.TimeoutCancellationException
import com.google.firebase.FirebaseNetworkException
import android.util.Log
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.petsalud.app.contenedor
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.DuenoCarnet
import com.petsalud.app.domain.armarCarnet
import com.petsalud.app.domain.textoQr
import com.petsalud.app.data.nube.CarnetsPublicos
import com.petsalud.app.ui.componentes.BotonPrincipal
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// Carnet digital: QR sin servidor, archivos del carnet y pantalla "Mostrar QR".

/** Dibuja el QR del [texto] (negro sobre blanco, con margen). Corrección de errores M; texto en UTF-8. */
@Composable
fun CodigoQr(texto: String, modifier: Modifier = Modifier, tamano: Dp = 96.dp) {
    val matriz = remember(texto) { runCatching { generarMatrizQr(texto, 0) }.getOrNull() }
    Box(
        modifier
            .size(tamano)
            .background(Color.White)
            .padding(6.dp)
            .semantics { contentDescription = "Código QR del carnet" },
    ) {
        if (matriz != null) {
            Canvas(Modifier.fillMaxSize()) {
                val lado = size.width / matriz.width
                for (x in 0 until matriz.width) for (y in 0 until matriz.height) {
                    if (matriz.get(x, y)) drawRect(Color.Black, Offset(x * lado, y * lado), Size(lado, lado))
                }
            }
        }
    }
}

/** Qué se comparte desde el botón Compartir del carnet. */
enum class FormatoCarnet { PDF, IMAGEN, TEXTO }

/**
 * Genera el archivo del carnet de [mascotaId] (en cache/carnets, con el FileProvider) y abre la hoja de
 * compartir del sistema. Si la mascota no existe, no hace nada.
 */
suspend fun compartirCarnet(context: Context, mascotaId: String, formato: FormatoCarnet) {
    val app = context.applicationContext
    val datos = cargarCarnet(app, mascotaId) ?: return
    val intencion = withContext(Dispatchers.IO) {
        val qr = qrDelCarnet(app, datos)
        val carpeta = File(app.cacheDir, "carnets").apply { mkdirs() }
        val nombre = "carnet-" + datos.mascota.nombre.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-') + "-${datos.emitido}"
        when (formato) {
            FormatoCarnet.TEXTO -> {
                val resumen = textoQr(datos, maxCaracteres = 100_000)
                val texto = if (qr.esEnlace) "$resumen\nCarnet en línea: ${qr.texto}" else resumen
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
            }
            FormatoCarnet.PDF -> {
                val archivo = File(carpeta, "$nombre.pdf")
                escribirPdf(archivo, datos, bitmapQr(qr.texto, 600), qr.leyenda, qr.aviso)
                archivoParaCompartir(app, archivo, "application/pdf")
            }
            FormatoCarnet.IMAGEN -> {
                val archivo = File(carpeta, "$nombre.png")
                escribirPng(archivo, datos, bitmapQr(qr.texto, 600), qr.leyenda, qr.aviso)
                archivoParaCompartir(app, archivo, "image/png")
            }
        }
    }
    context.startActivity(Intent.createChooser(intencion, "Compartir carnet").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Lo que codifica el QR del carnet. [esEnlace] = verdadero si es la URL publicada (la página web); si no, es el resumen
 * en texto y [aviso] dice que no hay conexión.
 */
internal data class QrDelCarnet(
    val texto: String,
    val leyenda: String,
    val aviso: String?,
    val esEnlace: Boolean,
)

/**
 * El QR del carnet: publica (o reutiliza) el carnet y usa su URL. Sin Firebase, sin sesión o sin red, usa el resumen
 * en texto y lo dice. No lanza excepciones.
 */
internal suspend fun qrDelCarnet(app: Context, datos: DatosCarnet): QrDelCarnet {
    val resultado = CarnetsPublicos(app).urlPara(datos, incluirDueno = datos.dueno != null)
    val url = resultado.getOrNull()
    if (url != null) return QrDelCarnet(url, "Escanea para abrir el carnet en línea", null, esEnlace = true)
    val causa = resultado.exceptionOrNull()
    // Solo el tipo del error: el mensaje puede traer datos del carnet o de la cuenta.
    Log.w("PetSalud", "Carnet no publicado: ${causa?.javaClass?.simpleName}")
    val sinRed = causa is FirebaseNetworkException || causa is TimeoutCancellationException
    val aviso = if (sinRed) "Sin conexión: el QR contiene el resumen" else "No se pudo publicar en línea: el QR contiene el resumen"
    return QrDelCarnet(textoQr(datos), "Escanea para ver el resumen", aviso, esEnlace = false)
}

/**
 * Borra de internet el carnet publicado de [mascotaId]. Devuelve false si no había ninguno; lanza si no se pudo
 * borrar (sin red, o se publicó con otra sesión).
 */
suspend fun retirarCarnetEnLinea(context: Context, mascotaId: String): Boolean {
    val app = context.applicationContext
    val ajustes = app.contenedor.ajustes
    val publicado = ajustes.carnetPublicoGuardado(mascotaId) ?: return false
    CarnetsPublicos(app).retirar(publicado.id).getOrThrow()
    ajustes.borrarCarnetPublico(mascotaId)
    return true
}

/** Lo que carga la pantalla "Mostrar QR": el carnet, su QR y si la mascota existe. */
private data class CargaQr(val cargado: Boolean, val datos: DatosCarnet?, val qr: QrDelCarnet?)

/**
 * Pantalla completa con el QR grande y brillo al máximo mientras está abierta (ruta "carnet/qr/{mascotaId}").
 * El brillo vuelve al de antes al salir.
 */
@Composable
fun MostrarQrPantalla(mascotaId: String, alVolver: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    // Carga el carnet y publica (o reutiliza) su QR. Puede tardar si hay red lenta: se muestra un indicador.
    val carga by produceState(CargaQr(cargado = false, datos = null, qr = null), mascotaId) {
        val datos = cargarCarnet(contexto, mascotaId)
        value = CargaQr(cargado = true, datos = datos, qr = datos?.let { qrDelCarnet(contexto, it) })
    }
    DisposableEffect(Unit) {
        val ventana = (contexto as? Activity)?.window
        val anterior = ventana?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        ventana?.let { w -> w.attributes = w.attributes.apply { screenBrightness = 1f } }
        onDispose { ventana?.let { w -> w.attributes = w.attributes.apply { screenBrightness = anterior } } }
    }
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        val datos = carga.datos
        val qr = carga.qr
        when {
            !carga.cargado -> CircularProgressIndicator()
            datos == null || qr == null -> Text("No encontramos a esa mascota.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            else -> {
                Text(datos.mascota.nombre, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text("Carnet de vacunación", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CodigoQr(texto = qr.texto, tamano = minOf(maxWidth, 340.dp))
                }
                Text(
                    qr.leyenda + if (qr.esEnlace) ". Quien tenga el enlace puede verlo durante 30 días." else ". No necesita internet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                qr.aviso?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = c.error, textAlign = TextAlign.Center)
                }
            }
        }
        BotonPrincipal("Volver", onClick = alVolver)
    }
}

/** Genera la matriz del QR. Con [px] > 0 la matriz mide al menos ese lado (ZXing la escala). */
internal fun generarMatrizQr(texto: String, px: Int): BitMatrix {
    val pistas = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 4,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    return QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, px, px, pistas)
}

/** Datos del carnet de una mascota con su historial y el dueño si el usuario lo incluyó. Null si no existe. */
internal suspend fun cargarCarnet(context: Context, mascotaId: String): DatosCarnet? {
    val contenedor = context.applicationContext.contenedor
    val mascota = contenedor.mascotas.todasLasMascotas().firstOrNull { it.id == mascotaId && !it.eliminada } ?: return null
    val aplicaciones = contenedor.mascotas.todasLasAplicaciones()
    val dueno: DuenoCarnet? = contenedor.ajustes.dueno.first()
    return armarCarnet(mascota, aplicaciones, dueno, LocalDate.now())
}

private fun archivoParaCompartir(app: Context, archivo: File, mime: String): Intent {
    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", archivo)
    return Intent(Intent.ACTION_SEND).setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .apply {
            clipData = ClipData.newRawUri("carnet", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}

/** PDF en hoja Carta (612 x 792 pt), con todas las páginas que el carnet necesite. */
private fun escribirPdf(archivo: File, datos: DatosCarnet, qr: Bitmap, leyenda: String, aviso: String?) {
    val diseno = DisenoCarnet(datos, qr, leyenda, aviso)
    val documento = PdfDocument()
    try {
        for (indice in 0 until diseno.totalPaginas) {
            val pagina = documento.startPage(PdfDocument.PageInfo.Builder(CARTA_ANCHO.toInt(), CARTA_ALTO.toInt(), indice + 1).create())
            diseno.dibujar(indice, pagina.canvas)
            documento.finishPage(pagina)
        }
        archivo.outputStream().use { documento.writeTo(it) }
    } finally {
        documento.close()
    }
}

/** Imagen PNG de la primera página del carnet (la que lleva el QR); el resto de páginas está en el PDF. */
private fun escribirPng(archivo: File, datos: DatosCarnet, qr: Bitmap, leyenda: String, aviso: String?) {
    val diseno = DisenoCarnet(datos, qr, leyenda, aviso)
    val alto = (CARTA_ALTO * IMAGEN_ANCHO_PX / CARTA_ANCHO).toInt()
    val imagen = Bitmap.createBitmap(IMAGEN_ANCHO_PX, alto, Bitmap.Config.ARGB_8888)
    try {
        imagen.eraseColor(android.graphics.Color.WHITE)
        dibujarPrimeraPaginaPng(android.graphics.Canvas(imagen), diseno)
        archivo.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    } finally {
        imagen.recycle()
    }
}
