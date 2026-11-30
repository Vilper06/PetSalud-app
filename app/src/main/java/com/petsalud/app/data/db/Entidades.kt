package com.petsalud.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.petsalud.app.domain.Especie
import com.petsalud.app.domain.Mascota
import com.petsalud.app.domain.Sexo
import com.petsalud.app.domain.VacunaAplicada
import java.time.LocalDate

// ORM (Room): cada clase @Entity es una tabla; el resto de la app trabaja con objetos del
// dominio (Mascota, VacunaAplicada) y nunca escribe SQL a mano.

@Entity(tableName = "mascotas")
data class MascotaEntity(
    /** UUID en texto: igual en el teléfono y en la nube. */
    @PrimaryKey val id: String,
    val nombre: String,
    val especie: Especie,
    val sexo: Sexo,
    /** Día de nacimiento como LocalDate.toEpochDay(). */
    val nacimientoDia: Long,
    val nacimientoAproximado: Boolean,
    val pesoKg: Double?,
    val fotoUri: String?,
    val actualizadoEn: Long,
    @ColumnInfo(defaultValue = "0") val eliminada: Boolean = false,
    /** Opcional (versión 3). Null si el dueño no la escribió. */
    val raza: String? = null,
    /** Opcional (versión 3). Null si no hay notas. */
    val notas: String? = null,
    /** Opcional (versión 4): número de microchip. Null si no se registró. */
    val microchip: String? = null,
    /** Opcional (versión 4): null = no se sabe. */
    val esterilizada: Boolean? = null,
    /** Versión 4 (HU-08): recordatorios activos para esta mascota. */
    @ColumnInfo(defaultValue = "1") val recordatorios: Boolean = true,
)

@Entity(
    tableName = "vacunas_aplicadas",
    foreignKeys = [
        ForeignKey(
            entity = MascotaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mascotaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("mascotaId")],
)
data class VacunaAplicadaEntity(
    @PrimaryKey val id: String,
    val mascotaId: String,
    /** Id de la vacuna en el catálogo (ver Catalogo). */
    val vacunaId: String,
    val fechaDia: Long,
    val dosis: Int?,
    val lote: String?,
    val clinica: String?,
    val comprobanteUri: String?,
    val observaciones: String?,
    val actualizadoEn: Long,
    /** Versión 4 (HU-10): cuándo se registró y cuándo se corrigió (null = no aplica o no se sabe). */
    val creadaEn: Long? = null,
    val corregidaEn: Long? = null,
)

fun MascotaEntity.aDominio() = Mascota(
    id = id,
    nombre = nombre,
    especie = especie,
    sexo = sexo,
    nacimiento = LocalDate.ofEpochDay(nacimientoDia),
    nacimientoAproximado = nacimientoAproximado,
    pesoKg = pesoKg,
    fotoUri = fotoUri,
    actualizadoEn = actualizadoEn,
    eliminada = eliminada,
    raza = raza,
    notas = notas,
    microchip = microchip,
    esterilizada = esterilizada,
    recordatorios = recordatorios,
)

fun Mascota.aEntidad() = MascotaEntity(
    id = id,
    nombre = nombre,
    especie = especie,
    sexo = sexo,
    nacimientoDia = nacimiento.toEpochDay(),
    nacimientoAproximado = nacimientoAproximado,
    pesoKg = pesoKg,
    fotoUri = fotoUri,
    actualizadoEn = actualizadoEn,
    eliminada = eliminada,
    raza = raza,
    notas = notas,
    microchip = microchip,
    esterilizada = esterilizada,
    recordatorios = recordatorios,
)

fun VacunaAplicadaEntity.aDominio() = VacunaAplicada(
    id = id,
    mascotaId = mascotaId,
    vacunaId = vacunaId,
    fecha = LocalDate.ofEpochDay(fechaDia),
    dosis = dosis,
    lote = lote,
    clinica = clinica,
    comprobanteUri = comprobanteUri,
    observaciones = observaciones,
    actualizadoEn = actualizadoEn,
    creadaEn = creadaEn,
    corregidaEn = corregidaEn,
)

fun VacunaAplicada.aEntidad() = VacunaAplicadaEntity(
    id = id,
    mascotaId = mascotaId,
    vacunaId = vacunaId,
    fechaDia = fecha.toEpochDay(),
    dosis = dosis,
    lote = lote,
    clinica = clinica,
    comprobanteUri = comprobanteUri,
    observaciones = observaciones,
    actualizadoEn = actualizadoEn,
    creadaEn = creadaEn,
    corregidaEn = corregidaEn,
)

/** Room guarda los enums como texto por sí solo; no hace falta convertirlos aquí. */
@Suppress("unused")
class Conversores {
    @TypeConverter fun diaALocalDate(dia: Long?): LocalDate? = dia?.let { LocalDate.ofEpochDay(it) }
    @TypeConverter fun localDateADia(fecha: LocalDate?): Long? = fecha?.toEpochDay()
}
