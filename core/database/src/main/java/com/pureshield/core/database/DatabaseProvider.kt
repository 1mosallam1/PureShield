package com.pureshield.core.database

import android.content.Context
import androidx.room.Room

object DatabaseProvider {
    private const val DB_NAME = "pureshield_offline.db"

    @Volatile
    private var instance: PureShieldDatabase? = null

    fun get(context: Context): PureShieldDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PureShieldDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
