package com.pureshield.core.common.permission

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import com.pureshield.core.common.model.PermissionChecklist

/**
 * Checks live status of the 5 core protection permissions required by PureShield.
 */
object PermissionStatusChecker {

    fun checkAll(
        context: Context,
        accessibilityServiceComponent: ComponentName? = null,
        deviceAdminComponent: ComponentName? = null
    ): PermissionChecklist {
        return PermissionChecklist(
            vpnGranted = isVpnPrepared(context),
            accessibilityEnabled = isAccessibilityServiceEnabled(context, accessibilityServiceComponent),
            overlayGranted = Settings.canDrawOverlays(context),
            deviceAdminActive = isDeviceAdminActive(context, deviceAdminComponent),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(context)
        )
    }

    fun isVpnPrepared(context: Context): Boolean {
        return VpnService.prepare(context) == null
    }

    fun createVpnPrepareIntent(context: Context): Intent? {
        return VpnService.prepare(context)
    }

    fun isAccessibilityServiceEnabled(
        context: Context,
        serviceComponent: ComponentName? = null
    ): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        val expectedFlat = serviceComponent?.flattenToString()
        val expectedShort = serviceComponent?.flattenToShortString()
        val packagePrefix = "${context.packageName}/"

        while (splitter.hasNext()) {
            val component = splitter.next()
            if (expectedFlat != null && component.equals(expectedFlat, ignoreCase = true)) {
                return true
            }
            if (expectedShort != null && component.equals(expectedShort, ignoreCase = true)) {
                return true
            }
            if (expectedFlat == null && component.startsWith(packagePrefix, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun isDeviceAdminActive(
        context: Context,
        adminComponent: ComponentName? = null
    ): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        if (adminComponent != null) {
            return dpm.isAdminActive(adminComponent)
        }
        return dpm.activeAdmins?.any { it.packageName == context.packageName } == true
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
