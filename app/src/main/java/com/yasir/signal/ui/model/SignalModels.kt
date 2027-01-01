package com.yasir.signal.ui.model

enum class SignalCategory(val label: String) {
    All("All"),
    AiTech("AI & Tech"),
    Trading("Trading"),
    Mentors("Mentors"),
    Opps("Opps")
}

data class HabitItem(
    val id: String,
    val title: String,
    val shortLabel: String,
    val progress: Float, // 0f..1f
    val isCompleted: Boolean
)

data class AgendaTask(
    val id: String,
    val title: String,
    val isCompleted: Boolean
)

data class TimeBlock(
    val id: String,
    val startTime: String,
    val title: String,
    val duration: String,
    val category: SignalCategory
)

data class SignalUpdate(
    val id: String,
    val source: String,
    val category: SignalCategory,
    val timestamp: String,
    val headline: String,
    val preview: String,
    val url: String
)
