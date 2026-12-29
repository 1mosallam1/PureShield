package com.pureshield.app

import android.app.Application
import com.pureshield.app.update.UpdateCheckWorker
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.core.database.DatabaseProvider
import com.pureshield.core.database.PureShieldDatabase
import com.pureshield.core.security.SecurityPreferences
import com.pureshield.protection.reliability.ProtectionWatchdogWorker
import com.pureshield.protection.vpn.PureShieldVpnService

class PureShieldApp : Application() {

    lateinit var database: PureShieldDatabase
        private set

    lateinit var securityPreferences: SecurityPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        database = DatabaseProvider.get(this)
        securityPreferences = SecurityPreferences(this)
        securityPreferences.ensureStreakInitialized()

        ProtectionWatchdogWorker.schedule(this)
        UpdateCheckWorker.schedule(this)

        if ((securityPreferences.vpnEnabled || securityPreferences.strictModeEnabled) &&
            PermissionStatusChecker.isVpnPrepared(this)
        ) {
            runCatching { PureShieldVpnService.start(this) }
        }
    }
}
