package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    BusinessEntity::class,
    PartyEntity::class,
    ItemEntity::class,
    InvoiceEntity::class,
    InvoiceLineEntity::class,
    PaymentEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class LekhaDatabase : RoomDatabase() {
  abstract fun lekhaDao(): LekhaDao

  companion object {
    @Volatile private var instance: LekhaDatabase? = null

    fun getInstance(context: Context): LekhaDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                LekhaDatabase::class.java,
                "lekhabill.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
