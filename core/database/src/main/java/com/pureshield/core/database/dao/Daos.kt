package com.pureshield.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.pureshield.core.database.entity.BlockedAppEntity
import com.pureshield.core.database.entity.BlockedDomainEntity
import com.pureshield.core.database.entity.BlockedKeywordEntity
import com.pureshield.core.database.entity.ProtectionEventEntity
import com.pureshield.core.database.entity.UrgeJournalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT domain FROM blocked_domains")
    suspend fun getAllDomainNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(domain: BlockedDomainEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(domains: List<BlockedDomainEntity>)

    @Delete
    suspend fun delete(domain: BlockedDomainEntity)

    @Query("DELETE FROM blocked_domains WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BlockedKeywordDao {
    @Query("SELECT * FROM blocked_keywords ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlockedKeywordEntity>>

    @Query("SELECT * FROM blocked_keywords")
    suspend fun getAll(): List<BlockedKeywordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(keyword: BlockedKeywordEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(keywords: List<BlockedKeywordEntity>)

    @Delete
    suspend fun delete(keyword: BlockedKeywordEntity)
}

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appLabel ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): BlockedAppEntity?

    @Query("SELECT * FROM blocked_apps WHERE blockPermanently = 1 OR scheduleEnabled = 1")
    suspend fun getActiveRules(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: BlockedAppEntity): Long

    @Update
    suspend fun update(app: BlockedAppEntity)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}

@Dao
interface UrgeJournalDao {
    @Query("SELECT * FROM urge_journal ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<UrgeJournalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UrgeJournalEntity): Long

    @Delete
    suspend fun delete(entry: UrgeJournalEntity)

    @Query("SELECT COUNT(*) FROM urge_journal WHERE resisted = 1")
    fun observeResistedCount(): Flow<Int>
}

@Dao
interface ProtectionEventDao {
    @Query("SELECT * FROM protection_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<ProtectionEventEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: ProtectionEventEntity): Long

    @Query("DELETE FROM protection_events WHERE timestamp < :olderThanTimestamp")
    suspend fun pruneOlderThan(olderThanTimestamp: Long)
}
