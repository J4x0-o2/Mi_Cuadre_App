package com.micuadre.app.di

import android.content.Context
import com.micuadre.app.data.backup.BackupRepositoryImpl
import com.micuadre.app.data.backup.DocumentBackupFiles
import com.micuadre.app.data.backup.FileRestoreJournal
import com.micuadre.app.domain.backup.BackupFiles
import com.micuadre.app.domain.backup.BackupRepository
import com.micuadre.app.domain.backup.RestoreJournal
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {

    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindBackupFiles(impl: DocumentBackupFiles): BackupFiles

    companion object {
        /** Outside Android's cloud backup: these copies only make sense on this phone. */
        @Provides
        @Singleton
        fun provideRestoreJournal(@ApplicationContext context: Context): RestoreJournal =
            FileRestoreJournal(File(context.noBackupFilesDir, "restore"))
    }
}
