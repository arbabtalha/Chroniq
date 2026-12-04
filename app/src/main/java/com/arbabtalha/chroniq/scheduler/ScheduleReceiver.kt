package com.arbabtalha.chroniq.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.arbabtalha.chroniq.service.AutomationService

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(TaskScheduler.EXTRA_TASK_ID) ?: return
        val isStop = intent.getBooleanExtra(TaskScheduler.EXTRA_IS_STOP, false)

        val serviceIntent = Intent(context, AutomationService::class.java).apply {
            putExtra(TaskScheduler.EXTRA_TASK_ID, taskId)
            putExtra(TaskScheduler.EXTRA_IS_STOP, isStop)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
