package com.pureshield.core.common.model

enum class UnlockMode {
    DELAY_TIMER,
    PARTNER_PIN
}

enum class ProtectionLayer {
    VPN_DNS,
    ACCESSIBILITY_GUARD,
    DEVICE_ADMIN,
    PERSISTENCE_WATCHDOG
}

data class PermissionChecklist(
    val vpnGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(
            vpnGranted,
            accessibilityEnabled,
            overlayGranted,
            deviceAdminActive,
            batteryOptimizationIgnored
        ).count { it }

    val totalCount: Int = 5

    val allGranted: Boolean
        get() = grantedCount == totalCount
}
