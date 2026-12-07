package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchIndexDao {
    @Query("SELECT * FROM indexed_documents ORDER BY domainAuthority DESC, indexedAtEpochMs DESC")
    fun observeAllIndexedDocuments(): Flow<List<IndexedDocumentEntity>>

    @Query("SELECT * FROM indexed_documents")
    suspend fun getAllIndexedDocuments(): List<IndexedDocumentEntity>

    @Query("SELECT COUNT(*) FROM indexed_documents")
    fun observeIndexedDocumentCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocuments(documents: List<IndexedDocumentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: IndexedDocumentEntity)

    @Query("DELETE FROM indexed_documents WHERE url = :url")
    suspend fun deleteDocumentByUrl(url: String)

    @Query("SELECT * FROM search_nodes ORDER BY weightMultiplier DESC")
    fun observeSearchNodes(): Flow<List<SearchNodeEntity>>

    @Query("SELECT * FROM search_nodes")
    suspend fun getSearchNodes(): List<SearchNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchNodes(nodes: List<SearchNodeEntity>)

    @Query("UPDATE search_nodes SET enabled = :enabled WHERE nodeId = :nodeId")
    suspend fun setSearchNodeEnabled(nodeId: String, enabled: Boolean)

    @Query("UPDATE search_nodes SET weightMultiplier = :weight WHERE nodeId = :nodeId")
    suspend fun setSearchNodeWeight(nodeId: String, weight: Double)

    // Local Research Pinboard Vault
    @Query("SELECT * FROM pinned_vault_items ORDER BY pinnedAtEpochMs DESC")
    fun observePinnedVaultItems(): Flow<List<PinnedVaultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPinnedVaultItem(item: PinnedVaultEntity)

    @Query("DELETE FROM pinned_vault_items WHERE url = :url")
    suspend fun deletePinnedVaultItem(url: String)

    @Query("DELETE FROM pinned_vault_items")
    suspend fun wipeAllPinnedVaultItems()

    // Local Room Search History
    @Query("SELECT * FROM search_history ORDER BY timestampEpochMs DESC LIMIT 30")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY timestampEpochMs DESC LIMIT :limit")
    suspend fun getRecentSearchHistory(limit: Int = 20): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteSearchHistoryByQuery(normalizedQuery: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAllSearchHistory()
}

