package com.mut2.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): Mut2Database =
        Room.databaseBuilder(context, Mut2Database::class.java, "mut2.db").build()

    @Provides
    fun provideFeedDao(database: Mut2Database): FeedDao = database.feedDao()
}
