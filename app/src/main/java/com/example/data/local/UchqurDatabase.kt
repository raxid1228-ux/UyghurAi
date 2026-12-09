package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface UchqurDao {

    @Query("SELECT * FROM transfer_records ORDER BY timestampMs DESC")
    fun observeTransfers(): Flow<List<TransferRecordEntity>>

    @Query("SELECT * FROM transfer_records ORDER BY timestampMs DESC")
    suspend fun getAllTransfersOnce(): List<TransferRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(record: TransferRecordEntity): Long

    @Query("DELETE FROM transfer_records WHERE id = :id")
    suspend fun deleteTransfer(id: Long)

    @Query("DELETE FROM transfer_records")
    suspend fun clearAllTransfers()

    @Query("SELECT * FROM chat_messages WHERE roomName = :roomName ORDER BY timestampMs ASC")
    fun observeChatMessages(roomName: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC")
    suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllChatMessages()
}

@Database(
    entities = [TransferRecordEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class UchqurDatabase : RoomDatabase() {
    abstract fun uchqurDao(): UchqurDao

    companion object {
        @Volatile
        private var INSTANCE: UchqurDatabase? = null

        fun getInstance(context: Context): UchqurDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UchqurDatabase::class.java,
                    "uchqur_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
