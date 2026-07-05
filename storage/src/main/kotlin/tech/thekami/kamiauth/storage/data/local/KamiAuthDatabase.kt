package tech.thekami.kamiauth.storage.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [OtpAccountEntity::class], version = 1, exportSchema = true)
abstract class KamiAuthDatabase : RoomDatabase() {
    abstract fun otpAccountDao(): OtpAccountDao
}
