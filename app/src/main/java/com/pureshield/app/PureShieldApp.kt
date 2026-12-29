package com.pureshield.app

import android.app.Application
import com.pureshield.core.database.DatabaseProvider
import com.pureshield.core.database.PureShieldDatabase
import com.pureshield.core.security.SecurityPreferences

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
    }
}
