package com.pureshield.protection.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.pureshield.core.security.SecurityPreferences

/**
 * Prevents direct uninstallation of PureShield while activated.
 * When Strict Mode is active, AccessibilityService also guards the Device Admin
 * settings screen to block impulsive deactivation.
 */
class PureShieldDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val prefs = SecurityPreferences(context)
        return if (prefs.strictModeEnabled) {
            "Strict Mode is active. Wait for your cooldown lock or enter your Partner PIN inside PureShield before disabling protection."
        } else {
            "Disabling Device Administrator removes uninstall protection for PureShield."
        }
    }
}
