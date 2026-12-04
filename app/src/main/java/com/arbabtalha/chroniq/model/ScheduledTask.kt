package com.arbabtalha.chroniq.model

import java.util.UUID

enum class TaskType(val label: String) {
    FLASHLIGHT("Flashlight"),
    SMS("SMS"),
    CALL("Phone Call"),
    WHATSAPP("WhatsApp"),
    NOTIFICATION("Reminder")
}

data class ScheduledTask(
    val id: String = UUID.randomUUID().toString(),
    val type: TaskType,
    val title: String,
    val year: Int,
    val month: Int, // 0-11 (Calendar.MONTH)
    val dayOfMonth: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val repeatDaily: Boolean = false,
    val phoneNumber: String = "",
    val message: String = "",
    val simSlot: Int = 0, // 0 = Default, 1 = SIM 1, 2 = SIM 2
    val enabled: Boolean = true,
    val lastRunStatus: String = ""
)
