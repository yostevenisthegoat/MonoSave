package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.LinkCollectionEntity
import com.example.data.model.SavedLinkEntity
import com.example.data.model.SavedMediaEntity

@Database(
  entities = [SavedMediaEntity::class, SavedLinkEntity::class, LinkCollectionEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class MonoDatabase : RoomDatabase() {
  abstract fun savedMediaDao(): SavedMediaDao

  abstract fun savedLinkDao(): SavedLinkDao

  companion object {
    @Volatile private var instance: MonoDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `saved_links` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `url` TEXT NOT NULL,
              `normalizedUrl` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `description` TEXT NOT NULL,
              `notes` TEXT NOT NULL,
              `thumbnailUrl` TEXT,
              `faviconUrl` TEXT,
              `domain` TEXT NOT NULL,
              `platformName` TEXT NOT NULL,
              `category` TEXT NOT NULL,
              `collectionId` INTEGER,
              `tagsCsv` TEXT NOT NULL,
              `readingStatus` TEXT NOT NULL,
              `lifecycleStatus` TEXT NOT NULL,
              `isFavorite` INTEGER NOT NULL,
              `healthStatus` TEXT NOT NULL,
              `lastHttpCode` INTEGER,
              `lastCheckedAt` INTEGER,
              `openCount` INTEGER NOT NULL,
              `lastOpenedAt` INTEGER,
              `manualOrder` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `link_collections` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `parentId` INTEGER,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): MonoDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                MonoDatabase::class.java,
                "monosave_library.db",
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { instance = it }
        }
  }
}
