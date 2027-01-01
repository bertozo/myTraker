package com.mytraker.app

import android.app.AlarmManager
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mytraker.app.backup.Backup
import com.mytraker.app.data.Db
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.data.Repository
import java.time.LocalDate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Uses an in-memory database, so it never touches the app's real data. */
@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, Db::class.java).build()
    private val repo = Repository(context, db.dao())
    private val today = LocalDate.now()
    private fun habit(type: HabitType = HabitType.COUNT) = Habit(name = "x", type = type, color = 1, target = 8, startedAt = 1)

    @After fun close() = db.close()

    @Test fun quickTapsAreAllCounted() = runBlocking {
        val id = repo.save(habit())
        List(50) { async { repo.add(id, today, 1) } }.awaitAll()
        assertEquals(50, repo.load(id)!!.value(today))
        repo.add(id, today, -60)
        assertEquals(0, repo.load(id)!!.value(today))
    }

    @Test fun editingKeepsHistory() = runBlocking {
        val id = repo.save(habit())
        repo.add(id, today, 3)
        repo.save(repo.load(id)!!.habit.copy(name = "y", target = 2))
        assertEquals(3, repo.load(id)!!.value(today))
    }

    @Test fun deletingRemovesHistory() = runBlocking {
        val id = repo.save(habit())
        repo.add(id, today, 3); repo.relapse(id, 5)
        repo.delete(id)
        assertNull(repo.load(id))
        assertTrue(repo.export().let { it.entries.isEmpty() && it.relapses.isEmpty() })
    }

    @Test fun restoreBringsEverythingBack() = runBlocking {
        val id = repo.save(habit()); repo.add(id, today, 3)
        val q = repo.save(habit(HabitType.QUIT)); repo.relapse(q, 77)
        val saved = Backup.decode(repo.export().encode())
        repo.delete(id); repo.save(habit())
        repo.restore(saved)
        val now = repo.export()
        assertEquals(saved.habits, now.habits)
        assertEquals(saved.entries, now.entries)
        assertEquals(saved.relapses, now.relapses)
    }

    @Test fun exactAlarmsAreAllowed() {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            assertTrue(context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        }
    }
}
