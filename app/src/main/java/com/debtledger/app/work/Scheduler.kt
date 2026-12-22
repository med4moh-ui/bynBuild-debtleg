package com.debtledger.app.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.debtledger.app.data.local.BackupFrequency
import com.debtledger.app.data.local.BackupSettings
import com.debtledger.app.data.prefs.NotifSettings
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object Scheduler {
    private fun delayUntil(time: LocalTime): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(time)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return Duration.between(now, target).toMillis()
    }

    fun syncBackup(ctx: Context, s: BackupSettings) {
        val wm = WorkManager.getInstance(ctx)
        if (!s.enabled) {
            wm.cancelUniqueWork("backup")
            return
        }
        val time = runCatching { LocalTime.parse(s.timeOfDay) }.getOrDefault(LocalTime.of(2, 0))
        val days = if (s.frequency == BackupFrequency.WEEKLY) 7L else 1L
        val req = PeriodicWorkRequestBuilder<BackupWorker>(days, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(time), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork("backup", ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun syncNotifications(ctx: Context, s: NotifSettings) {
        val wm = WorkManager.getInstance(ctx)
        if (!s.anyEnabled) {
            wm.cancelUniqueWork("notifications")
            return
        }
        val req = PeriodicWorkRequestBuilder<NotificationWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(LocalTime.of(9, 0)), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork("notifications", ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
