package com.yasir.signal.data.repository

import android.content.Context
import com.yasir.signal.data.local.AgendaTaskEntity
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import com.yasir.signal.data.local.HabitEntity
import com.yasir.signal.data.local.SignalDatabase
import com.yasir.signal.data.local.TimeBlockEntity
import com.yasir.signal.data.remote.FeedParser
import com.yasir.signal.ui.home.SampleHomeData
import com.yasir.signal.ui.model.SignalCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class SignalRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = SignalDatabase.getInstance(appContext).signalDao()
    private val parser = FeedParser()

    val habitsFlow: Flow<List<HabitEntity>> = dao.observeHabits()
    val tasksFlow: Flow<List<AgendaTaskEntity>> = dao.observeTasks()
    val timeBlocksFlow: Flow<List<TimeBlockEntity>> = dao.observeTimeBlocks()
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
        if (dao.timeBlockCount() == 0) {
            dao.insertTimeBlocks(
                SampleHomeData.timeBlocks.map {
                    TimeBlockEntity(it.id, it.startTime, it.title, it.duration, it.category.name)
                }
            )
        }
        if (dao.sourceCount() == 0) {
            dao.insertSources(
                listOf(
                    // 1. AI & Tech — Official RSS + X Handles
                    FeedSourceEntity("ai_rss_openai", "OpenAI News", "RSS", "https://openai.com/news/rss.xml", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_rss_deepmind", "Google DeepMind Blog", "RSS", "https://deepmind.google/blog/rss.xml", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_rss_google", "Google AI Blog", "RSS", "https://blog.google/technology/ai/rss/", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_deepmind", "Google DeepMind", "X", "GoogleDeepMind", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_gemini", "Gemini", "X", "GeminiApp", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_openai", "OpenAI", "X", "OpenAI", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_chatgpt", "ChatGPT", "X", "ChatGPTapp", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_claude", "Claude", "X", "claudeai", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_anthropic", "Anthropic", "X", "AnthropicAI", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_grok", "Grok", "X", "grok", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_xai", "xAI", "X", "xai", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_kimi", "Kimi AI", "X", "Kimi_Moonshot", SignalCategory.AiTech.name),
                    FeedSourceEntity("ai_deepseek", "DeepSeek", "X", "deepseek_ai", SignalCategory.AiTech.name),

                    // 2. Mentors — X Handles
                    FeedSourceEntity("mentor_x_gx", "GxTradez", "X", "Gxtradez", SignalCategory.Mentors.name),
                    FeedSourceEntity("mentor_x_erik", "Erik", "X", "erik", SignalCategory.Mentors.name),
                    FeedSourceEntity("mentor_x_splash", "SplashTradez", "X", "splashtradez", SignalCategory.Mentors.name),

                    // 3. Mentors — YouTube Long-Form Only (Auto-resolved to UULF)
                    FeedSourceEntity("mentor_yt_gx", "GxTradez", "YOUTUBE", "@GxTradez", SignalCategory.Mentors.name),
                    FeedSourceEntity("mentor_yt_erik", "Erik Trades", "YOUTUBE", "@eriktrades9", SignalCategory.Mentors.name),
                    FeedSourceEntity("mentor_yt_kaizen", "KaizenTradez", "YOUTUBE", "@kaizentradez", SignalCategory.Mentors.name),
                    FeedSourceEntity("mentor_yt_ttrades", "TTrades", "YOUTUBE", "@TTrades_edu", SignalCategory.Mentors.name),

                    // 4. Trading Tools — Official RSS + X Handles
                    FeedSourceEntity("tool_rss_tv", "TradingView Blog", "RSS", "https://www.tradingview.com/blog/en/feed/", SignalCategory.Trading.name),
                    FeedSourceEntity("tool_openmarket", "OpenMarket", "X", "openmarket_xyz", SignalCategory.Trading.name),
                    FeedSourceEntity("tool_freechart", "The Free Chart", "X", "thefreechart", SignalCategory.Trading.name),
                    FeedSourceEntity("tool_tradingview", "TradingView", "X", "tradingview", SignalCategory.Trading.name)
                )
            )
        }
        resetDailyProgressIfNewDay()
    }

    suspend fun resetDailyProgressIfNewDay() = withContext(Dispatchers.IO) {
        val prefs = appContext.getSharedPreferences("signal_daily_state", Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        val lastDate = prefs.getString("last_active_date", null)
        if (lastDate != null && lastDate != today) {
            dao.resetAllHabits()
            dao.resetAllTasks()
        }
        if (lastDate != today) {
            prefs.edit().putString("last_active_date", today).apply()
        }
    }

    // Habits
    suspend fun toggleHabit(habit: HabitEntity) = withContext(Dispatchers.IO) {
        val nextDone = !habit.isCompleted
        dao.updateHabit(
            habit.copy(
                isCompleted = nextDone,
                progress = if (nextDone) 1f else 0f
            )
        )
    }

    suspend fun addHabit(title: String, shortLabel: String) = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanShort = shortLabel.trim().ifBlank { cleanTitle.take(10) }
        dao.insertHabit(
            HabitEntity(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                shortLabel = cleanShort,
                progress = 0.0f,
                isCompleted = false
            )
        )
    }

    suspend fun updateHabitDetails(habit: HabitEntity, title: String, shortLabel: String) = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanShort = shortLabel.trim().ifBlank { cleanTitle.take(10) }
        dao.updateHabit(habit.copy(title = cleanTitle, shortLabel = cleanShort))
    }

    suspend fun deleteHabit(habit: HabitEntity) = withContext(Dispatchers.IO) {
        dao.deleteHabit(habit)
    }

    // Agenda Tasks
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

    // Time Blocks
    suspend fun addTimeBlock(
        startTime: String,
        title: String,
        duration: String,
        category: SignalCategory
    ) = withContext(Dispatchers.IO) {
        dao.insertTimeBlock(
            TimeBlockEntity(
                id = UUID.randomUUID().toString(),
                startTime = startTime.trim(),
                title = title.trim(),
                duration = duration.trim(),
                category = category.name
            )
        )
    }

    suspend fun updateTimeBlock(
        block: TimeBlockEntity,
        startTime: String,
        title: String,
        duration: String,
        category: SignalCategory
    ) = withContext(Dispatchers.IO) {
        dao.updateTimeBlock(
            block.copy(
                startTime = startTime.trim(),
                title = title.trim(),
                duration = duration.trim(),
                category = category.name
            )
        )
    }

    suspend fun deleteTimeBlock(block: TimeBlockEntity) = withContext(Dispatchers.IO) {
        dao.deleteTimeBlock(block)
    }

    // Feed Sources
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
        val (xSources, otherSources) = enabledSources.partition {
            it.type.equals("X", ignoreCase = true) || it.type.equals("X_MENTOR", ignoreCase = true)
        }

        // Fetch RSS & YouTube in parallel, while pacing X requests to avoid 429 burst limits
        val results = coroutineScope {
            val otherDeferred = otherSources.map { source ->
                async { source to parser.fetchAndParse(source) }
            }
            val xDeferred = async {
                xSources.mapIndexed { index, source ->
                    if (index > 0) delay(450L)
                    source to parser.fetchAndParse(source)
                }
            }
            otherDeferred.awaitAll() + xDeferred.await()
        }

        val allEntries = mutableListOf<FeedEntryEntity>()
        for ((source, result) in results) {
            if (result.entries.isNotEmpty()) {
                allEntries += result.entries
                dao.updateSourceSyncStatus(source.id, "OK")
            } else {
                val status = if (result.httpCode != null) {
                    "Failed to update (HTTP ${result.httpCode})"
                } else {
                    "Failed to update"
                }
                dao.updateSourceSyncStatus(source.id, status)
            }
        }

        if (allEntries.isNotEmpty()) {
            dao.insertEntries(allEntries)
        }
        allEntries.size
    }
}
