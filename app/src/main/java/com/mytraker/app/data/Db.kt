package com.mytraker.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

enum class HabitType { COUNT, DURATION, QUIT }
enum class Period { DAY, WEEK }

@Serializable
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: HabitType,
    /** ARGB */
    val color: Int,
    /** Goal per [period]; minutes when [type] is DURATION; unused for QUIT. */
    val target: Int = 1,
    val unit: String = "times",
    /** How much one tap adds. */
    val step: Int = 1,
    val period: Period = Period.DAY,
    /** When tracking began; for QUIT, when the person quit. Epoch millis. */
    val startedAt: Long,
    /** Minutes after midnight, or null for no reminder. */
    val reminderMinute: Int? = null,
    val archived: Boolean = false,
)

@Serializable
@Entity(
    tableName = "entries",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
)
data class Entry(val habitId: Long, /** LocalDate.toEpochDay() */ val day: Long, val value: Int)

@Serializable
@Entity(
    tableName = "relapses",
    foreignKeys = [ForeignKey(Habit::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("habitId")],
)
data class Relapse(@PrimaryKey(autoGenerate = true) val id: Long = 0, val habitId: Long, val at: Long)

@Dao
abstract class HabitDao {
    @Query("SELECT * FROM habits ORDER BY id") abstract fun habitsFlow(): Flow<List<Habit>>
    @Query("SELECT * FROM entries") abstract fun entriesFlow(): Flow<List<Entry>>
    @Query("SELECT * FROM relapses") abstract fun relapsesFlow(): Flow<List<Relapse>>

    @Query("SELECT * FROM habits ORDER BY id") abstract suspend fun habits(): List<Habit>
    @Query("SELECT * FROM entries") abstract suspend fun entries(): List<Entry>
    @Query("SELECT * FROM relapses") abstract suspend fun relapses(): List<Relapse>
    @Query("SELECT * FROM habits WHERE id = :id") abstract suspend fun habit(id: Long): Habit?
    @Query("SELECT * FROM entries WHERE habitId = :id") abstract suspend fun entriesOf(id: Long): List<Entry>
    @Query("SELECT * FROM relapses WHERE habitId = :id") abstract suspend fun relapsesOf(id: Long): List<Relapse>

    @Insert abstract suspend fun insert(habit: Habit): Long
    @Update abstract suspend fun update(habit: Habit)
    @Query("DELETE FROM habits WHERE id = :id") abstract suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun put(entry: Entry)
    @Query("DELETE FROM entries WHERE habitId = :id AND day = :day") abstract suspend fun clear(id: Long, day: Long)
    @Query("SELECT value FROM entries WHERE habitId = :id AND day = :day") abstract suspend fun value(id: Long, day: Long): Int?

    @Insert abstract suspend fun insert(relapse: Relapse): Long
    @Query("DELETE FROM relapses WHERE id = :id") abstract suspend fun deleteRelapse(id: Long)

    @Query("DELETE FROM habits") abstract suspend fun deleteAll()
    @Insert abstract suspend fun insertHabits(all: List<Habit>)
    @Insert abstract suspend fun insertEntries(all: List<Entry>)
    @Insert abstract suspend fun insertRelapses(all: List<Relapse>)

    @Transaction
    open suspend fun set(id: Long, day: Long, value: Int) {
        if (value <= 0) clear(id, day) else put(Entry(id, day, value))
    }

    /** Read and write in one transaction, so quick taps never lose a step. */
    @Transaction
    open suspend fun add(id: Long, day: Long, delta: Int) = set(id, day, (value(id, day) ?: 0) + delta)

    @Transaction
    open suspend fun snapshot() = Triple(habits(), entries(), relapses())

    @Transaction
    open suspend fun replaceAll(h: List<Habit>, e: List<Entry>, r: List<Relapse>) {
        deleteAll()
        insertHabits(h); insertEntries(e); insertRelapses(r)
    }
}

@Database(entities = [Habit::class, Entry::class, Relapse::class], version = 1)
abstract class Db : RoomDatabase() {
    abstract fun dao(): HabitDao
}
