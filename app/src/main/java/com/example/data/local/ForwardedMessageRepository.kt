package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ForwardedMessageRepository(
    private val dao: ForwardedMessageDao,
) {
    val recentMessages: Flow<List<ForwardedMessageEntity>> = dao.observeRecentMessages()
    val forwardedCount: Flow<Int> = dao.observeForwardedCount()

    suspend fun insert(message: ForwardedMessageEntity): Long = dao.insert(message)

    suspend fun update(message: ForwardedMessageEntity) = dao.update(message)

    suspend fun getById(id: Long): ForwardedMessageEntity? = dao.getById(id)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}
