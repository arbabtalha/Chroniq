package com.arbabtalha.chroniq.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.arbabtalha.chroniq.R
import com.arbabtalha.chroniq.data.TaskRepository
import com.arbabtalha.chroniq.model.ScheduledTask
import com.arbabtalha.chroniq.model.TaskType
import com.arbabtalha.chroniq.scheduler.TaskScheduler

class AutomationService : Service() {

    companion object {
        private const val CHANNEL_SERVICE = "chroniq_service"
        private const val CHANNEL_ALERTS = "chroniq_alerts"
        private const val FG_NOTIFICATION_ID = 1001
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        val fgNotification = NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle("Chroniq")
            .setContentText("Running scheduled task")
            .setOngoing(true)
            .build()
        startForeground(FG_NOTIFICATION_ID, fgNotification)

        val taskId = intent?.getStringExtra(TaskScheduler.EXTRA_TASK_ID)
        val isStop = intent?.getBooleanExtra(TaskScheduler.EXTRA_IS_STOP, false) ?: false

        if (taskId != null) {
            val repo = TaskRepository(this)
            val task = repo.getAll().firstOrNull { it.id == taskId }
            if (task != null) {
                executeTask(repo, task, isStop)
                val shouldRescheduleDaily = task.repeatDaily && (
                    task.type != TaskType.FLASHLIGHT ||
                        task.endHour == null ||
                        isStop
                    )
                if (shouldRescheduleDaily) {
                    TaskScheduler.schedule(this, task)
                }
            }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }

    private fun executeTask(repo: TaskRepository, task: ScheduledTask, isStop: Boolean) {
        when (task.type) {
            TaskType.FLASHLIGHT -> {
                val turnOn = !isStop
                val ok = setTorch(turnOn)
                val status = when {
                    !ok -> "Flashlight unavailable"
                    turnOn -> "Torch ON"
                    else -> "Torch OFF"
                }
                repo.updateStatus(task.id, status)
            }

            TaskType.SMS -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    repo.updateStatus(task.id, "SMS permission missing")
                    return
                }
                try {
                    val subId = getSubscriptionIdForSlot(task.simSlot)
                    val smsManager = if (subId != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            getSystemService(SmsManager::class.java).createForSubscriptionId(subId)
                        } else {
                            @Suppress("DEPRECATION")
                            SmsManager.getSmsManagerForSubscriptionId(subId)
                        }
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            getSystemService(SmsManager::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            SmsManager.getDefault()
                        }
                    }
                    smsManager.sendTextMessage(task.phoneNumber, null, task.message, null, null)
                    repo.updateStatus(task.id, "SMS sent")
                } catch (e: Exception) {
                    repo.updateStatus(task.id, "SMS failed")
                }
            }

            TaskType.CALL -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    repo.updateStatus(task.id, "Call permission missing")
                    return
                }
                try {
                    val callIntent = Intent(Intent.ACTION_CALL).apply {
                        data = Uri.parse("tel:${task.phoneNumber}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (task.simSlot in 1..2 &&
                            ContextCompat.checkSelfPermission(this@AutomationService, Manifest.permission.READ_PHONE_STATE)
                            == PackageManager.PERMISSION_GRANTED
                        ) {
                            val tm = getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                            val accounts = tm.callCapablePhoneAccounts
                            accounts.getOrNull(task.simSlot - 1)?.let { handle ->
                                putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                            }
                        }
                    }
                    startActivity(callIntent)
                    repo.updateStatus(task.id, "Call placed")
                } catch (e: Exception) {
                    repo.updateStatus(task.id, "Call failed")
                }
            }

            TaskType.WHATSAPP -> {
                try {
                    ChroniqAccessibilityService.armAutoSend()
                    val cleanNumber = task.phoneNumber.replace(Regex("[^0-9+]"), "").removePrefix("+")
                    val url = "https://api.whatsapp.com/send?phone=$cleanNumber&text=${Uri.encode(task.message)}"
                    val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(waIntent)
                    repo.updateStatus(task.id, "WhatsApp opened")
                } catch (e: Exception) {
                    repo.updateStatus(task.id, "WhatsApp not found")
                }
            }

            TaskType.NOTIFICATION -> {
                postAlertNotification(task.title, task.message.ifBlank { "Scheduled reminder" })
                repo.updateStatus(task.id, "Notified")
            }
        }
    }

    private fun getSubscriptionIdForSlot(simSlot: Int): Int? {
        if (simSlot !in 1..2) return null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            val sm = getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            @Suppress("DEPRECATION")
            val list = sm.activeSubscriptionInfoList?.sortedBy { it.simSlotIndex } ?: return null
            list.getOrNull(simSlot - 1)?.subscriptionId
        } catch (e: Exception) {
            null
        }
    }

    private fun setTorch(enabled: Boolean): Boolean {
        return try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(cameraId, enabled)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun postAlertNotification(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt(), notification)
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE,
                "Background Automation",
                NotificationManager.IMPORTANCE_LOW
            )
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Scheduled Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(serviceChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }
}
