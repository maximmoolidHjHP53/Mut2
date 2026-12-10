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

    /** Updates the like flag and count together. Room re-emits the feed, so the card sees the change. */
    @Query("UPDATE posts SET likedByMe = :liked, likeCount = MAX(0, likeCount + :delta) WHERE id = :postId")
    suspend fun setLiked(postId: String, liked: Boolean, delta: Int)

    @Query("DELETE FROM posts")
    suspend fun clearAll()
}
