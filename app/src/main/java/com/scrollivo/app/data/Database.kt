package com.scrollivo.app.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions", indices = [Index("startMs")])
data class SessionEntity(
    /** Deterministic "<package>@<startMs>" so re-processing a window upserts instead of duplicating. */
    @PrimaryKey val id: String,
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    val activityClass: String,
    val confidence: String,
    val detectionSource: String,
    val complete: Boolean,
    val interrupted: Boolean,
    val reconstructed: Boolean
) {
    val durationMs: Long get() = endMs - startMs
}

/** Estimated short-video count per local day (ISO yyyy-MM-dd) and platform. Estimates, not measurements. */
@Entity(tableName = "short_counts", primaryKeys = ["dateKey", "platform"])
data class ShortCountEntity(
    val dateKey: String,
    val platform: String,
    val count: Int
)

@Dao
interface SessionDao {
    @Upsert suspend fun upsertAll(items: List<SessionEntity>)

    @Query("SELECT * FROM sessions WHERE endMs > :fromMs AND startMs < :toMs ORDER BY startMs DESC")
    fun observeBetween(fromMs: Long, toMs: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SessionEntity>>

    @Query("DELETE FROM sessions") suspend fun deleteAll()
}

@Dao
abstract class ShortCountDao {
    @Query("SELECT * FROM short_counts WHERE dateKey = :dateKey")
    abstract suspend fun getDay(dateKey: String): List<ShortCountEntity>

    @Query("SELECT count FROM short_counts WHERE dateKey = :dateKey AND platform = :platform")
    abstract suspend fun get(dateKey: String, platform: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun put(entity: ShortCountEntity)

    /** Read-modify-write inside one transaction (SQLite upsert syntax isn't available on all supported APIs). */
    @Transaction
    open suspend fun add(dateKey: String, platform: String, n: Int) {
        put(ShortCountEntity(dateKey, platform, (get(dateKey, platform) ?: 0) + n))
    }

    @Query("SELECT * FROM short_counts WHERE dateKey = :dateKey")
    abstract fun observeDay(dateKey: String): Flow<List<ShortCountEntity>>

    @Query("SELECT * FROM short_counts WHERE dateKey >= :fromKey")
    abstract fun observeSince(fromKey: String): Flow<List<ShortCountEntity>>

    @Query("SELECT * FROM short_counts WHERE dateKey >= :fromKey AND dateKey <= :toKey")
    abstract fun observeBetween(fromKey: String, toKey: String): Flow<List<ShortCountEntity>>

    @Query("DELETE FROM short_counts") abstract suspend fun deleteAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `short_counts` (`dateKey` TEXT NOT NULL, `platform` TEXT NOT NULL, " +
                "`count` INTEGER NOT NULL, PRIMARY KEY(`dateKey`, `platform`))"
        )
    }
}

@Database(entities = [SessionEntity::class, ShortCountEntity::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun countDao(): ShortCountDao
}
