package com.mut2.core.network

import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.ConcurrentHashMap

/** One lock per target user. Writes for the same user run one at a time, in order. */
object FollowWriteQueue {
    private val locks = ConcurrentHashMap<String, Mutex>()
    fun lockFor(targetId: String): Mutex = locks.getOrPut(targetId) { Mutex() }
    fun anyPending(): Boolean = locks.values.any { it.isLocked }
}
