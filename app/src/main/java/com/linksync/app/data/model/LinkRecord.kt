package com.linksync.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

@Entity(tableName = "link_records")
data class LinkRecord(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val createdAt: String = Instant.now().toString(),
    val platform: String,
    val url: String,
    val title: String = "",
    val author: String = "",
    val accountId: String = "",
    val fansCount: String = "",
    val worksCount: String = "",
    val ipLocation: String = "",
    val bio: String = "",
    val tags: String = "",
    val note: String = "",
    val contentType: String = "VIDEO",
    val imageUrl: String = "",
    val isFavorite: Boolean = false,
    val status: SyncStatus = SyncStatus.PENDING
)
