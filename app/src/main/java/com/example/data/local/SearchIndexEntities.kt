package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores strictly public web document index entries (URL, title, snippet, category, keywords, authority).
 * Contains ZERO user identifiers, ZERO session logs, and ZERO personal tracking data.
 */
@Entity(tableName = "indexed_documents")
data class IndexedDocumentEntity(
    @PrimaryKey val url: String,
    val title: String,
    val domain: String,
    val snippet: String,
    val keywords: String,
    val category: String, // "WEBSITE", "IMAGE", "VIDEO", "CODE", "NEWS", "OTHER"
    val mediaUrl: String? = null,
    val thumbnailUrl: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val extraMeta: String = "",
    val sourceNode: String = "Local Open Index",
    val domainAuthority: Double = 0.85,
    val indexedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Configures the live federated open-source internet search nodes and ranking weights.
 */
@Entity(tableName = "search_nodes")
data class SearchNodeEntity(
    @PrimaryKey val nodeId: String,
    val displayName: String,
    val endpointHost: String,
    val categoryScope: String, // "ALL", "WEBSITES", "IMAGES", "VIDEOS", "CODE", "NEWS", "OPEN_DATA"
    val enabled: Boolean = true,
    val weightMultiplier: Double = 1.0,
    val description: String
)

/**
 * Optional local-only Research Pinboard Vault entry for saving public resources on-device.
 * No account, no cloud sync, and instant 1-tap wipe.
 */
@Entity(tableName = "pinned_vault_items")
data class PinnedVaultEntity(
    @PrimaryKey val url: String,
    val title: String,
    val domain: String,
    val snippet: String,
    val sectionType: String,
    val sourceNode: String,
    val pinnedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Local Room Database entity for storing user search history on-device with 1-tap clear for privacy.
 */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val normalizedQuery: String,
    val queryText: String,
    val resultCount: Int = 0,
    val topSourceUrl: String = "",
    val timestampEpochMs: Long = System.currentTimeMillis()
)

