package com.mut2.core.database

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.withTransaction
import com.mut2.core.network.FeedRemoteDataSource
import kotlinx.coroutines.CancellationException

/**
 * Loads feed pages from Supabase into Room. Paging reads from Room, so the feed shows
 * cached posts immediately and updates when the network responds.
 *
 * Pagination uses the oldest cached post as the cursor, so no separate remote-keys
 * table is needed.
 */
@OptIn(ExperimentalPagingApi::class)
class FeedRemoteMediator(
    private val database: Mut2Database,
    private val remote: FeedRemoteDataSource,
    private val pageSize: Int,
) : RemoteMediator<Int, PostEntity>() {

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, PostEntity>,
    ): MediatorResult {
        val cursor: PostEntity? = when (loadType) {
            LoadType.REFRESH -> null
            // The feed only grows downward, so there is nothing to prepend.
            LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
            LoadType.APPEND -> database.feedDao().oldest()
                ?: return MediatorResult.Success(endOfPaginationReached = true)
        }

        return try {
            val page = remote.fetchPage(
                cursorCreatedAt = cursor?.createdAtIso,
                cursorId = cursor?.id,
                limit = pageSize,
            )

            database.withTransaction {
                if (loadType == LoadType.REFRESH) {
                    database.feedDao().clearAll()
                }
                database.feedDao().upsertAll(page.map { it.toEntity() })
            }

            MediatorResult.Success(endOfPaginationReached = page.size < pageSize)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MediatorResult.Error(e)
        }
    }

    override suspend fun initialize(): InitializeAction =
        // Show cached posts first, then refresh from the network on launch.
        InitializeAction.LAUNCH_INITIAL_REFRESH
}
