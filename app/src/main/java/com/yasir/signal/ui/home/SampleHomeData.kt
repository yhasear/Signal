package com.yasir.signal.ui.home

import com.yasir.signal.ui.model.AgendaTask
import com.yasir.signal.ui.model.HabitItem
import com.yasir.signal.ui.model.SignalCategory
import com.yasir.signal.ui.model.SignalUpdate
import com.yasir.signal.ui.model.TimeBlock

object SampleHomeData {
    val initialHabits = listOf(
        HabitItem("h1", "Morning Prayer & Stillness", "Stillness", 1.0f, true),
        HabitItem("h2", "Deep Work 90m", "Deep 90m", 1.0f, true),
        HabitItem("h3", "Market Review", "Charts", 0.65f, false),
        HabitItem("h4", "Training Session", "Train", 0.35f, false),
        HabitItem("h5", "Zero Social Media", "No Feed", 1.0f, true)
    )

    val initialTasks = listOf(
        AgendaTask("t1", "Ship Signal v1 Obsidian UI to GitHub Actions", true),
        AgendaTask("t2", "Audit Q1 TradingView & OpenMarket watchlist levels", false),
        AgendaTask("t3", "Draft 2027 engineering & capital allocation thesis", false)
    )

    val timeBlocks = listOf(
        TimeBlock("b1", "06:30", "Deep Build — Signal Android", "90m", SignalCategory.AiTech),
        TimeBlock("b2", "09:30", "NY Session Open & Liquidity Map", "60m", SignalCategory.Trading),
        TimeBlock("b3", "14:00", "Research & Fellowship Applications", "45m", SignalCategory.Opps)
    )

    val previewSignals = listOf(
        SignalUpdate(
            id = "s1",
            source = "AI & Tech • Anthropic",
            category = SignalCategory.AiTech,
            timestamp = "24m ago",
            headline = "Extended reasoning models cut local coding latency by 40%",
            preview = "New quantized weights and structured tool-calling benchmarks released for mobile devs.",
            url = "https://www.anthropic.com"
        ),
        SignalUpdate(
            id = "s2",
            source = "Trading • OpenMarket",
            category = SignalCategory.Trading,
            timestamp = "1h ago",
            headline = "OpenMarket & TradingView roll out multi-timeframe footprint alerts",
            preview = "Zero-lag orderflow delta overlays now sync cleanly across custom webhook scripts.",
            url = "https://www.tradingview.com"
        ),
        SignalUpdate(
            id = "s3",
            source = "Mentors • Long-Form",
            category = SignalCategory.Mentors,
            timestamp = "3h ago",
            headline = "How to build asymmetric leverage in a zero-distraction year",
            preview = "42-minute breakdown on cutting algorithmic feeds and compounding deep work output.",
            url = "https://www.youtube.com"
        ),
        SignalUpdate(
            id = "s4",
            source = "Opps • Grants",
            category = SignalCategory.Opps,
            timestamp = "5h ago",
            headline = "2027 Independent Builder & AI Systems Fellowship now open",
            preview = "Equity-free micro-grants for solo engineers shipping high-craft developer tools.",
            url = "https://news.ycombinator.com"
        )
    )
}
