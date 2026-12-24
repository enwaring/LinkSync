package com.linksync.app.network

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class ProfileExtractResult(
    val author: String = "",
    val accountId: String = "",
    val fansCount: String = "",
    val worksCount: String = "",
    val ipLocation: String = "",
    val bio: String = "",
    val tags: String = ""
)

data class TitleExtractResult(
    val author: String = "",
    val fullTitle: String = "",
    val isImagePost: Boolean = false
)

class GeminiVisionClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun recognizeProfile(
        apiKey: String,
        bitmap: Bitmap
    ): Result<ProfileExtractResult> {
        val prompt = """
            请识别这张博主主页截图中的信息，只返回纯 JSON，不要包含任何 Markdown 代码块标记或多余文字。
            格式如下：
            {"author": "博主昵称", "accountId": "纯抖音号或小红书号(不含前缀)", "fansCount": "粉丝数", "worksCount": "作品数(无则留空)", "ipLocation": "IP属地(不含IP:前缀)", "bio": "个人简介", "tags": "2到3个简短标签，逗号分隔"}
        """.trimIndent()

        return callGemini(apiKey, bitmap, prompt).map { json ->
            ProfileExtractResult(
                author = json.optString("author").trim(),
                accountId = json.optString("accountId").trim(),
                fansCount = json.optString("fansCount").trim(),
                worksCount = json.optString("worksCount").trim(),
                ipLocation = json.optString("ipLocation").trim(),
                bio = json.optString("bio").trim(),
                tags = json.optString("tags").trim()
            )
        }
    }

    suspend fun recognizeFullTitle(
        apiKey: String,
        bitmap: Bitmap
    ): Result<TitleExtractResult> {
        val prompt = """
            请精准提取这张截图中的视频或图文完整标题，并判断是否为图文笔记，严格忽略底部推荐视频列表、地点/原声标签及路人评论：
            - 若为抖音展开文案截图（中间黑色半透明面板）：只提取发布者昵称及下方的完整视频正文和全部 #tag。
            - 若为小红书详情/评论区截图：只提取带有红色「作者」标识的置顶作者块中的完整正文和全部 #tag。
            - 判断 isImagePost：若画面出现多图轮播圆点、右上角 1/N 图集页码、或明显为纯图文笔记（无视频播放控件/时长进度条），则 isImagePost 返回 true，否则返回 false。
            只返回纯 JSON，不要包含任何 Markdown 代码块标记或多余文字：
            {"author": "作者昵称", "fullTitle": "完整正文/标题和全部#tag", "isImagePost": false}
        """.trimIndent()

        return callGemini(apiKey, bitmap, prompt).map { json ->
            val rawFullTitle = json.optString("fullTitle")
            TitleExtractResult(
                author = json.optString("author").trim(),
                fullTitle = rawFullTitle.replace(Regex("""\s+"""), ""),
                isImagePost = json.optBoolean("isImagePost", false)
            )
        }
    }

    private suspend fun callGemini(
        apiKey: String,
        bitmap: Bitmap,
        prompt: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先在设置页配置 Gemini API Key"))
        }

        try {
            val base64Image = compressToBase64(bitmap)
            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                            put(JSONObject().put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            }))
                        })
                    })
                })
            }.toString()

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val respStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("Gemini HTTP ${response.code}: $respStr"))
                }

                val root = JSONObject(respStr)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()

                val cleanedJson = text
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()

                Result.success(JSONObject(cleanedJson))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun compressToBase64(bitmap: Bitmap): String {
        val maxDim = 1280
        val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
