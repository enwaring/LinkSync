package com.linksync.app.network

import android.graphics.Bitmap
import android.util.Base64
import com.linksync.app.data.model.LinkRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data object Success : SyncResult()
    data class Failure(val message: String) : SyncResult()
}

class SyncApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun appendRecord(
        webAppUrl: String,
        token: String,
        record: LinkRecord
    ): SyncResult {
        if (webAppUrl.isBlank()) {
            return SyncResult.Failure("未配置 Apps Script Web App URL")
        }

        val payload = JSONObject().apply {
            put("action", "append")
            put("token", token)
            put("id", record.id)
            put("timestamp", record.createdAt)
            put("platform", record.platform)
            put("url", record.url)
            put("title", record.title)
            put("author", record.author)
            put("tags", record.tags)
            put("note", record.note)
            put("imageUrl", record.imageUrl)
            put("isFavorite", record.isFavorite)
            put("status", if (record.contentType == "IMAGE_TEXT") "图文存档" else "待下载")
        }.toString()

        return postWithRetry(webAppUrl, payload)
    }

    suspend fun updateRecord(
        webAppUrl: String,
        token: String,
        record: LinkRecord
    ): SyncResult {
        if (webAppUrl.isBlank()) {
            return SyncResult.Failure("未配置 Apps Script Web App URL")
        }

        val payload = JSONObject().apply {
            put("action", "update")
            put("token", token)
            put("id", record.id)
            put("title", record.title)
            put("author", record.author)
            put("accountId", record.accountId)
            put("fansCount", record.fansCount)
            put("worksCount", record.worksCount)
            put("ipLocation", record.ipLocation)
            put("bio", record.bio)
            put("tags", record.tags)
            put("note", record.note)
            put("imageUrl", record.imageUrl)
            put("isFavorite", record.isFavorite)
            put("status", if (record.contentType == "IMAGE_TEXT") "图文存档" else "待下载")
        }.toString()

        return postWithRetry(webAppUrl, payload)
    }

    suspend fun deleteRecord(
        webAppUrl: String,
        token: String,
        id: String
    ): SyncResult {
        if (webAppUrl.isBlank()) {
            return SyncResult.Failure("未配置 Apps Script Web App URL")
        }

        val payload = JSONObject().apply {
            put("action", "delete")
            put("token", token)
            put("id", id)
        }.toString()

        return postWithRetry(webAppUrl, payload)
    }

    suspend fun testConnection(webAppUrl: String, token: String): SyncResult {
        if (webAppUrl.isBlank()) {
            return SyncResult.Failure("请先填写 Web App URL")
        }

        val payload = JSONObject().apply {
            put("action", "ping")
            put("token", token)
        }.toString()

        return postWithRetry(webAppUrl, payload, maxRetries = 1)
    }

    suspend fun uploadImage(
        webAppUrl: String,
        token: String,
        recordId: String,
        bitmap: Bitmap
    ): Result<String> = withContext(Dispatchers.IO) {
        if (webAppUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("未配置 Apps Script Web App URL"))
        }

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
        val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val payload = JSONObject().apply {
            put("action", "uploadImage")
            put("token", token)
            put("id", recordId)
            put("mimeType", "image/jpeg")
            put("imageBase64", base64)
        }.toString()

        try {
            val request = Request.Builder()
                .url(webAppUrl)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}: ${response.message}"))
                }
                val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                if (json?.optBoolean("ok", false) == true) {
                    val imageUrl = json.optString("imageUrl", "")
                    if (imageUrl.isNotBlank()) {
                        return@withContext Result.success(imageUrl)
                    }
                    return@withContext Result.failure(IllegalStateException("服务端未返回 imageUrl"))
                }
                val errMsg = json?.optString("error").orEmpty().ifBlank {
                    "上传失败: $bodyStr"
                }
                return@withContext Result.failure(IllegalStateException(errMsg))
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxWidth: Int): Bitmap {
        if (bitmap.width <= maxWidth) return bitmap
        val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, maxWidth, targetHeight, true)
    }

    suspend fun deleteImage(
        webAppUrl: String,
        token: String,
        imageUrl: String
    ): SyncResult {
        if (webAppUrl.isBlank() || imageUrl.isBlank()) {
            return SyncResult.Failure("参数为空")
        }
        val payload = JSONObject().apply {
            put("action", "deleteImage")
            put("token", token)
            put("imageUrl", imageUrl)
        }.toString()
        return postWithRetry(webAppUrl, payload, maxRetries = 1)
    }

    suspend fun pullAllRecords(
        webAppUrl: String,
        token: String
    ): Result<List<LinkRecord>> = withContext(Dispatchers.IO) {
        if (webAppUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("未配置 Apps Script Web App URL"))
        }
        val payload = JSONObject().apply {
            put("action", "pullAll")
            put("token", token)
        }.toString()
        try {
            val request = Request.Builder()
                .url(webAppUrl)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
                val json = JSONObject(bodyStr)
                if (!json.optBoolean("ok", false)) {
                    return@withContext Result.failure(IllegalStateException(json.optString("error", "拉取失败")))
                }
                val arr = json.optJSONArray("items") ?: org.json.JSONArray()
                val list = mutableListOf<LinkRecord>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) {
                        val statusStr = obj.optString("status", "")
                        val contentType = if (statusStr == "图文存档") "IMAGE_TEXT" else "VIDEO"
                        list.add(
                            LinkRecord(
                                id = id,
                                createdAt = obj.optString("timestamp", java.time.Instant.now().toString()),
                                platform = obj.optString("platform", "其他"),
                                url = obj.optString("url", ""),
                                title = obj.optString("title", ""),
                                author = obj.optString("author", ""),
                                accountId = obj.optString("accountId", ""),
                                fansCount = obj.optString("fansCount", ""),
                                worksCount = obj.optString("worksCount", ""),
                                ipLocation = obj.optString("ipLocation", ""),
                                bio = obj.optString("bio", ""),
                                tags = obj.optString("tags", ""),
                                note = obj.optString("note", ""),
                                contentType = contentType,
                                imageUrl = obj.optString("imageUrl", ""),
                                isFavorite = obj.optString("isFavorite", "").let {
                                    it.equals("true", ignoreCase = true) || it == "1" || it == "已收藏"
                                },
                                status = com.linksync.app.data.model.SyncStatus.SYNCED
                            )
                        )
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun postWithRetry(
        url: String,
        jsonBody: String,
        maxRetries: Int = 2
    ): SyncResult = withContext(Dispatchers.IO) {
        var lastError = "未知错误"
        repeat(maxRetries + 1) { attempt ->
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(jsonBody.toRequestBody(jsonMediaType))
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                        if (json?.optBoolean("ok", false) == true) {
                            return@withContext SyncResult.Success
                        }
                        val errMsg = json?.optString("error").orEmpty().ifBlank {
                            "服务端返回未确认成功: $bodyStr"
                        }
                        return@withContext SyncResult.Failure(errMsg)
                    } else {
                        lastError = "HTTP ${response.code}: ${response.message}"
                    }
                }
            } catch (e: IOException) {
                lastError = e.localizedMessage ?: "网络请求超时或失败"
            } catch (e: Exception) {
                return@withContext SyncResult.Failure(e.localizedMessage ?: "请求异常")
            }

            if (attempt < maxRetries) {
                delay(800L * (attempt + 1))
            }
        }
        SyncResult.Failure(lastError)
    }
}
