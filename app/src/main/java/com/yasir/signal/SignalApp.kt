package com.yasir.signal

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.yasir.signal.ui.SignalViewModel
import com.yasir.signal.ui.components.ObsidianCanvas
import com.yasir.signal.ui.components.SignalBottomBar
import com.yasir.signal.ui.components.SignalDestination
import com.yasir.signal.ui.home.HomeScreen
import com.yasir.signal.ui.home.SampleHomeData
import com.yasir.signal.ui.model.AgendaTask
import com.yasir.signal.ui.model.HabitItem
import com.yasir.signal.ui.model.SignalCategory
import com.yasir.signal.ui.model.SignalUpdate
import com.yasir.signal.ui.model.TimeBlock
import com.yasir.signal.ui.screens.ControlRoomScreen
import com.yasir.signal.ui.screens.IntelFeedScreen
import com.yasir.signal.ui.screens.formatRelativeTime

@Composable
fun SignalApp(viewModel: SignalViewModel) {
    var currentTab by remember { mutableStateOf(SignalDestination.Brief) }

    val prefs by viewModel.userPrefs.collectAsState()
    val habitEntities by viewModel.habits.collectAsState()
    val taskEntities by viewModel.tasks.collectAsState()
    val timeBlockEntities by viewModel.timeBlocks.collectAsState()
    val sourceEntities by viewModel.sources.collectAsState()
    val entryEntities by viewModel.feedEntries.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    val habits = remember(habitEntities) {
        habitEntities.map { HabitItem(it.id, it.title, it.shortLabel, it.progress, it.isCompleted) }
    }
    val tasks = remember(taskEntities) {
        taskEntities.map { AgendaTask(it.id, it.title, it.isCompleted) }
    }
    val timeBlocks = remember(timeBlockEntities) {
        timeBlockEntities.map { entity ->
            val cat = runCatching { SignalCategory.valueOf(entity.category) }.getOrDefault(SignalCategory.AiTech)
            TimeBlock(entity.id, entity.startTime, entity.title, entity.duration, cat)
        }
    }
    val previewSignals = remember(entryEntities) {
        if (entryEntities.isEmpty()) {
            SampleHomeData.previewSignals
        } else {
            entryEntities.take(4).map { entry ->
                val cat = runCatching { SignalCategory.valueOf(entry.category) }.getOrDefault(SignalCategory.AiTech)
                SignalUpdate(
                    id = entry.id,
                    source = entry.sourceName,
                    category = cat,
                    timestamp = formatRelativeTime(entry.publishedAt),
                    headline = entry.headline,
                    preview = entry.preview,
                    url = entry.url
                )
            }
        }
    }

    ObsidianCanvas {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(durationMillis = 220),
                label = "signalTabCrossfade"
            ) { tab ->
                when (tab) {
                    SignalDestination.Brief -> HomeScreen(
                        greeting = prefs.greeting,
                        isDarkTheme = prefs.isDarkTheme,
                        onToggleTheme = { viewModel.toggleTheme() },
                        habits = habits,
                        tasks = tasks,
                        timeBlocks = timeBlocks,
                        signals = previewSignals,
                        onToggleHabit = { id ->
                            habitEntities.find { it.id == id }?.let { viewModel.toggleHabit(it) }
                        },
                        onAddHabit = { title, shortLabel ->
                            viewModel.addHabit(title, shortLabel)
                        },
                        onUpdateHabit = { id, title, shortLabel ->
                            habitEntities.find { it.id == id }?.let {
                                viewModel.updateHabitDetails(it, title, shortLabel)
                            }
                        },
                        onDeleteHabit = { id ->
                            habitEntities.find { it.id == id }?.let { viewModel.deleteHabit(it) }
                        },
                        onToggleTask = { id ->
                            taskEntities.find { it.id == id }?.let { viewModel.toggleTask(it) }
                        },
                        onAddTask = { title -> viewModel.addTask(title) },
                        onAddTimeBlock = { start, title, duration, cat ->
                            viewModel.addTimeBlock(start, title, duration, cat)
                        },
                        onUpdateTimeBlock = { id, start, title, duration, cat ->
                            timeBlockEntities.find { it.id == id }?.let {
                                viewModel.updateTimeBlock(it, start, title, duration, cat)
                            }
                        },
                        onDeleteTimeBlock = { id ->
                            timeBlockEntities.find { it.id == id }?.let { viewModel.deleteTimeBlock(it) }
                        },
                        onOpenFullBrief = { currentTab = SignalDestination.Intel }
                    )

                    SignalDestination.Intel -> IntelFeedScreen(
                        entries = entryEntities,
                        isSyncing = isSyncing,
                        onRefresh = { viewModel.syncFeeds() }
                    )

                    SignalDestination.Control -> ControlRoomScreen(
                        prefs = prefs,
                        sources = sourceEntities,
                        onToggleTheme = { viewModel.toggleTheme() },
                        onToggleAlarm = { viewModel.toggleMorningAlarm() },
                        onCycleWakeTime = {
                            val nextHour = if (prefs.wakeHour >= 9) 5 else prefs.wakeHour + 1
                            viewModel.updateWakeTime(nextHour, prefs.wakeMinute)
                        },
                        onUpdateGreeting = { viewModel.updateGreeting(it) },
                        onAddSource = { name, type, id, cat -> viewModel.addSource(name, type, id, cat) },
                        onToggleSource = { viewModel.toggleSource(it) },
                        onDeleteSource = { viewModel.deleteSource(it) }
                    )
                }
            }

            SignalBottomBar(
                current = currentTab,
                onSelect = { currentTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
