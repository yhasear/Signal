package com.yasir.signal.data.repository

import android.content.Context
import com.yasir.signal.data.local.AgendaTaskEntity
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import com.yasir.signal.data.local.HabitEntity
import com.yasir.signal.data.local.SignalDatabase
import com.yasir.signal.data.remote.FeedParser
import com.yasir.signal.ui.home.SampleHomeData
import com.yasir.signal.ui.model.SignalCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class SignalRepository(context: Context) {
    private val dao = SignalDatabase.getInstance(context).signalDao()
    private val parser = FeedParser()

    val habitsFlow: Flow<List<HabitEntity>> = dao.observeHabits()
    val tasksFlow: Flow<List<AgendaTaskEntity>> = dao.observeTasks()
    val sourcesFlow: Flow<List<FeedSourceEntity>> = dao.observeSources()
    val entriesFlow: Flow<List<FeedEntryEntity>> = dao.observeEntries()

    suspend fun seedDefaultsIfEmpty() = withContext(Dispatchers.IO) {
        if (dao.habitCount() == 0) {
            dao.insertHabits(
                SampleHomeData.initialHabits.map {
                    HabitEntity(it.id, it.title, it.shortLabel, it.progress, it.isCompleted)
                }
            )
        }
        if (dao.taskCount() == 0) {
            dao.insertTasks(
                SampleHomeData.initialTasks.mapIndexed { idx, task ->
                    AgendaTaskEntity(task.id, task.title, task.isCompleted, System.currentTimeMillis() + idx)
                }
            )
        }
        if (dao.sourceCount() == 0) {
            dao.insertSources(
                listOf(
                    FeedSourceEntity(
                        id = "src_openai",
                        name = "OpenAI News",
                        type = "RSS",
                        identifier = "https://openai.com/news/rss.xml",
                        category = SignalCategory.AiTech.name
                    ),
                    FeedSourceEntity(
                        id = "src_tv",
                        name = "TradingView Blog",
                        type = "RSS",
                        identifier = "https://www.tradingview.com/blog/en/feed/",
                        category = SignalCategory.Trading.name
                    ),
                    FeedSourceEntity(
                        id = "src_hn",
                        name = "Hacker News",
                        type = "RSS",
                        identifier = "https://hnrss.org/frontpage",
                        category = SignalCategory.Opps.name
                    ),
                    FeedSourceEntity(
                        id = "src_yt_mentor",
                        name = "Y Combinator",
                        type = "YOUTUBE",
                        identifier = "UCcefcZRL2oaA_uBNeo5UOWg",
                        category = SignalCategory.Mentors.name
                    )
                )
            )
        }
    }

    suspend fun toggleHabit(habit: HabitEntity) = withContext(Dispatchers.IO) {
        val nextDone = !habit.isCompleted
        dao.updateHabit(
            habit.copy(
                isCompleted = nextDone,
                progress = if (nextDone) 1f else 0.45f
            )
        )
    }

    suspend fun toggleTask(task: AgendaTaskEntity) = withContext(Dispatchers.IO) {
        dao.updateTask(task.copy(isCompleted = !task.isCompleted))
    }

    suspend fun addTask(title: String) = withContext(Dispatchers.IO) {
        dao.insertTask(
            AgendaTaskEntity(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                isCompleted = false
            )
        )
    }

    suspend fun addSource(
        name: String,
        type: String,
        identifier: String,
        category: SignalCategory
    ) = withContext(Dispatchers.IO) {
        dao.insertSource(
            FeedSourceEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                type = type,
                identifier = identifier.trim(),
                category = category.name,
                isEnabled = true
            )
        )
    }

    suspend fun toggleSource(source: FeedSourceEntity) = withContext(Dispatchers.IO) {
        dao.updateSource(source.copy(isEnabled = !source.isEnabled))
    }

    suspend fun deleteSource(source: FeedSourceEntity) = withContext(Dispatchers.IO) {
        dao.deleteEntriesForSource(source.id)
        dao.deleteSource(source)
    }

    suspend fun syncAllFeeds(): Int = withContext(Dispatchers.IO) {
        val enabledSources = dao.getEnabledSources()
        var totalInserted = 0
        for (source in enabledSources) {
            val fetched = parser.fetchAndParse(source)
            if (fetched.isNotEmpty()) {
                dao.insertEntries(fetched)
                totalInserted += fetched.size
            }
        }
        totalInserted
    }
}
