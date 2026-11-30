package com.petsalud.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.time.LocalDate

// Lógica pura: arma lo que se imprime en el carnet (PDF/PNG) y el texto del QR.

/** Tope del texto del QR (600 caracteres con corrección M). */
const val TOPE_QR = 600

/** Datos del dueño que el usuario decidió incluir (todo opcional; por defecto no se incluye nada). */
data class DuenoCarnet(val nombre: String? = null, val telefono: String? = null, val correo: String? = null)

/**
 * Una fila del carnet. Hay una fila por **aplicación** (`fechaAplicacion` presente) y una por **vacuna sin dosis**
 * cuyo estado no sea NO_APLICA (`fechaAplicacion` nulo). Solo la aplicación más reciente de cada vacuna lleva
 * `proximaFecha` y el estado del motor; las anteriores son APLICADA.
 */
data class FilaCarnet(
    val vacunaNombre: String,
    val estado: Estado,
    val fechaAplicacion: LocalDate?,
    val proximaFecha: LocalDate?,
    val lote: String?,
    val clinica: String?,
    val dosis: Int?,
    /** Id de la vacuna en el catálogo: sirve para ordenar y reconocer la antirrábica. */
    val vacunaId: String = "",
    /** Vacuna esencial del catálogo: las recomendadas se quitan primero del QR. */
    val esencial: Boolean = true,
)

data class DatosCarnet(
    val mascota: Mascota,
    val dueno: DuenoCarnet?,
    val filas: List<FilaCarnet>,
    val aplicadas: Int,
    val total: Int,
    val pendientes: Int,
    val emitido: LocalDate,
    /** Fuente/versión del esquema (de `Catalogo`), para el pie del carnet. */
    val fuente: String,
)

/** Fuente del pie del carnet, tal como la pide la plantilla. */
fun fuenteCarnet(): String = "Catálogo PetSalud ${Catalogo.VERSION} (WSAVA 2024; NOM-011-SSA2-2011)"

/**
 * Arma el carnet de una mascota con el motor de vacunas (plantilla, sección 3).
 * - `total`: vacunas distintas esenciales, más las recomendadas con al menos una dosis.
 * - `aplicadas`: de ese total, las que tienen dosis y estado APLICADA o PROXIMA.
 * - `pendientes`: de ese total, las PENDIENTE o REQUIERE_REVISION.
 * [diasAnticipacion] es opcional (por defecto, los del motor): así el carnet coincide con la pantalla si el usuario
 * cambió la anticipación en Ajustes.
 */
fun armarCarnet(
    mascota: Mascota,
    aplicaciones: List<VacunaAplicada>,
    dueno: DuenoCarnet?,
    hoy: LocalDate,
    diasAnticipacion: Int = MotorVacunas.DIAS_ANTICIPACION,
): DatosCarnet {
    val propias = aplicaciones.filter { it.mascotaId == mascota.id }
    val estados = MotorVacunas.estados(mascota, propias, hoy, diasAnticipacion)
    val filas = mutableListOf<FilaCarnet>()
    for (e in estados) {
        val esencial = e.vacuna.categoria == CategoriaVacuna.ESENCIAL
        val dosis = propias.filter { it.vacunaId == e.vacuna.id }.sortedBy { it.fecha }
        if (dosis.isEmpty()) {
            if (e.estado != Estado.NO_APLICA) {
                filas += FilaCarnet(e.vacuna.nombre, e.estado, null, e.fechaObjetivo, null, null, null, e.vacuna.id, esencial)
            }
        } else {
            dosis.forEachIndexed { i, a ->
                val ultima = i == dosis.lastIndex
                filas += FilaCarnet(
                    vacunaNombre = e.vacuna.nombre,
                    estado = if (ultima) e.estado else Estado.APLICADA,
                    fechaAplicacion = a.fecha,
                    proximaFecha = if (ultima) e.fechaObjetivo else null,
                    lote = a.lote?.takeIf { it.isNotBlank() },
                    clinica = a.clinica?.takeIf { it.isNotBlank() },
                    dosis = a.dosis,
                    vacunaId = e.vacuna.id,
                    esencial = esencial,
                )
            }
        }
    }
    val contadas = estados.filter { it.vacuna.categoria == CategoriaVacuna.ESENCIAL || it.dosisAplicadas > 0 }
    return DatosCarnet(
        mascota = mascota,
        dueno = dueno,
        filas = filas,
        aplicadas = contadas.count { it.dosisAplicadas > 0 && (it.estado == Estado.APLICADA || it.estado == Estado.PROXIMA) },
        total = contadas.size,
        pendientes = contadas.count { it.estado == Estado.PENDIENTE || it.estado == Estado.REQUIERE_REVISION },
        emitido = hoy,
        fuente = fuenteCarnet(),
    )
}

/** Filas de "Vacunas aplicadas": la antirrábica primero; luego por vacuna, la aplicación más reciente primero. */
fun filasAplicadasCarnet(carnet: DatosCarnet): List<FilaCarnet> {
    val aplicadas = carnet.filas.filter { it.fechaAplicacion != null }
    val orden = aplicadas.map { it.vacunaNombre }.distinct()
    return aplicadas.sortedWith(
        compareBy<FilaCarnet>(
            { if (esAntirrabica(it)) 0 else 1 },
            { orden.indexOf(it.vacunaNombre) },
            { -(it.fechaAplicacion?.toEpochDay() ?: 0L) },
        ),
    )
}

/** Filas de "Pendientes o por revisar" (estado PENDIENTE o REQUIERE_REVISION), la antirrábica primero. */
fun filasPendientesCarnet(carnet: DatosCarnet): List<FilaCarnet> =
    carnet.filas
        .filter { it.estado == Estado.PENDIENTE || it.estado == Estado.REQUIERE_REVISION }
        .sortedBy { if (esAntirrabica(it)) 0 else 1 }

private fun esAntirrabica(fila: FilaCarnet): Boolean = fila.vacunaId.endsWith("_rabia")

/**
 * Texto del QR (plantilla, sección 4): texto plano, sin URL ni JSON, nunca más de [maxCaracteres].
 * Las líneas sin dato se omiten. El dueño aparece solo si se incluyó. Las notas nunca van en el QR.
 * Si no cabe, se quita en este orden: 1) clínica; 2) lote y dosis; 3) raza, peso y microchip; 4) las vacunas
 * recomendadas; 5) las últimas vacunas, sin quitar nunca la antirrábica. Antes del aviso legal va "+N en el PDF".
 */
fun textoQr(carnet: DatosCarnet, maxCaracteres: Int = TOPE_QR): String {
    for (nivel in 0..4) {
        val composicion = composicionQr(carnet, nivel, quitar = 0)
        val texto = ensamblarQr(composicion)
        if (texto.length <= maxCaracteres) return texto
    }
    val base = composicionQr(carnet, 4, quitar = 0)
    for (k in 1..base.quitables) {
        val texto = ensamblarQr(composicionQr(carnet, 4, quitar = k))
        if (texto.length <= maxCaracteres) return texto
    }
    // Último recurso: encabezado y aviso legal, con el resto en el PDF.
    val total = todasLasEntradas(carnet).size
    val minimo = listOf("PetSalud · Carnet de vacunación", "Mascota: ${carnet.mascota.nombre}")
    return ensamblarQr(ComposicionQr(minimo + LEGAL_QR, omitidas = total, quitables = 0)).take(maxCaracteres)
}

private const val LEGAL_QR = "Informativo; no sustituye el certificado del veterinario."

private class ComposicionQr(val lineas: List<String>, val omitidas: Int, val quitables: Int)

/** Una línea de vacuna del QR: la última dosis (aplicadas) o el pendiente. */
private class EntradaQr(val antirrabica: Boolean, val pendiente: Boolean, val recomendada: Boolean, val linea: String)

/** Todas las líneas de vacuna del carnet, sin quitar nada (base para contar las omitidas). */
private fun todasLasEntradas(carnet: DatosCarnet): List<EntradaQr> =
    entradasQr(carnet, incluirClinica = true, incluirLoteDosis = true)

private fun entradasQr(carnet: DatosCarnet, incluirClinica: Boolean, incluirLoteDosis: Boolean): List<EntradaQr> {
    val ultimas = filasAplicadasCarnet(carnet).distinctBy { it.vacunaNombre }
    val aplicadas = ultimas.map { f ->
        EntradaQr(esAntirrabica(f), pendiente = false, recomendada = !f.esencial, linea = lineaAplicadaQr(f, incluirClinica, incluirLoteDosis))
    }
    val pendientes = filasPendientesCarnet(carnet).map { f ->
        EntradaQr(esAntirrabica(f), pendiente = true, recomendada = !f.esencial, linea = lineaPendienteQr(f))
    }
    return aplicadas + pendientes
}

private fun composicionQr(carnet: DatosCarnet, nivel: Int, quitar: Int): ComposicionQr {
    val m = carnet.mascota
    val incluirClinica = nivel == 0
    val incluirLoteDosis = nivel <= 1
    val incluirFisicos = nivel <= 2
    val incluirRecomendadas = nivel <= 3

    val todas = todasLasEntradas(carnet)
    val visibles = entradasQr(carnet, incluirClinica, incluirLoteDosis).filter { incluirRecomendadas || !it.recomendada }
    // Quita las últimas `quitar` vacunas que no son la antirrábica.
    val quitables = visibles.withIndex().filter { !it.value.antirrabica }.map { it.index }
    val aQuitar = quitables.takeLast(quitar).toSet()
    val mantenidas = visibles.filterIndexed { i, _ -> i !in aQuitar }

    val lineas = mutableListOf<String>()
    lineas += "PetSalud · Carnet de vacunación"
    lineas += "Mascota: ${m.nombre} (${m.especie.etiqueta}, ${m.sexo.etiqueta})"
    if (incluirFisicos) m.raza?.takeIf { it.isNotBlank() }?.let { lineas += "Raza: $it" }
    lineas += "Nacimiento: ${MotorVacunas.formatoFecha(m.nacimiento)}${if (m.nacimientoAproximado) " (aprox.)" else ""}"
    if (incluirFisicos) {
        m.microchip?.takeIf { it.isNotBlank() }?.let { lineas += "Microchip: $it" }
        m.pesoKg?.let { lineas += "Peso: ${formatearKgQr(it)}" }
    }
    m.esterilizada?.let { lineas += "Esterilizada: ${if (it) "Sí" else "No"}" }

    val aplicadasKeep = mantenidas.filter { !it.pendiente }
    val pendientesKeep = mantenidas.filter { it.pendiente }
    if (aplicadasKeep.isNotEmpty()) {
        lineas += "VACUNAS (última dosis > próxima)"
        lineas += aplicadasKeep.map { it.linea }
    }
    if (pendientesKeep.isNotEmpty()) {
        lineas += "POR REVISAR"
        lineas += pendientesKeep.map { it.linea }
    }

    carnet.dueno?.let { d ->
        val partes = listOfNotNull(
            d.nombre?.takeIf { it.isNotBlank() }?.let { "Responsable: $it" },
            d.telefono?.takeIf { it.isNotBlank() }?.let { "Tel. $it" },
            d.correo?.takeIf { it.isNotBlank() }?.let { "Correo: $it" },
        )
        if (partes.isNotEmpty()) lineas += partes.joinToString(" · ")
    }
    lineas += "Emitido: ${MotorVacunas.formatoFecha(carnet.emitido)}"
    val omitidas = todas.size - mantenidas.size
    return ComposicionQr(lineas + LEGAL_QR, omitidas = omitidas, quitables = quitables.size)
}

private fun ensamblarQr(c: ComposicionQr): String {
    val lineas = if (c.omitidas > 0) {
        c.lineas.dropLast(1) + "+${c.omitidas} en el PDF" + c.lineas.last()
    } else {
        c.lineas
    }
    return lineas.joinToString("\n")
}

private fun lineaAplicadaQr(f: FilaCarnet, incluirClinica: Boolean, incluirLoteDosis: Boolean): String {
    val piezas = mutableListOf<String>()
    if (incluirLoteDosis) {
        f.dosis?.let { piezas += "dosis $it" }
        f.lote?.takeIf { it.isNotBlank() }?.let { piezas += "lote $it" }
    }
    if (incluirClinica) f.clinica?.takeIf { it.isNotBlank() }?.let { piezas += it }
    val fecha = f.fechaAplicacion?.let { MotorVacunas.formatoFecha(it) } ?: "—"
    val cola = f.proximaFecha?.let { " > ${MotorVacunas.formatoFecha(it)}" } ?: ""
    return "- ${f.vacunaNombre}: $fecha" + (if (piezas.isNotEmpty()) ", " + piezas.joinToString(", ") else "") + cola
}

private fun lineaPendienteQr(f: FilaCarnet): String = when (f.estado) {
    Estado.REQUIERE_REVISION -> "! ${f.vacunaNombre}: requiere revisión"
    else -> "! ${f.vacunaNombre}: pendiente" + (f.proximaFecha?.let { " desde ${MotorVacunas.formatoFecha(it)}" } ?: "")
}

private fun formatearKgQr(kg: Double): String = (if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()) + " kg"

// --- Publicación del carnet en la web ---
// Lo que se guarda en Firestore (carnets/{id}) y lo que la URL del QR necesita. Pura: sin Firebase ni Android.

/** Versión del documento publicado. Si cambia el formato, la página lo sabe. */
const val VERSION_CARNET_PUBLICO = 1

/** Un carnet publicado caduca a los 30 días. */
const val DIAS_CADUCIDAD_CARNET = 30L

/** Largo mínimo del id: 22 caracteres URL-safe (16 bytes) como mínimo; generamos 24 bytes (32 caracteres). */
const val LONGITUD_MINIMA_ID_CARNET = 22

private const val MILIS_DIA = 24L * 60 * 60 * 1000

/** Id aleatorio, no adivinable y URL-safe (Base64 de 24 bytes sin relleno: 32 caracteres). */
fun generarIdCarnet(aleatorio: SecureRandom = SecureRandom()): String {
    val bytes = ByteArray(24)
    aleatorio.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

/** Verdadero si el id tiene al menos 22 caracteres y solo letras, números, guion y guion bajo. */
fun esIdCarnetValido(id: String): Boolean =
    id.length >= LONGITUD_MINIMA_ID_CARNET && id.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' }

/** Milisegundos epoch en que caduca un carnet publicado ahora. */
fun caducidadCarnet(ahoraMillis: Long): Long = ahoraMillis + DIAS_CADUCIDAD_CARNET * MILIS_DIA

/** Verdadero si ya no se debe mostrar un carnet con esa caducidad. */
fun carnetCaducado(caducaMillis: Long, ahoraMillis: Long): Boolean = ahoraMillis >= caducaMillis

/** URL del QR: `https://<proyecto>.web.app/c/<id>` (Firebase Hosting). */
fun urlCarnet(projectId: String, id: String): String = "https://$projectId.web.app/c/$id"

/**
 * Lo que se publica del carnet. Notas: nunca (son datos libres del dueño). Dueño: solo si [incluirDueno] es
 * verdadero y el carnet tiene dueño; si no, la clave ni aparece.
 */
fun datosPublicos(carnet: DatosCarnet, incluirDueno: Boolean): Map<String, Any?> {
    val m = carnet.mascota
    val datos = linkedMapOf<String, Any?>(
        "version" to VERSION_CARNET_PUBLICO,
        "mascota" to linkedMapOf<String, Any?>(
            "nombre" to m.nombre,
            "especie" to m.especie.name,
            "sexo" to m.sexo.name,
            "raza" to m.raza,
            "nacimiento" to m.nacimiento.toEpochDay(),
            "nacimientoAproximado" to m.nacimientoAproximado,
            "pesoKg" to m.pesoKg,
            "microchip" to m.microchip,
            "esterilizada" to m.esterilizada,
        ),
    )
    if (incluirDueno) {
        carnet.dueno?.let { d ->
            datos["dueno"] = linkedMapOf<String, Any?>("nombre" to d.nombre, "telefono" to d.telefono, "correo" to d.correo)
        }
    }
    datos["filas"] = carnet.filas.map { f ->
        linkedMapOf<String, Any?>(
            "vacuna" to f.vacunaNombre,
            "vacunaId" to f.vacunaId,
            "estado" to f.estado.name,
            "fechaAplicacion" to f.fechaAplicacion?.toEpochDay(),
            "proxima" to f.proximaFecha?.toEpochDay(),
            "lote" to f.lote,
            "clinica" to f.clinica,
            "dosis" to f.dosis,
        )
    }
    datos["aplicadas"] = carnet.aplicadas
    datos["total"] = carnet.total
    datos["pendientes"] = carnet.pendientes
    datos["emitido"] = carnet.emitido.toEpochDay()
    datos["fuente"] = carnet.fuente
    return datos
}

/**
 * Huella (SHA-256 en hex) de lo publicado. Si cambia cualquier dato, la huella cambia y hay que volver a publicar.
 */
fun huellaCarnet(datosPublicados: Map<String, Any?>): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(datosPublicados.toString().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/** Publicación guardada en caché local (por mascota): id, caducidad y huella de lo que se publicó. */
data class CarnetPublicoLocal(val id: String, val caduca: Long, val huella: String) {
    /** "id|caduca|huella": una sola cadena para DataStore. */
    fun codificar(): String = "$id|$caduca|$huella"

    companion object {
        /** Lee lo que dejó [codificar]; null si la cadena no tiene ese formato. */
        fun decodificar(texto: String): CarnetPublicoLocal? {
            val partes = texto.split('|')
            if (partes.size != 3) return null
            val caduca = partes[1].toLongOrNull() ?: return null
            if (!esIdCarnetValido(partes[0]) || partes[2].isEmpty()) return null
            return CarnetPublicoLocal(partes[0], caduca, partes[2])
        }
    }
}

/** Decide si la publicación guardada sirve: el mismo contenido y todavía sin caducar. */
fun publicacionVigente(local: CarnetPublicoLocal?, huella: String, ahoraMillis: Long): CarnetPublicoLocal? =
    local?.takeIf { it.huella == huella && !carnetCaducado(it.caduca, ahoraMillis) }
