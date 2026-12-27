package com.samuelpart.stickeraudi.data.local.database

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.samuelpart.stickeraudi.domain.model.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "packs")
data class StickerPackEntity(
    @PrimaryKey val id: String, val name: String, val publisher: String,
    val kind: Kind, val tray: String, val version: Long
)

@Entity(
    tableName = "stickers", primaryKeys = ["packId", "position"],
    foreignKeys = [ForeignKey(entity = StickerPackEntity::class, parentColumns = ["id"],
        childColumns = ["packId"], onDelete = ForeignKey.CASCADE)]
)
data class StickerEntity(
    val packId: String, val position: Int, val file: String, val emojis: String,
    @ColumnInfo(defaultValue = "''") val description: String
)

class Converters {
    @TypeConverter fun encode(kind: Kind): String = kind.name
    @TypeConverter fun decode(value: String): Kind = Kind.valueOf(value)
}

data class PackRow(
    @Embedded val pack: StickerPackEntity,
    @Relation(parentColumn = "id", entityColumn = "packId") val items: List<StickerEntity>
) {
    fun model() = with(pack) {
        Pack(id, name, publisher, kind, tray, version, items.sortedBy { it.position }.map {
            Sticker(it.file, it.emojis.split(','), it.description)
        })
    }
}

@Dao
interface PackDao {
    @Transaction @Query("SELECT * FROM packs ORDER BY name, id")
    fun observe(): Flow<List<PackRow>>

    @Transaction @Query("SELECT * FROM packs WHERE :id IS NULL OR id = :id ORDER BY name, id")
    fun read(id: String?): List<PackRow>

    @Query("SELECT version FROM packs WHERE id = :id") fun version(id: String): Long?
    @Query("DELETE FROM packs WHERE id = :id AND version = :version") fun remove(id: String, version: Long): Int
    @Insert fun insertPack(pack: StickerPackEntity)
    @Insert fun insertItems(items: List<StickerEntity>)
}

@Database(entities = [StickerPackEntity::class, StickerEntity::class], version = 2)
@TypeConverters(Converters::class)
abstract class StickerDatabase : RoomDatabase() {
    abstract fun packs(): PackDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stickers ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
