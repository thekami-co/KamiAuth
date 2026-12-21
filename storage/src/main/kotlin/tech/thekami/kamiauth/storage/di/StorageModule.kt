package tech.thekami.kamiauth.storage.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import tech.thekami.kamiauth.storage.data.OtpAccountRepositoryImpl
import tech.thekami.kamiauth.storage.data.local.KamiAuthDatabase
import tech.thekami.kamiauth.storage.data.local.OtpAccountDao
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindModule {

    @Binds
    @Singleton
    abstract fun bindOtpAccountRepository(impl: OtpAccountRepositoryImpl): OtpAccountRepository
}

@Module
@InstallIn(SingletonComponent::class)
object StorageProvidesModule {

    @Provides
    @Singleton
    fun provideKamiAuthDatabase(@ApplicationContext context: Context): KamiAuthDatabase =
        Room.databaseBuilder(context, KamiAuthDatabase::class.java, "kamiauth.db")
            .addMigrations(KamiAuthDatabase.Migration1To2).build()

    @Provides
    fun provideOtpAccountDao(database: KamiAuthDatabase): OtpAccountDao = database.otpAccountDao()
}
