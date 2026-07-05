package tech.thekami.kamiauth.backup.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.SingletonComponent
import tech.thekami.kamiauth.backup.data.FirestoreBackupRepository
import tech.thekami.kamiauth.backup.domain.BackupRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindModule {

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: FirestoreBackupRepository): BackupRepository
}

@Module
@InstallIn(SingletonComponent::class)
object BackupProvidesModule {

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
}
