package com.yasir.signal.ui.screens

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import com.yasir.signal.data.local.UserPrefs
import com.yasir.signal.ui.components.GlassCard
import com.yasir.signal.ui.components.IntelImage
import com.yasir.signal.ui.components.SignalPill
import com.yasir.signal.ui.components.glassSurface
import com.yasir.signal.ui.components.signalHapticTick
import com.yasir.signal.ui.model.SignalCategory
import com.yasir.signal.ui.theme.SignalTheme
import java.util.Locale
import java.util.concurrent.TimeUnit

fun openInChromeCustomTab(context: Context, url: String) {
    runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, Uri.parse(url))
    }
}

fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    return when {
        mins < 1 -> "now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> "${hours}h ago"
        else -> "${days}d ago"
    }
}

private fun formatSourceSubtitle(source: FeedSourceEntity): String {
    val platform = when (source.type.uppercase()) {
        "YOUTUBE" -> "YouTube"
        "X", "X_MENTOR" -> "X"
        else -> "RSS"
    }
    val categoryLabel = SignalCategory.entries
        .firstOrNull { it.name == source.category }
        ?.label ?: source.category
    val handle = if (platform == "X" && !source.identifier.startsWith("@")) {
        "@${source.identifier}"
    } else {
        source.identifier
    }
    return "$platform • $handle • $categoryLabel"
}

private fun extractDisplayName(savedGreeting: String): String {
    return savedGreeting
        .replace(Regex("^(Good\\s+(morning|afternoon|evening)[,\\s]*)", RegexOption.IGNORE_CASE), "")
        .trim()
        .trimEnd('.')
        .ifBlank { "Yasir" }
}

@Composable
fun IntelFeedScreen(
    entries: List<FeedEntryEntity>,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SignalTheme.colors
    val view = LocalView.current
    val context = LocalContext.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var selectedCategory by remember { mutableStateOf(SignalCategory.All) }

    val filtered = remember(entries, selectedCategory) {
        if (selectedCategory == SignalCategory.All) entries
        else entries.filter { it.category == selectedCategory.name }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 108.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSyncing) "SYNCING FEEDS..." else "CURATED STREAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Intel Feed",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .glassSurface(shape = CircleShape)
                        .clickable {
                            view.signalHapticTick()
                            onRefresh()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync Feeds",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignalCategory.entries.forEach { category ->
                    val active = category == selectedCategory
                    val textColor by animateColorAsState(
                        targetValue = if (active) colors.onAccent else colors.textSecondary,
                        label = "segText"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .then(
                                if (active) Modifier.background(colors.accent)
                                else Modifier.glassSurface(
                                    shape = CircleShape,
                                    containerColor = colors.subtleFill
                                )
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                view.signalHapticTick()
                                selectedCategory = category
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = if (isSyncing) "Fetching live updates from your sources..." else "No cached items yet. Tap refresh or add sources in Control Room.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                var expanded by remember(item.id) { mutableStateOf(false) }
                IntelCard(
                    item = item,
                    expanded = expanded,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    onToggleExpand = { expanded = !expanded },
                    onOpenExternal = { openInChromeCustomTab(context, item.url) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
fun IntelCard(
    item: FeedEntryEntity,
    expanded: Boolean,
    maxLines: Int = if (expanded) Int.MAX_VALUE else 2,
    onToggleExpand: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SignalTheme.colors
    val view = LocalView.current
    val isYouTube = remember(item.url) {
        item.url.contains("youtube.com", ignoreCase = true) ||
            item.url.contains("youtu.be", ignoreCase = true)
    }
    val hasDescription = !isYouTube && item.preview.isNotBlank()

    GlassCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        onClick = {
            if (isYouTube || !hasDescription) onOpenExternal() else onToggleExpand()
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SignalPill(
                            text = item.sourceName,
                            accentColor = colors.accent,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val relTime = formatRelativeTime(item.publishedAt)
                        if (relTime.isNotEmpty()) {
                            Text(
                                text = relTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Text(
                        text = item.headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = if (expanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!item.thumbnailUrl.isNullOrBlank()) {
                    IntelImage(
                        url = item.thumbnailUrl,
                        contentDescription = item.headline,
                        modifier = Modifier
                            .width(104.dp)
                            .aspectRatio(16f / 9f)
                    )
                }
            }

            if (hasDescription) {
                AnimatedContent(
                    targetState = expanded,
                    label = "intelCardExpand"
                ) { isExpanded ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = item.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = if (isExpanded) Int.MAX_VALUE else maxLines,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = if (isExpanded) "Show less" else "Read more",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            modifier = Modifier.clickable {
                                view.signalHapticTick()
                                onToggleExpand()
                            }
                        )
                    }
                }
            } else if (isYouTube) {
                WatchVideoLink(
                    onClick = {
                        view.signalHapticTick()
                        onOpenExternal()
                    }
                )
            }
        }
    }
}

@Composable
private fun WatchVideoLink(onClick: () -> Unit) {
    val colors = SignalTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = "Watch video",
            style = MaterialTheme.typography.labelSmall,
            color = colors.accent
        )
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Watch video",
            tint = colors.accent,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlRoomScreen(
    prefs: UserPrefs,
    sources: List<FeedSourceEntity>,
    onToggleTheme: () -> Unit,
    onToggleAlarm: () -> Unit,
    onCycleWakeTime: () -> Unit,
    onUpdateGreeting: (String) -> Unit,
    onAddSource: (String, String, String, SignalCategory) -> Unit,
    onToggleSource: (FeedSourceEntity) -> Unit,
    onDeleteSource: (FeedSourceEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SignalTheme.colors
    val view = LocalView.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showAddSourceSheet by remember { mutableStateOf(false) }
    var nameDraft by remember(prefs.greeting) { mutableStateOf(extractDisplayName(prefs.greeting)) }

    val formattedTime = remember(prefs.wakeHour, prefs.wakeMinute) {
        val amPm = if (prefs.wakeHour >= 12) "PM" else "AM"
        val hour12 = when {
            prefs.wakeHour == 0 -> 12
            prefs.wakeHour > 12 -> prefs.wakeHour - 12
            else -> prefs.wakeHour
        }
        String.format(Locale.US, "%02d:%02d %s", hour12, prefs.wakeMinute, amPm)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 108.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "SOURCES & SCHEDULE",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Control Room",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.textPrimary
                )
            }
        }

        // Theme Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onToggleTheme) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        Text(
                            text = if (prefs.isDarkTheme) "Obsidian Dark" else "Pure White",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                    }
                    SignalPill(
                        text = if (prefs.isDarkTheme) "Switch Light" else "Switch Dark",
                        accentColor = colors.accent,
                        showDot = false
                    )
                }
            }
        }

        // Wake-Up Schedule Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onCycleWakeTime) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "MORNING WAKE-UP BRIEF (TAP TO ADJUST)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                        Text(formattedTime, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    }
                    Switch(
                        checked = prefs.morningAlarmEnabled,
                        onCheckedChange = {
                            view.signalHapticTick()
                            onToggleAlarm()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent,
                            uncheckedThumbColor = colors.textMuted,
                            uncheckedTrackColor = colors.subtleFill
                        )
                    )
                }
            }
        }

        // Name Customization (time-of-day salutation is automatic)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("YOUR NAME", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .glassSurface(shape = RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            if (nameDraft.isEmpty()) {
                                Text("Enter your name", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                            }
                            BasicTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accent)
                                .clickable {
                                    view.signalHapticTick()
                                    onUpdateGreeting(nameDraft.trim().trimEnd('.'))
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text("Save", style = MaterialTheme.typography.labelMedium, color = colors.onAccent)
                        }
                    }
                }
            }
        }

        // Sources Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ACTIVE SOURCES (${sources.size})", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                Row(
                    modifier = Modifier
                        .glassSurface(shape = CircleShape, containerColor = colors.subtleFill)
                        .clickable {
                            view.signalHapticTick()
                            showAddSourceSheet = true
                        }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Source", tint = colors.accent, modifier = Modifier.size(14.dp))
                    Text("ADD SOURCE", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                }
            }
        }

        items(sources, key = { it.id }) { source ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(source.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = formatSourceSubtitle(source),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (source.isEnabled && source.lastSyncStatus.startsWith("Failed")) {
                            Text(
                                text = source.lastSyncStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFEF4444),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Switch(
                            checked = source.isEnabled,
                            onCheckedChange = { onToggleSource(source) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent,
                                uncheckedThumbColor = colors.textMuted,
                                uncheckedTrackColor = colors.subtleFill
                            )
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Source",
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onDeleteSource(source) }
                        )
                    }
                }
            }
        }
    }

    if (showAddSourceSheet) {
        AddSourceSheet(
            onDismiss = { showAddSourceSheet = false },
            onAdd = { name, type, identifier, category ->
                onAddSource(name, type, identifier, category)
                showAddSourceSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSourceSheet(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, SignalCategory) -> Unit
) {
    val colors = SignalTheme.colors
    var name by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("X") }
    var category by remember { mutableStateOf(SignalCategory.AiTech) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val platforms = listOf("X" to "X", "YOUTUBE" to "YouTube", "RSS" to "RSS")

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("ADD INTEL SOURCE", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                platforms.forEach { (value, label) ->
                    val active = type == value
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.accent else colors.subtleFill)
                            .clickable { type = value }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.onAccent else colors.textSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SignalCategory.entries.filter { it != SignalCategory.All }.forEach { cat ->
                    val active = category == cat
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.accent else colors.subtleFill)
                            .clickable { category = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.onAccent else colors.textSecondary
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                if (name.isEmpty()) Text("Source Name (e.g. OpenMarket)", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val hint = when (type) {
                "YOUTUBE" -> "Channel ID or @handle (e.g. @TTrades_edu)"
                "X" -> "X Handle (e.g. OpenAI)"
                else -> "RSS / Atom URL (https://...)"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(shape = RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                if (identifier.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                BasicTextField(
                    value = identifier,
                    onValueChange = { identifier = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val canSave = name.isNotBlank() && identifier.isNotBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (canSave) colors.accent else colors.subtleFill)
                    .clickable(enabled = canSave) { onAdd(name, type, identifier, category) }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Save & Sync Source",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (canSave) colors.onAccent else colors.textMuted
                )
            }
        }
    }
}
