package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardedMessageDao {
    @Query("SELECT * FROM forwarded_messages ORDER BY receivedAtMillis DESC LIMIT 200")
    fun observeRecentMessages(): Flow<List<ForwardedMessageEntity>>

    @Query("SELECT COUNT(*) FROM forwarded_messages WHERE status = 'FORWARDED'")
    fun observeForwardedCount(): Flow<Int>

    @Query("SELECT * FROM forwarded_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardedMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ForwardedMessageEntity): Long

    @Update
    suspend fun update(message: ForwardedMessageEntity)

    @Query("DELETE FROM forwarded_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM forwarded_messages")
    suspend fun clearAll()
}
