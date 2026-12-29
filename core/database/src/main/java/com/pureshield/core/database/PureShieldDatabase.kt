package com.pureshield.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.pureshield.core.database.dao.BlockedAppDao
import com.pureshield.core.database.dao.BlockedDomainDao
import com.pureshield.core.database.dao.BlockedKeywordDao
import com.pureshield.core.database.dao.ProtectionEventDao
import com.pureshield.core.database.dao.UrgeJournalDao
import com.pureshield.core.database.entity.BlockedAppEntity
import com.pureshield.core.database.entity.BlockedDomainEntity
import com.pureshield.core.database.entity.BlockedKeywordEntity
import com.pureshield.core.database.entity.ProtectionEventEntity
import com.pureshield.core.database.entity.UrgeJournalEntity

@Database(
    entities = [
        BlockedDomainEntity::class,
        BlockedKeywordEntity::class,
        BlockedAppEntity::class,
        UrgeJournalEntity::class,
        ProtectionEventEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class PureShieldDatabase : RoomDatabase() {
    abstract fun blockedDomainDao(): BlockedDomainDao
    abstract fun blockedKeywordDao(): BlockedKeywordDao
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun urgeJournalDao(): UrgeJournalDao
    abstract fun protectionEventDao(): ProtectionEventDao
}
