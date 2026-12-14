package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalShopEntity::class,
        LocalProductEntity::class,
        LocalBillEntity::class,
        LocalStockMovementEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MknDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao

    companion object {
        @Volatile
        private var INSTANCE: MknDatabase? = null

        fun getInstance(context: Context): MknDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MknDatabase::class.java,
                    "mkn_provision_offline.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
