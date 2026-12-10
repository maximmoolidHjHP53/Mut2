package com.mut2.core.database

import com.mut2.core.network.PostLikeRemoteDataSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PostInteractionRepository @Inject constructor(
    private val feedDao: FeedDao,
    private val likes: PostLikeRemoteDataSource,
) {
    /**
     * Updates the local cache first, so the feed responds at once, then saves to the server.
     * If the server call fails, the local change is undone and the error is rethrown.
     */
    suspend fun setLiked(postId: String, liked: Boolean) {
        val delta = if (liked) 1 else -1
        feedDao.setLiked(postId, liked, delta)
        try {
            likes.setLiked(postId, liked)
        } catch (e: Throwable) {
            // NonCancellable so the rollback still runs if this coroutine was cancelled.
            withContext(NonCancellable) {
                feedDao.setLiked(postId, !liked, -delta)
            }
            throw e
        }
    }
}
