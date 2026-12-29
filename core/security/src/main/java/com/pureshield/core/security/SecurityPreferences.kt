package com.pureshield.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.pureshield.core.common.model.UnlockMode

/**
 * Offline encrypted storage for Strict Mode settings, Partner PIN hash,
 * cooldown lock timestamps, onboarding state, and recovery streak start time.
 */
class SecurityPreferences(context: Context) {

    private val masterKey = MasterKey.Builder(context.applicationContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context.applicationContext,
        FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, value).apply()

    var strictModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_STRICT_MODE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_STRICT_MODE_ENABLED, value).apply()

    var unlockMode: UnlockMode
        get() {
            val raw = prefs.getString(KEY_UNLOCK_MODE, UnlockMode.DELAY_TIMER.name)
            return runCatching { UnlockMode.valueOf(raw ?: UnlockMode.DELAY_TIMER.name) }
                .getOrDefault(UnlockMode.DELAY_TIMER)
        }
        set(value) = prefs.edit().putString(KEY_UNLOCK_MODE, value.name).apply()

    var cooldownDurationHours: Int
        get() = prefs.getInt(KEY_COOLDOWN_HOURS, 24)
        set(value) = prefs.edit().putInt(KEY_COOLDOWN_HOURS, value).apply()

    var unlockRequestTimestampMillis: Long
        get() = prefs.getLong(KEY_UNLOCK_REQUEST_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_UNLOCK_REQUEST_TS, value).apply()

    var blockIncognitoMode: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_INCOGNITO, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_INCOGNITO, value).apply()

    var vpnEnabled: Boolean
        get() = prefs.getBoolean(KEY_VPN_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_VPN_ENABLED, value).apply()

    var appLanguageTag: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

    var streakStartTimestampMillis: Long
        get() = prefs.getLong(KEY_STREAK_START_TS, System.currentTimeMillis())
        set(value) = prefs.edit().putLong(KEY_STREAK_START_TS, value).apply()

    fun setPartnerPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PARTNER_PIN_SALT, salt)
            .putString(KEY_PARTNER_PIN_HASH, hash)
            .apply()
    }

    fun hasPartnerPin(): Boolean {
        return !prefs.getString(KEY_PARTNER_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PARTNER_PIN_SALT, null).isNullOrBlank()
    }

    fun verifyPartnerPin(candidatePin: String): Boolean {
        val salt = prefs.getString(KEY_PARTNER_PIN_SALT, null) ?: return false
        val hash = prefs.getString(KEY_PARTNER_PIN_HASH, null) ?: return false
        return PinHasher.verifyPin(candidatePin, salt, hash)
    }

    fun clearPartnerPin() {
        prefs.edit()
            .remove(KEY_PARTNER_PIN_SALT)
            .remove(KEY_PARTNER_PIN_HASH)
            .apply()
    }

    fun ensureStreakInitialized() {
        if (!prefs.contains(KEY_STREAK_START_TS)) {
            streakStartTimestampMillis = System.currentTimeMillis()
        }
    }

    companion object {
        private const val FILE_NAME = "pureshield_encrypted_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_STRICT_MODE_ENABLED = "strict_mode_enabled"
        private const val KEY_UNLOCK_MODE = "unlock_mode"
        private const val KEY_COOLDOWN_HOURS = "cooldown_hours"
        private const val KEY_UNLOCK_REQUEST_TS = "unlock_request_ts"
        private const val KEY_PARTNER_PIN_SALT = "partner_pin_salt"
        private const val KEY_PARTNER_PIN_HASH = "partner_pin_hash"
        private const val KEY_BLOCK_INCOGNITO = "block_incognito"
        private const val KEY_VPN_ENABLED = "vpn_enabled"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_STREAK_START_TS = "streak_start_ts"
    }
}
