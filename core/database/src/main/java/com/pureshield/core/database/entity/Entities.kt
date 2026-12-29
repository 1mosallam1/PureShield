package com.pureshield.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "blocked_domains",
    indices = [Index(value = ["domain"], unique = true)]
)
data class BlockedDomainEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val isUserAdded: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_keywords",
    indices = [Index(value = ["normalizedKeyword"], unique = true)]
)
data class BlockedKeywordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawKeyword: String,
    val normalizedKeyword: String,
    val matchType: String = MATCH_EXACT_BOUNDARY,
    val language: String = "en",
    val isUserAdded: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val MATCH_EXACT_BOUNDARY = "EXACT_BOUNDARY"
        const val MATCH_PHRASE = "PHRASE"
        const val MATCH_DOMAIN_BRAND = "DOMAIN_BRAND"
    }
}

@Entity(
    tableName = "blocked_apps",
    indices = [Index(value = ["packageName"], unique = true)]
)
data class BlockedAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val blockPermanently: Boolean = false,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinutes: Int = 23 * 60, // 11:00 PM
    val scheduleEndMinutes: Int = 6 * 60,    // 6:00 AM
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "urge_journal")
data class UrgeJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val triggerCategory: String,
    val intensityLevel: Int, // 1..5
    val note: String = "",
    val resisted: Boolean = true
)

@Entity(tableName = "protection_events")
data class ProtectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val layer: String,
    val action: String,
    val detail: String = ""
)
