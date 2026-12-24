package com.linksync.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.data.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {
    @Query("SELECT * FROM link_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LinkRecord>>

    @Query("SELECT * FROM link_records WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC")
    suspend fun getUnsynced(): List<LinkRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: LinkRecord)

    @Update
    suspend fun update(record: LinkRecord)

    @Query("UPDATE link_records SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: SyncStatus)

    @Delete
    suspend fun delete(record: LinkRecord)

    @Query("DELETE FROM link_records")
    suspend fun deleteAll()
}
