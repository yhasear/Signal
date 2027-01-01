package com.yasir.signal

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.yasir.signal.ui.components.ObsidianCanvas
import com.yasir.signal.ui.components.SignalBottomBar
import com.yasir.signal.ui.components.SignalDestination
import com.yasir.signal.ui.home.HomeScreen
import com.yasir.signal.ui.home.SampleHomeData
import com.yasir.signal.ui.model.AgendaTask
import com.yasir.signal.ui.screens.ControlRoomPreviewScreen
import com.yasir.signal.ui.screens.IntelFeedPreviewScreen
import java.util.UUID

@Composable
fun SignalApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    var currentTab by remember { mutableStateOf(SignalDestination.Brief) }
    var habits by remember { mutableStateOf(SampleHomeData.initialHabits) }
    var tasks by remember { mutableStateOf(SampleHomeData.initialTasks) }
    val timeBlocks = remember { SampleHomeData.timeBlocks }
    val signals = remember { SampleHomeData.previewSignals }

    ObsidianCanvas {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(durationMillis = 220),
                label = "signalTabCrossfade"
            ) { tab ->
                when (tab) {
                    SignalDestination.Brief -> HomeScreen(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        habits = habits,
                        tasks = tasks,
                        timeBlocks = timeBlocks,
                        signals = signals,
                        onToggleHabit = { id ->
                            habits = habits.map { habit ->
                                if (habit.id == id) {
                                    val nextDone = !habit.isCompleted
                                    habit.copy(
                                        isCompleted = nextDone,
                                        progress = if (nextDone) 1f else 0.45f
                                    )
                                } else habit
                            }
                        },
                        onToggleTask = { id ->
                            tasks = tasks.map { task ->
                                if (task.id == id) task.copy(isCompleted = !task.isCompleted)
                                else task
                            }
                        },
                        onAddTask = { title ->
                            tasks = tasks + AgendaTask(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                isCompleted = false
                            )
                        },
                        onOpenFullBrief = {
                            currentTab = SignalDestination.Intel
                        }
                    )

                    SignalDestination.Intel -> IntelFeedPreviewScreen(
                        signals = signals
                    )

                    SignalDestination.Control -> ControlRoomPreviewScreen(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme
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
