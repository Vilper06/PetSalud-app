package com.petsalud.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Una dosis ya aplicada (la fila de la cartilla). Room la guarda con estos campos (HU-04). */
data class VacunaAplicada(
    override val id: String,
    val mascotaId: String,
    val vacunaId: String,
    val fecha: LocalDate,
    val dosis: Int? = null,
    val lote: String? = null,
    val clinica: String? = null,
    val comprobanteUri: String? = null,
    val observaciones: String? = null,
    /** HU-10 (trazabilidad): cuándo se registró y cuándo se corrigió por última vez (null = nunca). */
    val creadaEn: Long? = null,
    val corregidaEn: Long? = null,
    override val actualizadoEn: Long = 0,
) : Sincronizable

/** Estados de la sección 6 del PDF. */
enum class Estado(val etiqueta: String) {
    APLICADA("Aplicada"),
    PROXIMA("Próxima"),
    PENDIENTE("Pendiente"),
    REQUIERE_REVISION("Requiere revisión"),
    NO_APLICA("No aplica"),
}

data class EstadoVacuna(
    val vacuna: VacunaCatalogo,
    val estado: Estado,
    /** Cuándo toca la siguiente dosis (puede ser pasada si está pendiente). Null si no hay fecha. */
    val fechaObjetivo: LocalDate?,
    val dosisAplicadas: Int,
    val diasDeAtraso: Int,
    val mensaje: String,
)

/** Lo que HU-02 muestra como resumen del perfil. */
enum class ResumenEstado(val etiqueta: String) {
    AL_DIA("Al día"),
    PROXIMA("Próxima vacuna"),
    PENDIENTE("Tiene vacunas pendientes"),
    REQUIERE_REVISION("Requiere revisión"),
}

/**
 * Motor de reglas: dado el nacimiento y las dosis registradas, dice qué toca de cada vacuna.
 * Es lógica pura. Nunca inventa una fecha: sin historial suficiente devuelve REQUIERE_REVISION
 * ("Consulta con tu veterinario"), como pide el PDF (HU-05).
 */
object MotorVacunas {
    /** Una vacuna se marca "Próxima" si toca dentro de estos días (el PDF lo hará configurable). */
    const val DIAS_ANTICIPACION = 15

    /** Hasta esta edad se considera que la mascota todavía está en su serie inicial. */
    const val VENTANA_SERIE_SEMANAS = 26

    /** Margen mínimo entre dosis consecutivas de la serie inicial. */
    const val DIAS_MINIMOS_ENTRE_DOSIS = 14L

    private val formato = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es-MX"))

    fun estados(
        mascota: Mascota,
        aplicaciones: List<VacunaAplicada>,
        hoy: LocalDate,
        diasAnticipacion: Int = DIAS_ANTICIPACION,
        catalogo: List<VacunaCatalogo> = Catalogo.porEspecie(mascota.especie),
    ): List<EstadoVacuna> = catalogo.map { vacuna ->
        val dosis = aplicaciones
            .filter { it.mascotaId == mascota.id && it.vacunaId == vacuna.id }
            .map { it.fecha }
            .sorted()
        estadoDe(vacuna, mascota.nacimiento, dosis, hoy, diasAnticipacion)
    }

    fun estadoDe(
        vacuna: VacunaCatalogo,
        nacimiento: LocalDate,
        fechasAplicadas: List<LocalDate>,
        hoy: LocalDate,
        diasAnticipacion: Int = DIAS_ANTICIPACION,
    ): EstadoVacuna {
        val dosis = fechasAplicadas.sorted()
        val k = dosis.size
        val hitos = vacuna.serieInicialSemanas + listOfNotNull(vacuna.refuerzoSemanas)
        val edadSemanas = ChronoUnit.WEEKS.between(nacimiento, hoy)
        val adulto = edadSemanas > VENTANA_SERIE_SEMANAS

        fun resultado(estado: Estado, objetivo: LocalDate?, mensaje: String, atraso: Int = 0) =
            EstadoVacuna(vacuna, estado, objetivo, k, atraso, mensaje)

        // Vacunas sin serie de rutina (p. ej. Bordetella) y sin ninguna dosis: no se asume nada.
        if (hitos.isEmpty() && k == 0) {
            return resultado(Estado.NO_APLICA, null, "No es de rutina: pregunta a tu veterinario según el riesgo.")
        }

        if (k == 0) {
            val objetivo = nacimiento.plusWeeks(hitos.first().toLong())
            return when {
                objetivo.isAfter(hoy) ->
                    resultado(Estado.PROXIMA, objetivo, "Primera dosis desde el ${objetivo.format(formato)}.")
                !adulto -> {
                    val atraso = ChronoUnit.DAYS.between(objetivo, hoy).toInt()
                    resultado(Estado.PENDIENTE, objetivo, "Ya toca la primera dosis (desde el ${objetivo.format(formato)}).", atraso)
                }
                vacuna.categoria == CategoriaVacuna.ESENCIAL ->
                    resultado(Estado.REQUIERE_REVISION, null, "Sin historial registrado: consulta con tu veterinario.")
                else ->
                    resultado(Estado.NO_APLICA, null, "No es de rutina: pregunta a tu veterinario según el riesgo.")
            }
        }

        val ultima = dosis.last()
        // Mientras es pequeña, sigue su serie; ya adulta (o con la serie completa), cuenta el
        // refuerzo periódico desde la última dosis registrada. Es un supuesto: con una sola dosis
        // anual registrada no se exige reconstruir la serie de cachorro.
        val objetivo: LocalDate? = when {
            !adulto && k < hitos.size -> maxOf(
                nacimiento.plusWeeks(hitos[k].toLong()),
                ultima.plusDays(DIAS_MINIMOS_ENTRE_DOSIS),
            )
            vacuna.refuerzoPeriodicoMeses != null -> ultima.plusMonths(vacuna.refuerzoPeriodicoMeses.toLong())
            else -> null
        }

        if (objetivo == null) {
            return resultado(Estado.APLICADA, null, "Serie completa.")
        }
        return when {
            !objetivo.isAfter(hoy) -> {
                val atraso = ChronoUnit.DAYS.between(objetivo, hoy).toInt()
                resultado(Estado.PENDIENTE, objetivo, "Ya toca (desde el ${objetivo.format(formato)}).", atraso)
            }
            !objetivo.isAfter(hoy.plusDays(diasAnticipacion.toLong())) ->
                resultado(Estado.PROXIMA, objetivo, "Toca el ${objetivo.format(formato)}.")
            else ->
                resultado(Estado.APLICADA, objetivo, "Al día. Siguiente: ${objetivo.format(formato)}.")
        }
    }

    /** Resumen de la mascota para su perfil; solo cuentan las vacunas esenciales. */
    fun resumen(estados: List<EstadoVacuna>): ResumenEstado {
        val esenciales = estados.filter { it.vacuna.categoria == CategoriaVacuna.ESENCIAL }
        return when {
            esenciales.any { it.estado == Estado.REQUIERE_REVISION } -> ResumenEstado.REQUIERE_REVISION
            esenciales.any { it.estado == Estado.PENDIENTE } -> ResumenEstado.PENDIENTE
            esenciales.any { it.estado == Estado.PROXIMA } -> ResumenEstado.PROXIMA
            else -> ResumenEstado.AL_DIA
        }
    }

    /** La próxima vacuna esencial con fecha (la tarjeta azul del perfil), o null si no hay datos. */
    fun proxima(estados: List<EstadoVacuna>): EstadoVacuna? = estados
        .filter { it.vacuna.categoria == CategoriaVacuna.ESENCIAL && it.fechaObjetivo != null }
        .filter { it.estado == Estado.PENDIENTE || it.estado == Estado.PROXIMA || it.estado == Estado.APLICADA }
        .minByOrNull { it.fechaObjetivo!! }

    fun formatoFecha(fecha: LocalDate): String = fecha.format(formato)
}
