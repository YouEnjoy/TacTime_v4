package fr.tactime.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

object ActivityType {
    const val CHRONO = "CHRONO"
    const val TIMER = "TIMER"
    const val INTERVALS = "INTERVALS"

    fun label(type: String): String = when (type) {
        CHRONO -> "Chrono"
        TIMER -> "Minuteur"
        INTERVALS -> "Intervalles"
        else -> type
    }
}

/** Une séance enregistrée. Les tours sont sérialisés (LapCodec) ; params/result sont des textes lisibles. */
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val startedAt: Long,          // heure murale (ms epoch) du début
    val durationMs: Long,
    val laps: String = "",
    val params: String = "",
    val result: String = ""
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE id = :id")
    fun observeById(id: Long): Flow<HistoryEntity?>

    @Insert
    suspend fun insert(entry: HistoryEntity): Long

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}

/**
 * Migrations Room. Toute modification de HistoryEntity DOIT incrémenter `version` de AppDatabase et ajouter ici
 * une Migration(ancienne, nouvelle) ; sinon l'appli plante au démarrage chez les utilisateurs existants.
 * Les schémas exportés (app/schemas/) doivent être versionnés dans git pour pouvoir écrire et tester ces migrations.
 */
object Migrations {
    val ALL: Array<Migration> = emptyArray()
}
