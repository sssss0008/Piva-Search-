package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        IndexedDocumentEntity::class,
        SearchNodeEntity::class,
        PinnedVaultEntity::class,
        SearchHistoryEntity::class,
        CrawlQueueEntity::class,
        DomainEntity::class,
        CrawledPageEntity::class,
        LinkGraphEntity::class,
        WorkspaceEntity::class,
        BrowserTabEntity::class,
        LocalBookmarkEntity::class,
        DomainPreferenceEntity::class,
        ShieldStatsEntity::class,
        DownloadItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SearchIndexDatabase : RoomDatabase() {
    abstract fun searchIndexDao(): SearchIndexDao
    abstract fun ecosystemDao(): PivaEcosystemDao

    companion object {
        @Volatile
        private var INSTANCE: SearchIndexDatabase? = null

        fun getInstance(context: Context): SearchIndexDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SearchIndexDatabase::class.java,
                    "zerotrace_public_search_index.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
