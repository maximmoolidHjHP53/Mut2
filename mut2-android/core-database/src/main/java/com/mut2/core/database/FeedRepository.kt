package com.mut2.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.mut2.core.network.FeedRemoteDataSource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FeedRepository @Inject constructor(
    private val database: Mut2Database,
    private val remote: FeedRemoteDataSource,
) {
    @OptIn(ExperimentalPagingApi::class)
    fun feedPages(): Flow<PagingData<PostEntity>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 6,
            enablePlaceholders = false,
        ),
        remoteMediator = FeedRemoteMediator(database, remote, PAGE_SIZE),
        pagingSourceFactory = { database.feedDao().pagingSource() },
    ).flow

    private companion object {
        const val PAGE_SIZE = 20
    }
}
