package com.petsalud.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MascotaEntity::class, VacunaAplicadaEntity::class],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Conversores::class)
abstract class PetSaludDatabase : RoomDatabase() {
    abstract fun mascotaDao(): MascotaDao
    abstract fun vacunaAplicadaDao(): VacunaAplicadaDao

    companion object {
        const val NOMBRE = "petsalud.db"

        /**
         * Sin migración destructiva: cuando suba la versión habrá una Migration explícita y su
         * prueba, porque aquí viven los datos de salud de las mascotas del usuario.
         */
        fun crear(context: Context): PetSaludDatabase =
            Room.databaseBuilder(context.applicationContext, PetSaludDatabase::class.java, NOMBRE)
                .addMigrations(Migracion1a2, Migracion2a3, Migracion3a4)
                .build()
    }
}

/**
 * Versión 2: se agrega la lápida de borrado a las mascotas. Las que ya existían quedan como no
 * eliminadas. Es `internal` para que la prueba de migración use este mismo objeto.
 */
internal val Migracion1a2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE mascotas ADD COLUMN eliminada INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Versión 3: se agregan la raza y las notas (opcionales). Las mascotas que ya existían quedan con ambos campos en null.
 * Es `internal` para que la prueba de migración use este mismo objeto.
 */
internal val Migracion2a3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE mascotas ADD COLUMN raza TEXT")
        db.execSQL("ALTER TABLE mascotas ADD COLUMN notas TEXT")
    }
}

/**
 * Versión 4: microchip y esterilizada (opcionales), recordatorios por mascota (activos por defecto) y
 * trazabilidad de las vacunas (cuándo se registraron y cuándo se corrigieron). Solo agrega columnas: los
 * datos existentes se conservan. Es `internal` para que la prueba de migración use este mismo objeto.
 */
internal val Migracion3a4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE mascotas ADD COLUMN microchip TEXT")
        db.execSQL("ALTER TABLE mascotas ADD COLUMN esterilizada INTEGER")
        db.execSQL("ALTER TABLE mascotas ADD COLUMN recordatorios INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE vacunas_aplicadas ADD COLUMN creadaEn INTEGER")
        db.execSQL("ALTER TABLE vacunas_aplicadas ADD COLUMN corregidaEn INTEGER")
    }
}
