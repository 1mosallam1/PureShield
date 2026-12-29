package com.pureshield.protection.reliability

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.core.security.SecurityPreferences
import com.pureshield.protection.vpn.PureShieldVpnService

/**
 * Automatically restores VPN protection and watchdog scheduling after reboot
 * or package replacement/update.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val prefs = SecurityPreferences(context)
            ProtectionWatchdogWorker.schedule(context)

            if ((prefs.vpnEnabled || prefs.strictModeEnabled) &&
                PermissionStatusChecker.isVpnPrepared(context)
            ) {
                PureShieldVpnService.start(context)
            }
        }
    }
}
