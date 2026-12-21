package com.declic.app.data.local.entity

enum class TaskStatus {
    INBOX,
    TODAY,
    DONE,
    ARCHIVED,
}

enum class RoutinePeriod {
    MORNING,
    EVENING,
    DEPARTURE,
}

enum class EnergyLevel(val rank: Int) {
    SURVIVAL(0),
    NORMAL(1),
    FULL(2),
}
