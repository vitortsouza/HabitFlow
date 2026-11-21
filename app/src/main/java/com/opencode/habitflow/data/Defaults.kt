package com.opencode.habitflow.data

val DEFAULT_ICONS = listOf(
    "✅", "💧", "🏃", "📚", "🧘", "🍎", "💤", "💪",
    "🎯", "✍️", "🎸", "🌿", "🧹", "💰", "☀️", "🚭",
    "🚫", "🍺", "🚬", "🍬", "📱", "🎮", "🛒", "💸",
)

val HABIT_COLORS = listOf(
    0xFF2E7D5B, 0xFF3A86FF, 0xFFE8A33D, 0xFFE07A5F, 0xFF9B5DE5,
    0xFFEF476F, 0xFF06D6A0, 0xFF118AB2, 0xFF8D6E63, 0xFF64748B,
).map { it.toInt() }

val AUTO_MILESTONES = intArrayOf(1, 3, 7, 14, 30, 60, 90, 180, 365)
