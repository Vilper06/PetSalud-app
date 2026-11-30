package com.petsalud.app.domain

import java.time.LocalDate

// Catálogo de vacunas por especie (PDF PetSalud, sección 6: "catálogos separados por especie,
// cada esquema con versión, fuente y fecha de revisión"). Vive en código y no en la base de datos:
// así tiene versión, se prueba y no hay que migrar datos sembrados. Room solo guarda las
// aplicaciones, que apuntan a una vacuna por su [VacunaCatalogo.id].

enum class CategoriaVacuna { ESENCIAL, RECOMENDADA }

/** De dónde sale una regla. [verificada] = la cifra se leyó en el texto de la fuente. */
data class FuenteReferencia(
    val nombre: String,
    val detalle: String,
    val consultadaEl: LocalDate,
    val verificada: Boolean,
)

data class VacunaCatalogo(
    val id: String,
    val nombre: String,
    val protegeContra: String,
    val especie: Especie,
    val categoria: CategoriaVacuna,
    /** Edad en semanas a la que toca cada dosis de la serie inicial. Vacía = sin serie de rutina. */
    val serieInicialSemanas: List<Int>,
    /** Edad en semanas del primer refuerzo después de la serie inicial. */
    val refuerzoSemanas: Int? = null,
    /** Refuerzo cada N meses a partir de la última dosis. */
    val refuerzoPeriodicoMeses: Int? = null,
    val fuentes: List<FuenteReferencia>,
    val nota: String? = null,
)

object Catalogo {
    const val VERSION = "2026-11-19"
    const val ADVERTENCIA =
        "PetSalud es una herramienta de organización y recordatorio. No sustituye al médico " +
            "veterinario: las fechas son orientativas y deben confirmarse con él."

    private val consulta = LocalDate.of(2026, 11, 19)

    val WSAVA_2024 = FuenteReferencia(
        nombre = "WSAVA 2024 Guidelines for the Vaccination of Dogs and Cats",
        detalle = "Resumen ejecutivo (wsava.org, mayo 2024): dosis cada 2-4 semanas con la última a las " +
            "16 semanas o más; revacunar a las 26 semanas o más; no revacunar las esenciales más " +
            "seguido de lo necesario; las no esenciales duran cerca de 1 año.",
        consultadaEl = consulta,
        verificada = true,
    )

    val NOM_011 = FuenteReferencia(
        nombre = "NOM-011-SSA2-2011, prevención y control de la rabia",
        detalle = "Sección 8.3.2.1: vacunar desde el primer mes de nacidos, revacunar a los tres " +
            "meses y después cada año de por vida. Sección 8.3.3: constancia de vacunación.",
        consultadaEl = consulta,
        verificada = true,
    )

    val AAHA_CANINA = FuenteReferencia(
        nombre = "AAHA Canine Vaccination Guidelines 2022 (actualización 2024)",
        detalle = "Consultada solo por su resumen: la leptospirosis pasa a esencial para todos los perros.",
        consultadaEl = consulta,
        verificada = false,
    )

    private const val NOTA_SERIE =
        "La edad de la primera dosis (8 semanas) es la práctica habitual; el resumen de la WSAVA " +
            "no la fija. El refuerzo anual es costumbre en México; la WSAVA permite intervalos " +
            "mayores en las esenciales, y tu veterinario decide."

    val vacunas: List<VacunaCatalogo> = listOf(
        VacunaCatalogo(
            id = "perro_multiple",
            nombre = "Múltiple (DHPP)",
            protegeContra = "Moquillo, hepatitis (adenovirus) y parvovirus; según la marca, también parainfluenza.",
            especie = Especie.PERRO,
            categoria = CategoriaVacuna.ESENCIAL,
            serieInicialSemanas = listOf(8, 12, 16),
            refuerzoSemanas = 26,
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(WSAVA_2024),
            nota = NOTA_SERIE,
        ),
        VacunaCatalogo(
            id = "perro_rabia",
            nombre = "Antirrábica",
            protegeContra = "Rabia.",
            especie = Especie.PERRO,
            categoria = CategoriaVacuna.ESENCIAL,
            // 1 mes ≈ 4 semanas; 3 meses ≈ 13 semanas (NOM-011-SSA2-2011, 8.3.2.1).
            serieInicialSemanas = listOf(4, 13),
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(NOM_011),
            nota = "Sigue la norma oficial. Muchos veterinarios aplican la primera dosis hacia las " +
                "12 semanas; confirma la edad con el tuyo.",
        ),
        VacunaCatalogo(
            id = "perro_leptospirosis",
            nombre = "Leptospirosis",
            protegeContra = "Leptospirosis, enfermedad grave que también afecta a las personas.",
            especie = Especie.PERRO,
            categoria = CategoriaVacuna.RECOMENDADA,
            serieInicialSemanas = listOf(12, 16),
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(AAHA_CANINA, WSAVA_2024),
            nota = "Muchas vacunas múltiples ya la incluyen. Las edades de la serie son indicativas.",
        ),
        VacunaCatalogo(
            id = "perro_bordetella",
            nombre = "Tos de las perreras (Bordetella)",
            protegeContra = "Tos de las perreras y otras infecciones respiratorias.",
            especie = Especie.PERRO,
            categoria = CategoriaVacuna.RECOMENDADA,
            serieInicialSemanas = emptyList(),
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(WSAVA_2024),
            nota = "No esencial para perros de casa; se recomienda si convive con otros perros o va a guarderías.",
        ),
        VacunaCatalogo(
            id = "gato_triple",
            nombre = "Triple felina",
            protegeContra = "Panleucopenia, rinotraqueítis (herpesvirus) y calicivirus.",
            especie = Especie.GATO,
            categoria = CategoriaVacuna.ESENCIAL,
            serieInicialSemanas = listOf(8, 12, 16),
            refuerzoSemanas = 26,
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(WSAVA_2024),
            nota = NOTA_SERIE,
        ),
        VacunaCatalogo(
            id = "gato_rabia",
            nombre = "Antirrábica",
            protegeContra = "Rabia.",
            especie = Especie.GATO,
            categoria = CategoriaVacuna.ESENCIAL,
            serieInicialSemanas = listOf(4, 13),
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(NOM_011),
            nota = "La norma incluye a perros y gatos. Confirma la edad de la primera dosis con tu veterinario.",
        ),
        VacunaCatalogo(
            id = "gato_leucemia",
            nombre = "Leucemia felina (FeLV)",
            protegeContra = "Virus de la leucemia felina.",
            especie = Especie.GATO,
            categoria = CategoriaVacuna.RECOMENDADA,
            serieInicialSemanas = listOf(8, 12),
            refuerzoPeriodicoMeses = 12,
            fuentes = listOf(WSAVA_2024),
            nota = "La WSAVA la considera esencial en gatos menores de 1 año y en gatos con acceso a la " +
                "calle donde la enfermedad es frecuente. Las edades de la serie son indicativas.",
        ),
    )

    fun porEspecie(especie: Especie): List<VacunaCatalogo> = vacunas.filter { it.especie == especie }

    fun porId(id: String): VacunaCatalogo? = vacunas.firstOrNull { it.id == id }
}
