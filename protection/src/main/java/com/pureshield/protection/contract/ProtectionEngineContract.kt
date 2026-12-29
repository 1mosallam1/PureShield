package com.pureshield.protection.contract

/**
 * Contract separating the UI layer (:app) from system protection services (:protection).
 * Implementations for Local VPN/DNS (Phase 2) and Accessibility/DeviceAdmin (Phase 3)
 * plug into these constants and interfaces without coupling UI code to system internals.
 */
object ProtectionEngineContract {
    const val PRIMARY_FAMILY_DNS = "1.1.1.3"
    const val FALLBACK_FAMILY_DNS = "185.228.168.168"
    const val ACTION_START_VPN = "com.pureshield.protection.ACTION_START_VPN"
    const val ACTION_STOP_VPN = "com.pureshield.protection.ACTION_STOP_VPN"
    const val CHANNEL_VPN_STATUS = "pureshield_vpn_status"
}
