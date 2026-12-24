package com.linksync.app.data

import com.linksync.app.data.local.LinkDao
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.data.model.SyncStatus
import com.linksync.app.data.prefs.AppSettings
import com.linksync.app.data.prefs.SettingsRepository
import com.linksync.app.network.SyncApiClient
import com.linksync.app.network.SyncResult
import kotlinx.coroutines.flow.Flow

class LinkRepository(
    private val linkDao: LinkDao,
    private val settingsRepository: SettingsRepository,
    private val apiClient: SyncApiClient
) {
    val allRecords: Flow<List<LinkRecord>> = linkDao.observeAll()
    val settingsFlow: Flow<AppSettings> = settingsRepository.settingsFlow

    suspend fun getSettings(): AppSettings = settingsRepository.getSettings()

    suspend fun saveConnectionSettings(webAppUrl: String, token: String, geminiApiKey: String) {
        settingsRepository.saveConnectionSettings(webAppUrl, token, geminiApiKey)
    }

    suspend fun setAutoCaptureEnabled(enabled: Boolean) {
        settingsRepository.setAutoCaptureEnabled(enabled)
    }

    suspend fun setLastCapturedUrl(url: String) {
        settingsRepository.setLastCapturedUrl(url)
    }

    suspend fun saveAndSync(
        platform: String,
        url: String,
        title: String = "",
        author: String = "",
        tags: String = "",
        note: String = ""
    ): Pair<LinkRecord, SyncResult> {
        val record = LinkRecord(
            platform = platform,
            url = url,
            title = title,
            author = author,
            tags = tags,
            note = note,
            status = SyncStatus.PENDING
        )
        linkDao.insert(record)

        val settings = settingsRepository.getSettings()
        val result = apiClient.appendRecord(settings.webAppUrl, settings.token, record)
        val newStatus = if (result is SyncResult.Success) SyncStatus.SYNCED else SyncStatus.FAILED
        linkDao.updateStatus(record.id, newStatus)

        return record.copy(status = newStatus) to result
    }

    suspend fun updateAndSync(record: LinkRecord): Pair<LinkRecord, SyncResult> {
        val settings = settingsRepository.getSettings()
        val result = apiClient.updateRecord(settings.webAppUrl, settings.token, record)
        val updated = record.copy(
            status = if (result is SyncResult.Success) SyncStatus.SYNCED else SyncStatus.FAILED
        )
        linkDao.update(updated)
        return updated to result
    }

    suspend fun syncAllPending(): Pair<Int, Int> {
        val unsynced = linkDao.getUnsynced()
        if (unsynced.isEmpty()) return 0 to 0

        val settings = settingsRepository.getSettings()
        if (settings.webAppUrl.isBlank()) return 0 to unsynced.size

        var successCount = 0
        var failCount = 0
        for (record in unsynced) {
            when (apiClient.appendRecord(settings.webAppUrl, settings.token, record)) {
                is SyncResult.Success -> {
                    linkDao.updateStatus(record.id, SyncStatus.SYNCED)
                    successCount++
                }
                is SyncResult.Failure -> {
                    linkDao.updateStatus(record.id, SyncStatus.FAILED)
                    failCount++
                }
            }
        }
        return successCount to failCount
    }

    suspend fun deleteRecord(record: LinkRecord, deleteFromCloud: Boolean = false): SyncResult {
        if (deleteFromCloud && record.status == SyncStatus.SYNCED) {
            val settings = settingsRepository.getSettings()
            val result = apiClient.deleteRecord(settings.webAppUrl, settings.token, record.id)
            if (result is SyncResult.Failure) {
                return result
            }
        }
        linkDao.delete(record)
        return SyncResult.Success
    }

    suspend fun clearAllRecords() {
        linkDao.deleteAll()
    }

    suspend fun testConnection(webAppUrl: String, token: String): SyncResult {
        return apiClient.testConnection(webAppUrl, token)
    }

    suspend fun uploadImage(recordId: String, bitmap: android.graphics.Bitmap): Result<String> {
        val settings = settingsRepository.getSettings()
        return apiClient.uploadImage(settings.webAppUrl, settings.token, recordId, bitmap)
    }

    suspend fun deleteImage(imageUrl: String): SyncResult {
        val settings = settingsRepository.getSettings()
        return apiClient.deleteImage(settings.webAppUrl, settings.token, imageUrl)
    }

    suspend fun toggleFavorite(record: LinkRecord) {
        val updated = record.copy(isFavorite = !record.isFavorite)
        linkDao.update(updated)
        val settings = settingsRepository.getSettings()
        if (settings.webAppUrl.isNotBlank()) {
            apiClient.updateRecord(settings.webAppUrl, settings.token, updated)
        }
    }

    suspend fun pullAllFromCloud(): Result<Int> {
        val settings = settingsRepository.getSettings()
        val result = apiClient.pullAllRecords(settings.webAppUrl, settings.token)
        return result.map { list ->
            list.forEach { linkDao.insert(it) }
            list.size
        }
    }
}
