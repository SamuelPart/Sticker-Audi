package com.samuelpart.stickeraudi.core.di

import android.content.Context
import androidx.room.Room
import com.samuelpart.stickeraudi.data.local.database.StickerDatabase
import com.samuelpart.stickeraudi.data.repository.LocalPacks
import com.samuelpart.stickeraudi.domain.repository.PackRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): StickerDatabase =
        Room.databaseBuilder(context, StickerDatabase::class.java, "stickers.db")
            .addMigrations(StickerDatabase.MIGRATION_1_2).build()

    @Provides fun repository(local: LocalPacks): PackRepository = local
}
