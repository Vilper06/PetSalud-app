package com.petsalud.app

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.petsalud.app.domain.Catalogo
import com.petsalud.app.domain.DatosCarnet
import com.petsalud.app.domain.DuenoCarnet
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Estado
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.TOPE_QR
import com.petsalud.app.domain.VacunaAplicada
import com.petsalud.app.domain.armarCarnet
import com.petsalud.app.domain.filasAplicadasCarnet
import com.petsalud.app.domain.filasPendientesCarnet
import com.petsalud.app.domain.textoQr
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarnetTest {
    private val hoy = LocalDate.of(2026, 11, 28)
    private val luna = Mascota(
        "m1", "Luna", Especie.PERRO, Sexo.HEMBRA, LocalDate.of(2024, 10, 1), false,
        pesoKg = 24.0, raza = "Golden", microchip = "985112345678903", esterilizada = true, notas = "Alergia a la penicilina",
    )
    private val rabia = Catalogo.porId("perro_rabia")!!.nombre
    private val multiple = Catalogo.porId("perro_multiple")!!.nombre

    // Antirrábica: dosis del 20 nov 2024 y la más reciente del 16 nov 2025 (lote L-9, clínica Parque).
    // El refuerzo anual de la más reciente venció el 16 nov 2026. Múltiple nunca se aplicó.
    private val aplicaciones = listOf(
        VacunaAplicada("a0", "m1", "perro_rabia", LocalDate.of(2024, 11, 20), dosis = 1, clinica = "Centro"),
        VacunaAplicada("a1", "m1", "perro_rabia", LocalDate.of(2025, 11, 16), dosis = 2, lote = "L-9", clinica = "Parque"),
    )

    private fun carnet(aplicaciones: List<VacunaAplicada> = this.aplicaciones, dueno: DuenoCarnet? = null, mascota: Mascota = luna) =
        armarCarnet(mascota, aplicaciones, dueno, hoy)

    // --- Conteos y filas (plantilla, sección 3) ---

    @Test fun elTotalCuentaLasVacunasNoLasFilas() {
        val c = carnet()
        // Esenciales de perro: múltiple y antirrábica. Ninguna recomendada tiene dosis.
        assertEquals(2, c.total)
        // Antirrábica está PENDIENTE (vencida) y múltiple REQUIERE_REVISION: ninguna cuenta como aplicada.
        assertEquals(0, c.aplicadas)
        assertEquals(2, c.pendientes)
    }

    @Test fun unaFilaPorAplicacionMasLasVacunasSinDosis() {
        val c = carnet()
        assertEquals(2, c.filas.count { it.vacunaNombre == rabia && it.fechaAplicacion != null })
        assertEquals(1, c.filas.count { it.vacunaNombre == multiple && it.fechaAplicacion == null })
    }

    @Test fun soloLaAplicacionMasRecienteLlevaProximaYEstadoDelMotor() {
        val recientes = filasAplicadasCarnet(carnet()).filter { it.vacunaNombre == rabia }
        val masReciente = recientes[0]
        val anterior = recientes[1]
        assertEquals(LocalDate.of(2025, 11, 16), masReciente.fechaAplicacion)
        assertEquals(LocalDate.of(2026, 11, 16), masReciente.proximaFecha)
        assertEquals(Estado.PENDIENTE, masReciente.estado)
        assertEquals(null, anterior.proximaFecha)
        assertEquals(Estado.APLICADA, anterior.estado)
    }

    @Test fun laAntirrabicaVaPrimeroYLaMasRecienteAntesQueLaAnterior() {
        val aplicadas = filasAplicadasCarnet(carnet())
        assertEquals(LocalDate.of(2025, 11, 16), aplicadas[0].fechaAplicacion)
        assertEquals(LocalDate.of(2024, 11, 20), aplicadas[1].fechaAplicacion)
        assertEquals("Parque", aplicadas[0].clinica)
        assertEquals("L-9", aplicadas[0].lote)
    }

    @Test fun pendientesIncluyeLaAntirrabicaVencidaYLaRevisionDeMultiple() {
        val pendientes = filasPendientesCarnet(carnet())
        assertEquals(listOf(rabia, multiple), pendientes.map { it.vacunaNombre })
        assertEquals(Estado.REQUIERE_REVISION, pendientes[1].estado)
    }

    @Test fun diasAnticipacionCambiaSiUnaVacunaEsProximaOAplicada() {
        // Dosis del 20 dic 2025: próxima el 20 dic 2026 (22 días). Con 15 días se ve al día; con 30, próxima.
        val dosis = listOf(VacunaAplicada("a9", "m1", "perro_rabia", LocalDate.of(2025, 12, 20)))
        val con15 = armarCarnet(luna, dosis, null, hoy).filas.first { it.vacunaNombre == rabia }
        val con30 = armarCarnet(luna, dosis, null, hoy, diasAnticipacion = 30).filas.first { it.vacunaNombre == rabia }
        assertEquals(Estado.APLICADA, con15.estado)
        assertEquals(Estado.PROXIMA, con30.estado)
    }

    // --- Texto del QR (plantilla, sección 4) ---

    @Test fun elQrTieneElFormatoDeLaPlantilla() {
        val texto = textoQr(carnet(dueno = DuenoCarnet("Ana", "5512345678")))
        val lineas = texto.lines()
        assertEquals("PetSalud · Carnet de vacunación", lineas[0])
        assertEquals("Mascota: Luna (Perro, Hembra)", lineas[1])
        assertTrue(lineas.contains("Raza: Golden"))
        assertTrue(lineas.contains("Nacimiento: 01/10/2024"))
        assertTrue(lineas.contains("Microchip: 985112345678903"))
        assertTrue(lineas.contains("Esterilizada: Sí"))
        assertTrue(lineas.contains("Peso: 24 kg"))
        assertTrue(lineas.contains("VACUNAS (última dosis > próxima)"))
        assertTrue(lineas.contains("- Antirrábica: 16/11/2025, dosis 2, lote L-9, Parque > 16/11/2026"))
        assertTrue(lineas.contains("POR REVISAR"))
        assertTrue(lineas.contains("! Múltiple (DHPP): requiere revisión"))
        assertTrue(lineas.contains("Responsable: Ana · Tel. 5512345678"))
        assertTrue(lineas.contains("Emitido: 28/11/2026"))
        assertEquals("Informativo; no sustituye el certificado del veterinario.", lineas.last())
    }

    @Test fun lasNotasNuncaVanEnElQr() {
        assertFalse(textoQr(carnet()).contains("Alergia"))
    }

    @Test fun sinDuenoNoHayResponsable() {
        assertFalse(textoQr(carnet(dueno = null)).contains("Responsable"))
        assertFalse(textoQr(carnet(dueno = DuenoCarnet(null, null, null))).contains("Responsable"))
    }

    @Test fun elQrNoSuperaElTopeDe600PorDefecto() {
        val largo = "Clínica veterinaria del norte de la ciudad con un nombre muy largo ".repeat(12)
        val muchas = aplicaciones + VacunaAplicada("a2", "m1", "perro_rabia", LocalDate.of(2026, 1, 5), clinica = largo, lote = "X1")
        val texto = textoQr(carnet(muchas))
        assertTrue("longitud ${texto.length}", texto.length <= TOPE_QR)
        assertEquals(600, TOPE_QR)
    }

    @Test fun alQuitarClinicaAntesQueLoteSiNoCabe() {
        val clinicaLarga = "Clínica del Parque Norte, consultorio de atención canina y felina ".repeat(7)
        val dato = listOf(VacunaAplicada("a3", "m1", "perro_rabia", LocalDate.of(2025, 11, 16), lote = "L-77", clinica = clinicaLarga))
        val texto = textoQr(carnet(dato, DuenoCarnet("Ana", "5512345678")))
        assertTrue("longitud ${texto.length}", texto.length <= TOPE_QR)
        assertFalse("la clínica debe quitarse primero", texto.contains("Clínica del Parque"))
        assertTrue("el lote debe quedarse", texto.contains("lote L-77"))
    }

    @Test fun conUnDuenoEnormeSeQuedaElResumenConElRestoEnElPdf() {
        val nombreLargo = "Ana María de los Ángeles Hernández Quintanilla de la Cruz ".repeat(10)
        val texto = textoQr(carnet(dueno = DuenoCarnet(nombreLargo, "5512345678")))
        assertTrue("longitud ${texto.length}", texto.length <= TOPE_QR)
        assertTrue(texto.contains("en el PDF"))
        assertTrue(texto.startsWith("PetSalud · Carnet de vacunación"))
    }

    @Test fun sinTopeElQrSaleCompletoYSinRestos() {
        val texto = textoQr(carnet(dueno = DuenoCarnet("Ana", null)), maxCaracteres = 100_000)
        assertFalse(texto.contains("en el PDF"))
        assertTrue(texto.contains("- Antirrábica:"))
        assertTrue(texto.contains("Responsable: Ana"))
    }

    @Test fun elQrSeDecodificaConLosAcentosIntactos() {
        val texto = textoQr(carnet(dueno = DuenoCarnet("Ana Peñaloza", "5512345678")))
        val matriz = matrizQr(texto)
        val leido = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(FuenteMatriz(matriz)))).text
        assertEquals(texto, leido)
        assertTrue(leido.contains("Antirrábica") && leido.contains("Múltiple") && leido.contains("Peñaloza"))
    }

    // --- Ayuda para la prueba de decodificación (mismos parámetros que la app: M, UTF-8, margen 4) ---

    private fun matrizQr(texto: String): BitMatrix {
        val pistas = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        // 400 px: con 1 píxel por módulo el binarizador de ZXing no encuentra el código.
        return QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 400, 400, pistas)
    }

    private class FuenteMatriz(private val matriz: BitMatrix) : LuminanceSource(matriz.width, matriz.height) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val fila = row?.takeIf { it.size >= width } ?: ByteArray(width)
            for (x in 0 until width) fila[x] = if (matriz.get(x, y)) 0 else -1
            return fila
        }

        override fun getMatrix(): ByteArray = ByteArray(width * height) { i ->
            if (matriz.get(i % width, i / width)) 0 else -1
        }
    }
}
