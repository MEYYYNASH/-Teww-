package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SongEntity::class, PlaylistEntity::class, PlaylistItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TewwDatabase : RoomDatabase() {
    abstract fun tewwDao(): TewwDao

    companion object {
        @Volatile
        private var INSTANCE: TewwDatabase? = null

        fun getInstance(context: Context): TewwDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TewwDatabase::class.java,
                    "teww_library.db"
                ).build().also { INSTANCE = it }
            }
    }
}
