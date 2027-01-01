package com.yasir.signal.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yasir.signal.alarm.MorningAlarmScheduler
import com.yasir.signal.data.local.AgendaTaskEntity
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import com.yasir.signal.data.local.HabitEntity
import com.yasir.signal.data.local.SignalPreferences
import com.yasir.signal.data.local.TimeBlockEntity
import com.yasir.signal.data.local.UserPrefs
import com.yasir.signal.data.repository.SignalRepository
import com.yasir.signal.ui.components.SignalImageLoader
import com.yasir.signal.ui.model.SignalCategory
import com.yasir.signal.worker.FeedSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SignalViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = SignalRepository(application)
    private val prefs = SignalPreferences(application)

    val userPrefs: StateFlow<UserPrefs> = prefs.prefsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserPrefs()
    )

    val habits: StateFlow<List<HabitEntity>> = repo.habitsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val tasks: StateFlow<List<AgendaTaskEntity>> = repo.tasksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val timeBlocks: StateFlow<List<TimeBlockEntity>> = repo.timeBlocksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val sources: StateFlow<List<FeedSourceEntity>> = repo.sourcesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val feedEntries: StateFlow<List<FeedEntryEntity>> = repo.entriesFlow
        .onEach { entries ->
            val thumbs = entries.mapNotNull { it.thumbnailUrl }.filter { it.isNotBlank() }
            if (thumbs.isNotEmpty()) {
                SignalImageLoader.preload(getApplication(), thumbs)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    init {
        viewModelScope.launch {
            repo.seedDefaultsIfEmpty()
            FeedSyncWorker.schedule(getApplication())
            syncFeeds()
        }
    }

    fun syncFeeds() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            runCatching { repo.syncAllFeeds() }
            _isSyncing.value = false
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!userPrefs.value.isDarkTheme)
        }
    }

    fun updateGreeting(greeting: String) {
        viewModelScope.launch {
            prefs.setGreeting(greeting)
        }
    }

    fun updateWakeTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            prefs.setWakeTime(hour, minute)
            MorningAlarmScheduler.scheduleDaily(
                context = getApplication(),
                hour = hour,
                minute = minute,
                enabled = userPrefs.value.morningAlarmEnabled
            )
        }
    }

    fun toggleMorningAlarm() {
        viewModelScope.launch {
            val next = !userPrefs.value.morningAlarmEnabled
            prefs.setAlarmEnabled(next)
            MorningAlarmScheduler.scheduleDaily(
                context = getApplication(),
                hour = userPrefs.value.wakeHour,
                minute = userPrefs.value.wakeMinute,
                enabled = next
            )
        }
    }

    // Habits
    fun toggleHabit(habit: HabitEntity) {
        viewModelScope.launch { repo.toggleHabit(habit) }
    }

    fun addHabit(title: String, shortLabel: String) {
        viewModelScope.launch { repo.addHabit(title, shortLabel) }
    }

    fun updateHabitDetails(habit: HabitEntity, title: String, shortLabel: String) {
        viewModelScope.launch { repo.updateHabitDetails(habit, title, shortLabel) }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch { repo.deleteHabit(habit) }
    }

    // Agenda Tasks
    fun toggleTask(task: AgendaTaskEntity) {
        viewModelScope.launch { repo.toggleTask(task) }
    }

    fun addTask(title: String) {
        viewModelScope.launch { repo.addTask(title) }
    }

    // Time Blocks
    fun addTimeBlock(startTime: String, title: String, duration: String, category: SignalCategory) {
        viewModelScope.launch { repo.addTimeBlock(startTime, title, duration, category) }
    }

    fun updateTimeBlock(
        block: TimeBlockEntity,
        startTime: String,
        title: String,
        duration: String,
        category: SignalCategory
    ) {
        viewModelScope.launch { repo.updateTimeBlock(block, startTime, title, duration, category) }
    }

    fun deleteTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch { repo.deleteTimeBlock(block) }
    }

    // Feed Sources
    fun addSource(name: String, type: String, identifier: String, category: SignalCategory) {
        viewModelScope.launch {
            repo.addSource(name, type, identifier, category)
            syncFeeds()
        }
    }

    fun toggleSource(source: FeedSourceEntity) {
        viewModelScope.launch { repo.toggleSource(source) }
    }

    fun deleteSource(source: FeedSourceEntity) {
        viewModelScope.launch { repo.deleteSource(source) }
    }
}
