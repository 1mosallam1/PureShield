package com.pureshield.app.ui.onboarding

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import com.pureshield.app.PureShieldApp
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.protection.accessibility.PureShieldAccessibilityService
import com.pureshield.protection.admin.PureShieldDeviceAdminReceiver
import com.pureshield.protection.vpn.PureShieldVpnService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PureShieldApp
    private val accessibilityComponent = ComponentName(app, PureShieldAccessibilityService::class.java)
    private val deviceAdminComponent = ComponentName(app, PureShieldDeviceAdminReceiver::class.java)

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        val checklist = PermissionStatusChecker.checkAll(
            context = app,
            accessibilityServiceComponent = accessibilityComponent,
            deviceAdminComponent = deviceAdminComponent
        )
        _uiState.update { it.copy(permissions = checklist) }
    }

    fun onVpnPermissionGranted() {
        runCatching { PureShieldVpnService.start(app) }
        refreshPermissions()
    }

    fun markOnboardingCompleted() {
        app.securityPreferences.onboardingCompleted = true
    }

    fun buildVpnPrepareIntent(): Intent? {
        return PermissionStatusChecker.createVpnPrepareIntent(app)
    }

    fun buildVpnSettingsIntent(): Intent {
        return Intent(Settings.ACTION_VPN_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildOverlaySettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${app.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildDeviceAdminSettingsIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "PureShield uses Device Administrator solely to prevent accidental or impulsive uninstallation."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildBatteryOptimizationIntent(): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${app.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
