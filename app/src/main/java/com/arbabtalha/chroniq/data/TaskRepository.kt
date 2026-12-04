package com.arbabtalha.chroniq.data

import android.content.Context
import com.arbabtalha.chroniq.model.ScheduledTask
import com.arbabtalha.chroniq.model.TaskType
import org.json.JSONArray
import org.json.JSONObject

class TaskRepository(context: Context) {
    private val prefs = context.getSharedPreferences("chroniq_tasks", Context.MODE_PRIVATE)

    fun getAll(): List<ScheduledTask> {
        val raw = prefs.getString("tasks_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<ScheduledTask>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                ScheduledTask(
                    id = obj.getString("id"),
                    type = TaskType.valueOf(obj.getString("type")),
                    title = obj.getString("title"),
                    year = obj.getInt("year"),
                    month = obj.getInt("month"),
                    dayOfMonth = obj.getInt("dayOfMonth"),
                    startHour = obj.getInt("startHour"),
                    startMinute = obj.getInt("startMinute"),
                    endHour = if (obj.has("endHour") && !obj.isNull("endHour")) obj.getInt("endHour") else null,
                    endMinute = if (obj.has("endMinute") && !obj.isNull("endMinute")) obj.getInt("endMinute") else null,
                    repeatDaily = obj.optBoolean("repeatDaily", false),
                    phoneNumber = obj.optString("phoneNumber", ""),
                    message = obj.optString("message", ""),
                    simSlot = obj.optInt("simSlot", 0),
                    enabled = obj.optBoolean("enabled", true),
                    lastRunStatus = obj.optString("lastRunStatus", "")
                )
            )
        }
        return list
    }

    fun saveAll(tasks: List<ScheduledTask>) {
        val arr = JSONArray()
        for (t in tasks) {
            val obj = JSONObject().apply {
                put("id", t.id)
                put("type", t.type.name)
                put("title", t.title)
                put("year", t.year)
                put("month", t.month)
                put("dayOfMonth", t.dayOfMonth)
                put("startHour", t.startHour)
                put("startMinute", t.startMinute)
                put("endHour", t.endHour)
                put("endMinute", t.endMinute)
                put("repeatDaily", t.repeatDaily)
                put("phoneNumber", t.phoneNumber)
                put("message", t.message)
                put("simSlot", t.simSlot)
                put("enabled", t.enabled)
                put("lastRunStatus", t.lastRunStatus)
            }
            arr.put(obj)
        }
        prefs.edit().putString("tasks_json", arr.toString()).apply()
    }

    fun upsert(task: ScheduledTask) {
        val list = getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == task.id }
        if (idx >= 0) list[idx] = task else list.add(0, task)
        saveAll(list)
    }

    fun delete(taskId: String) {
        saveAll(getAll().filterNot { it.id == taskId })
    }

    fun updateStatus(taskId: String, status: String) {
        val list = getAll().map {
            if (it.id == taskId) it.copy(lastRunStatus = status) else it
        }
        saveAll(list)
    }
}
