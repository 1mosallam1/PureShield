package com.pureshield.protection.reliability

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.core.security.SecurityPreferences
import com.pureshield.protection.vpn.PureShieldVpnService
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager watchdog (15-min minimum interval) verifying that
 * PureShield VPN protection stays alive whenever enabled or in Strict Mode.
 */
class ProtectionWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = SecurityPreferences(applicationContext)
        val shouldProtect = prefs.vpnEnabled || prefs.strictModeEnabled
        if (shouldProtect &&
            PermissionStatusChecker.isVpnPrepared(applicationContext) &&
            !PureShieldVpnService.isRunning
        ) {
            runCatching { PureShieldVpnService.start(applicationContext) }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "pureshield_watchdog_periodic"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ProtectionWatchdogWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
