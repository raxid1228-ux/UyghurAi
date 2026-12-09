package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transfer_records")
data class TransferRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileSizeBytes: Long,
    val mimeType: String,
    val direction: String, // "SENT" or "RECEIVED"
    val peerName: String,
    val sha256: String,
    val speedMbps: Double,
    val status: String, // "COMPLETED", "FAILED", "IN_PROGRESS"
    val localPath: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomName: String,
    val senderName: String,
    val senderIp: String,
    val content: String,
    val isMine: Boolean,
    val attachedFileName: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)
