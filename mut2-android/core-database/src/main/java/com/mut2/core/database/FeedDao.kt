package com.mut2.core.database

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface FeedDao {

    /** Same order as the server: newest first, with id as the tie-breaker. */
    @Query("SELECT * FROM posts ORDER BY createdAtMillis DESC, id DESC")
    fun pagingSource(): PagingSource<Int, PostEntity>

    /** The oldest cached post. Its timestamp and id are the cursor for the next page. */
    @Query("SELECT * FROM posts ORDER BY createdAtMillis ASC, id ASC LIMIT 1")
    suspend fun oldest(): PostEntity?

    @Upsert
    suspend fun upsertAll(posts: List<PostEntity>)

    @Query("DELETE FROM posts")
    suspend fun clearAll()
}
