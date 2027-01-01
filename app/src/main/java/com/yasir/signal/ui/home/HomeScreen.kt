package com.yasir.signal.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yasir.signal.ui.components.GlassCard
import com.yasir.signal.ui.components.SignalPill
import com.yasir.signal.ui.components.glassSurface
import com.yasir.signal.ui.components.signalHapticTick
import com.yasir.signal.ui.model.AgendaTask
import com.yasir.signal.ui.model.HabitItem
import com.yasir.signal.ui.model.SignalUpdate
import com.yasir.signal.ui.model.TimeBlock
import com.yasir.signal.ui.screens.openInChromeCustomTab
import com.yasir.signal.ui.theme.SignalTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    greeting: String = "Good morning, Yasir.",
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    habits: List<HabitItem>,
    tasks: List<AgendaTask>,
    timeBlocks: List<TimeBlock>,
    signals: List<SignalUpdate>,
    onToggleHabit: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onOpenFullBrief: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SignalTheme.colors
    val view = LocalView.current
    val context = LocalContext.current
    var showAddTaskSheet by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val dateHeader = remember(today) {
        val formatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
        "${today.format(formatter).uppercase()}  •  DAY ${today.dayOfYear} / ${today.lengthOfYear()}"
    }
    val completedHabits = habits.count { it.isCompleted }
    val completionRatio by animateFloatAsState(
        targetValue = if (habits.isEmpty()) 0f else completedHabits.toFloat() / habits.size.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ritualRatio"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // 1. Ultra-Clean Header + Monochrome Theme Switch
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateHeader,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Glass Light/Dark Switch
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .glassSurface(shape = CircleShape)
                        .clickable {
                            view.signalHapticTick()
                            onToggleTheme()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Switch Theme",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. Daily Rituals (Monochrome Progress Bar + Tactile Rings)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY RITUALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                        Text(
                            text = "$completedHabits OF ${habits.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                    }

                    // Hairline Monochrome Progress Track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(colors.subtleFill)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(completionRatio)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(habits, key = { it.id }) { habit ->
                        HabitRingCard(
                            habit = habit,
                            onClick = { onToggleHabit(habit.id) }
                        )
                    }
                }
            }
        }

        // 3. Today's Agenda (Bento Glass Card)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TODAY'S AGENDA",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    AddGlassButton(onClick = { showAddTaskSheet = true })
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "NON-NEGOTIABLES",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                            tasks.forEach { task ->
                                AgendaTaskRow(
                                    task = task,
                                    onToggle = { onToggleTask(task.id) }
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = colors.border)

                        Text(
                            text = "FOCUSED BLOCKS",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            timeBlocks.forEach { block ->
                                TimeBlockRow(block = block)
                            }
                        }
                    }
                }
            }
        }

        // 4. Daily Signal Preview
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAILY SIGNAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Text(
                        text = "${signals.size} CURATED",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    signals.forEach { item ->
                        SignalPreviewCard(
                            item = item,
                            onClick = { openInChromeCustomTab(context, item.url) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // High-Contrast Inverted Monochrome CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.accent)
                        .clickable {
                            view.signalHapticTick()
                            onOpenFullBrief()
                        }
                        .padding(horizontal = 20.dp, vertical = 15.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "View full brief",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "View full brief",
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAddTaskSheet) {
        AddAgendaTaskSheet(
            onDismiss = { showAddTaskSheet = false },
            onAdd = { title ->
                onAddTask(title)
                showAddTaskSheet = false
            }
        )
    }
}

@Composable
private fun HabitRingCard(
    habit: HabitItem,
    onClick: () -> Unit
) {
    val colors = SignalTheme.colors
    val targetSweep = if (habit.isCompleted) 360f else (habit.progress.coerceIn(0.08f, 0.92f) * 360f)
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "habitSweep"
    )
    val ringColor by animateColorAsState(
        targetValue = if (habit.isCompleted) colors.accent else colors.textSecondary,
        label = "habitRingColor"
    )

    GlassCard(
        modifier = Modifier.width(88.dp),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = colors.border,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        style = stroke
                    )
                }
                if (habit.isCompleted) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Completed",
                            tint = colors.onAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else {
                    Text(
                        text = "${(habit.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Text(
                text = habit.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (habit.isCompleted) colors.textPrimary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AgendaTaskRow(
    task: AgendaTask,
    onToggle: () -> Unit
) {
    val colors = SignalTheme.colors
    val view = LocalView.current
    val checkAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) 1f else 0f,
        label = "checkAlpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) 0.42f else 1f,
        label = "taskTextAlpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                view.signalHapticTick()
                onToggle()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (task.isCompleted) colors.accent else Color.Transparent)
                .border(
                    width = 1.25.dp,
                    color = if (task.isCompleted) colors.accent else colors.textMuted,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { alpha = checkAlpha }
            )
        }

        Text(
            text = task.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = colors.textPrimary.copy(alpha = textAlpha),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimeBlockRow(block: TimeBlock) {
    val colors = SignalTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = block.startTime,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.width(44.dp)
        )
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.75f))
        )
        Text(
            text = block.title,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = block.duration,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted
        )
    }
}

@Composable
private fun SignalPreviewCard(
    item: SignalUpdate,
    onClick: () -> Unit
) {
    val colors = SignalTheme.colors

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignalPill(text = item.source, accentColor = colors.accent)
                Text(
                    text = item.timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }

            Text(
                text = item.headline,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.preview,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddGlassButton(onClick: () -> Unit) {
    val colors = SignalTheme.colors
    val view = LocalView.current

    Row(
        modifier = Modifier
            .glassSurface(shape = CircleShape, containerColor = colors.subtleFill)
            .clickable {
                view.signalHapticTick()
                onClick()
            }
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add task",
            tint = colors.accent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "ADD",
            style = MaterialTheme.typography.labelSmall,
            color = colors.accent
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAgendaTaskSheet(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    val colors = SignalTheme.colors
    var draft by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassElevated,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "NEW NON-NEGOTIABLE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = "What must get done today?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (draft.isNotBlank()) onAdd(draft.trim())
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (draft.isNotBlank()) colors.accent else colors.subtleFill)
                    .clickable(enabled = draft.isNotBlank()) { onAdd(draft.trim()) }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Add to Today's Agenda",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (draft.isNotBlank()) colors.onAccent else colors.textMuted
                )
            }
        }
    }
}
