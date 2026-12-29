# ==========================================
# PureShield ProGuard / R8 Rules (Phase 5)
# ==========================================

# Room Database & Entities
-keep class com.pureshield.core.database.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# EncryptedSharedPreferences / Tink / Security Crypto
-keep class com.pureshield.core.security.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# System Protection Services (referenced by AndroidManifest.xml)
-keep class com.pureshield.protection.vpn.PureShieldVpnService { *; }
-keep class com.pureshield.protection.accessibility.PureShieldAccessibilityService { *; }
-keep class com.pureshield.protection.admin.PureShieldDeviceAdminReceiver { *; }
-keep class com.pureshield.protection.reliability.BootReceiver { *; }
-keep class com.pureshield.protection.reliability.ProtectionWatchdogWorker { *; }

# WorkManager Workers
-keep class com.pureshield.app.update.UpdateCheckWorker { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
