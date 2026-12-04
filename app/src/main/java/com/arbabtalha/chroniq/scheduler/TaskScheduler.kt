package com.arbabtalha.chroniq.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.arbabtalha.chroniq.model.ScheduledTask
import com.arbabtalha.chroniq.model.TaskType
import java.util.Calendar

object TaskScheduler {

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_IS_STOP = "extra_is_stop"

    fun schedule(context: Context, task: ScheduledTask) {
        cancel(context, task.id)
        if (!task.enabled) return

        val startMillis = computeTriggerMillis(
            year = task.year,
            month = task.month,
            day = task.dayOfMonth,
            hour = task.startHour,
            minute = task.startMinute,
            repeatDaily = task.repeatDaily
        )

        if (startMillis > System.currentTimeMillis()) {
            setAlarm(context, task.id, isStop = false, triggerAtMillis = startMillis)
        }

        if (task.type == TaskType.FLASHLIGHT && task.endHour != null && task.endMinute != null) {
            var endMillis = computeTriggerMillis(
                year = task.year,
                month = task.month,
                day = task.dayOfMonth,
                hour = task.endHour,
                minute = task.endMinute,
                repeatDaily = task.repeatDaily
            )
            if (endMillis <= startMillis) {
                endMillis += 24L * 60L * 60L * 1000L
            }
            if (endMillis > System.currentTimeMillis()) {
                setAlarm(context, task.id, isStop = true, triggerAtMillis = endMillis)
            }
        }
    }

    fun cancel(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, taskId, isStop = false))
        alarmManager.cancel(buildPendingIntent(context, taskId, isStop = true))
    }

    fun rescheduleAll(context: Context, tasks: List<ScheduledTask>) {
        tasks.filter { it.enabled }.forEach { schedule(context, it) }
    }

    private fun setAlarm(context: Context, taskId: String, isStop: Boolean, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, taskId, isStop)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            val showIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, com.arbabtalha.chroniq.MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(alarmClockInfo, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun buildPendingIntent(context: Context, taskId: String, isStop: Boolean): PendingIntent {
        val intent = Intent(context, ScheduleReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_IS_STOP, isStop)
        }
        val requestCode = (taskId.hashCode() * 31) + if (isStop) 1 else 0
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeTriggerMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        repeatDaily: Boolean
    ): Long {
        val cal = Calendar.getInstance()
        if (repeatDaily) {
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else {
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, day)
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
