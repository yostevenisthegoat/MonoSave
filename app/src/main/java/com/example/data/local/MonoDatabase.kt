package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.SavedMediaEntity

@Database(entities = [SavedMediaEntity::class], version = 1, exportSchema = false)
abstract class MonoDatabase : RoomDatabase() {
  abstract fun savedMediaDao(): SavedMediaDao

  companion object {
    @Volatile private var instance: MonoDatabase? = null

    fun getInstance(context: Context): MonoDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                MonoDatabase::class.java,
                "monosave_library.db",
              )
              .build()
              .also { instance = it }
        }
  }
}
