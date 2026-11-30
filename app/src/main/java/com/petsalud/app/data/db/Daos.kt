package com.petsalud.app.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MascotaDao {
    @Query("SELECT * FROM mascotas WHERE eliminada = 0 ORDER BY nombre COLLATE NOCASE, id")
    fun observarTodas(): Flow<List<MascotaEntity>>

    @Query("SELECT * FROM mascotas WHERE id = :id AND eliminada = 0")
    fun observar(id: String): Flow<MascotaEntity?>

    @Query("SELECT * FROM mascotas WHERE id = :id")
    suspend fun obtener(id: String): MascotaEntity?

    @Query("SELECT * FROM mascotas")
    suspend fun obtenerTodas(): List<MascotaEntity>

    @Upsert
    suspend fun guardar(mascota: MascotaEntity)

    @Upsert
    suspend fun guardarTodas(mascotas: List<MascotaEntity>)

    @Query("DELETE FROM mascotas WHERE id IN (:ids)")
    suspend fun borrar(ids: Collection<String>)
}

@Dao
interface VacunaAplicadaDao {
    @Query("SELECT * FROM vacunas_aplicadas WHERE mascotaId = :mascotaId ORDER BY fechaDia DESC, id")
    fun observarDeMascota(mascotaId: String): Flow<List<VacunaAplicadaEntity>>

    @Query("DELETE FROM vacunas_aplicadas WHERE mascotaId = :mascotaId")
    suspend fun borrarDeMascota(mascotaId: String)

    @Query("SELECT * FROM vacunas_aplicadas WHERE id = :id")
    suspend fun obtener(id: String): VacunaAplicadaEntity?

    @Query("SELECT * FROM vacunas_aplicadas")
    suspend fun obtenerTodas(): List<VacunaAplicadaEntity>

    @Upsert
    suspend fun guardar(aplicacion: VacunaAplicadaEntity)

    @Upsert
    suspend fun guardarTodas(aplicaciones: List<VacunaAplicadaEntity>)

    @Query("DELETE FROM vacunas_aplicadas WHERE id IN (:ids)")
    suspend fun borrar(ids: Collection<String>)
}
