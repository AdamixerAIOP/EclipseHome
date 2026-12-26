package com.adamixeraiop.android.eclipsehome.core

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Periodic 30-minute JobService for Eclipse AI 4.5 H.P.S background malware scanning.
 * Runs cleanly even when the user has not opened the app.
 */
class HpsBackgroundScanJobService : JobService() {

    private var scope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!HpsBackgroundMalwareGuard.isEnabled(applicationContext)) {
            return false
        }
        val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = jobScope
        jobScope.launch {
            try {
                HpsBackgroundMalwareGuard.runScanNow(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope?.cancel()
        scope = null
        return true // Reschedule if OS interrupted the sweep
    }
}

/**
 * Re-registers the 30-minute H.P.S background malware guard after device reboot or app update.
 */
class HpsBootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (HpsBackgroundMalwareGuard.isEnabled(context)) {
                HpsBackgroundMalwareGuard.schedulePeriodicScan(context)
            }
            RoutineAlarmScheduler.rescheduleAllStoredRoutines(context)
        }
    }
}
