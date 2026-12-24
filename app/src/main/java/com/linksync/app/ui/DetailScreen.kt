package com.linksync.app.ui

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.data.model.SyncStatus
import com.linksync.app.network.ProfileExtractResult
import com.linksync.app.network.TitleExtractResult

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    record: LinkRecord,
    allRecords: List<LinkRecord>,
    isSyncing: Boolean,
    onRecognizeProfile: (Bitmap, (Result<ProfileExtractResult>) -> Unit) -> Unit,
    onRecognizeFullTitle: (Bitmap, (Result<TitleExtractResult>) -> Unit) -> Unit,
    onUploadImage: (String, Bitmap, (Result<String>) -> Unit) -> Unit,
    onDeleteImage: (String, (Boolean, String) -> Unit) -> Unit,
    onUpdateAndSync: (LinkRecord, (Boolean, String) -> Unit) -> Unit,
    onDeleteRecord: (LinkRecord, Boolean, (Boolean, String) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var title by remember(record.id) { mutableStateOf(record.title) }
    var author by remember(record.id) { mutableStateOf(record.author) }
    var accountId by remember(record.id) { mutableStateOf(record.accountId) }
    var fansCount by remember(record.id) { mutableStateOf(record.fansCount) }
    var worksCount by remember(record.id) { mutableStateOf(record.worksCount) }
    var ipLocation by remember(record.id) { mutableStateOf(record.ipLocation) }
    var bio by remember(record.id) { mutableStateOf(record.bio) }
    var tags by remember(record.id) { mutableStateOf(record.tags) }
    var note by remember(record.id) { mutableStateOf(record.note) }
    var contentType by remember(record.id) { mutableStateOf(record.contentType) }
    var imageUrl by remember(record.id) { mutableStateOf(record.imageUrl) }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val loadedThumbnails = remember { mutableStateMapOf<String, Bitmap>() }
    var isRecognizing by remember { mutableStateOf(false) }
    var isUploadingImage by remember { mutableStateOf(false) }
    var autoSaveAfterUpload by remember { mutableStateOf(true) }

    val imageUrls = remember(imageUrl) {
        imageUrl.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

    LaunchedEffect(imageUrls) {
        imageUrls.forEach { url ->
            if (!loadedThumbnails.containsKey(url)) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        java.net.URL(url).openStream().use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                }?.let { bmp ->
                    loadedThumbnails[url] = bmp
                }
            }
        }
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var authorMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var deleteFromCloudChecked by remember { mutableStateOf(true) }

    val hasUnsavedChanges = title.trim() != record.title ||
        author.trim() != record.author ||
        accountId.trim() != record.accountId ||
        fansCount.trim() != record.fansCount ||
        worksCount.trim() != record.worksCount ||
        ipLocation.trim() != record.ipLocation ||
        bio.trim() != record.bio ||
        tags.trim() != record.tags ||
        note.trim() != record.note ||
        contentType != record.contentType ||
        imageUrl != record.imageUrl

    fun handleBackClick() {
        onBack()
    }

    BackHandler {
        handleBackClick()
    }

    val historicalAuthors = remember(allRecords) {
        allRecords
            .filter { it.author.isNotBlank() }
            .groupBy { it.author.trim() }
            .values
            .map { group ->
                group.maxByOrNull { r ->
                    listOf(r.accountId, r.fansCount, r.worksCount, r.ipLocation, r.bio)
                        .count { it.isNotBlank() }
                } ?: group.first()
            }
    }

    fun handleProfileBitmap(bitmap: Bitmap?) {
        if (bitmap == null) {
            statusMessage = "未能读取到有效的图片"
            return
        }
        previewBitmap = bitmap
        isRecognizing = true
        statusMessage = "模式 A：正在识别博主主页截图..."
        onRecognizeProfile(bitmap) { result ->
            isRecognizing = false
            result.onSuccess { extracted ->
                // Never modify title; author & tags only filled if currently blank
                if (author.isBlank() && extracted.author.isNotBlank()) author = extracted.author
                if (tags.isBlank() && extracted.tags.isNotBlank()) tags = extracted.tags
                if (autoSaveAfterUpload) {
                    statusMessage = "博主主页识别完成，正在自动保存并同步..."
                    val updatedRecord = record.copy(
                        title = title.trim(),
                        author = author.trim(),
                        accountId = accountId.trim(),
                        fansCount = fansCount.trim(),
                        worksCount = worksCount.trim(),
                        ipLocation = ipLocation.trim(),
                        bio = bio.trim(),
                        tags = tags.trim(),
                        note = note.trim(),
                        contentType = contentType,
                        imageUrl = imageUrl
                    )
                    onUpdateAndSync(updatedRecord) { ok, msg ->
                        statusMessage = if (ok) "识别完成并已自动保存同步" else msg
                    }
                }
                accountId = extracted.accountId
                fansCount = extracted.fansCount
                worksCount = extracted.worksCount
                ipLocation = extracted.ipLocation
                bio = extracted.bio
                statusMessage = "博主主页识别完成，请确认后点击「更新并同步」"
            }.onFailure { err ->
                statusMessage = "识别失败: ${err.localizedMessage ?: "未知错误"}"
            }
        }
    }

    fun handleTitleBitmap(bitmap: Bitmap?) {
        if (bitmap == null) {
            statusMessage = "未能读取到有效的图片"
            return
        }
        previewBitmap = bitmap
        isRecognizing = true
        statusMessage = "模式 B：正在识别完整标题截图..."
        onRecognizeFullTitle(bitmap) { result ->
            isRecognizing = false
            result.onSuccess { extracted ->
                // Overwrite title with whitespace-stripped fullTitle; author only if blank; never touch profile fields
                if (extracted.fullTitle.isNotBlank()) {
                    title = extracted.fullTitle.replace(Regex("""\s+"""), "")
                }
                if (author.isBlank() && extracted.author.isNotBlank()) {
                    author = extracted.author
                }
                if (extracted.isImagePost) {
                    contentType = "IMAGE_TEXT"
                }
                if (autoSaveAfterUpload) {
                    statusMessage = "完整标题识别完成，正在自动保存并同步..."
                    val updatedRecord = record.copy(
                        title = title.trim(),
                        author = author.trim(),
                        accountId = accountId.trim(),
                        fansCount = fansCount.trim(),
                        worksCount = worksCount.trim(),
                        ipLocation = ipLocation.trim(),
                        bio = bio.trim(),
                        tags = tags.trim(),
                        note = note.trim(),
                        contentType = contentType,
                        imageUrl = imageUrl
                    )
                    onUpdateAndSync(updatedRecord) { ok, msg ->
                        statusMessage = if (ok) "完整标题识别完成并已自动保存同步" else msg
                    }
                } else {
                    statusMessage = if (extracted.isImagePost) {
                        "完整标题识别完成（已自动识别为图文笔记），请确认后点击「更新并同步」"
                    } else {
                        "完整标题识别完成，请确认后点击「更新并同步」"
                    }
                }
            }.onFailure { err ->
                statusMessage = "识别失败: ${err.localizedMessage ?: "未知错误"}"
            }
        }
    }

    val profileGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) handleProfileBitmap(decodeUriToBitmap(context, uri))
    }

    val titleGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) handleTitleBitmap(decodeUriToBitmap(context, uri))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("详情与截图识别") },
                navigationIcon = {
                    IconButton(onClick = { handleBackClick() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    FilterChip(
                        selected = autoSaveAfterUpload,
                        onClick = { autoSaveAfterUpload = !autoSaveAfterUpload },
                        label = { Text("自动保存") },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            fun handleThumbnailUpload(bmp: Bitmap?) {
                if (bmp == null) {
                    statusMessage = "剪贴板或相册中没有读取到有效图片"
                    return
                }
                isUploadingImage = true
                statusMessage = "正在压缩并上传图片到 Google Drive..."
                onUploadImage(record.id, bmp) { result ->
                    isUploadingImage = false
                    result.onSuccess { url ->
                        loadedThumbnails[url] = bmp
                        val updatedUrls = (imageUrls + url).distinct()
                        val newImageUrl = updatedUrls.joinToString(",")
                        imageUrl = newImageUrl
                        if (autoSaveAfterUpload) {
                            statusMessage = "图片已上传，正在自动保存并同步..."
                            val updatedRecord = record.copy(
                                title = title.trim(),
                                author = author.trim(),
                                accountId = accountId.trim(),
                                fansCount = fansCount.trim(),
                                worksCount = worksCount.trim(),
                                ipLocation = ipLocation.trim(),
                                bio = bio.trim(),
                                tags = tags.trim(),
                                note = note.trim(),
                                contentType = contentType,
                                imageUrl = newImageUrl
                            )
                            onUpdateAndSync(updatedRecord) { ok, msg ->
                                statusMessage = if (ok) "图片已上传并自动保存同步（共 ${updatedUrls.size} 张）" else msg
                            }
                        } else {
                            statusMessage = "图片已追加（共 ${updatedUrls.size} 张），记得点击底部「保存并同步」写入表格"
                        }
                    }.onFailure { err ->
                        statusMessage = "图片上传失败: ${err.localizedMessage ?: "未知错误"}"
                    }
                }
            }

            val uploadImagePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                if (uri != null) {
                    val bmp = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                    handleThumbnailUpload(bmp)
                }
            }

            if (isRecognizing || isSyncing || isUploadingImage) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = "${record.platform} · ${record.url}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.combinedClickable(
                    onClick = {
                        runCatching { uriHandler.openUri(record.url) }
                            .onFailure { statusMessage = "无法打开链接: ${it.localizedMessage}" }
                    },
                    onLongClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("url", record.url))
                        statusMessage = "已复制链接到剪贴板"
                    }
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = contentType == "VIDEO",
                    onClick = { contentType = "VIDEO" },
                    label = { Text("视频") }
                )
                FilterChip(
                    selected = contentType == "IMAGE_TEXT",
                    onClick = { contentType = "IMAGE_TEXT" },
                    label = { Text("图文") }
                )
            }

            // Thumbnail Upload Card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "看板缩略图（上传到 Google Drive）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = autoSaveAfterUpload,
                            onCheckedChange = { autoSaveAfterUpload = it }
                        )
                        Text(
                            text = "上传完成后自动保存并同步",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handleThumbnailUpload(readBitmapFromClipboard(context)) },
                            modifier = Modifier.weight(1f),
                            enabled = !isUploadingImage && !isSyncing
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null)
                            Text(" 粘贴截图", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { uploadImagePicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            enabled = !isUploadingImage && !isSyncing
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Text(" 相册选择", maxLines = 1)
                        }
                    }
                    if (imageUrls.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(imageUrls, key = { it }) { url ->
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            previewImageUrl = url
                                        }
                                ) {
                                    val bmp = loadedThumbnails[url]
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "已上传缩略图",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = "加载中...",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            imageUrl = imageUrls.filterNot { it == url }.joinToString(",")
                                            statusMessage = "正在从云端删除该图片..."
                                            onDeleteImage(url) { _, msg ->
                                                statusMessage = "$msg（记得点击底部「保存并同步」更新表格）"
                                            }
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "删除图片",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mode A Card: Profile Screenshot
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "模式 A：识别博主主页截图",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = autoSaveAfterUpload,
                            onCheckedChange = { autoSaveAfterUpload = it }
                        )
                        Text(
                            text = "上传完成后自动保存并同步",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handleProfileBitmap(readBitmapFromClipboard(context)) },
                            modifier = Modifier.weight(1f),
                            enabled = !isRecognizing
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null)
                            Text(" 粘贴截图", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { profileGalleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            enabled = !isRecognizing
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Text(" 相册选择", maxLines = 1)
                        }
                    }
                }
            }

            // Mode B Card: Full Title Screenshot
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "模式 B：识别完整标题截图",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = autoSaveAfterUpload,
                            onCheckedChange = { autoSaveAfterUpload = it }
                        )
                        Text(
                            text = "上传完成后自动保存并同步",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handleTitleBitmap(readBitmapFromClipboard(context)) },
                            modifier = Modifier.weight(1f),
                            enabled = !isRecognizing
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null)
                            Text(" 粘贴截图", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { titleGalleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            enabled = !isRecognizing
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Text(" 相册选择", maxLines = 1)
                        }
                    }
                }
            }

            previewBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "截图预览",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentScale = ContentScale.Fit
                )
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (msg.contains("失败") || msg.contains("未能")) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            val filteredAuthors = remember(historicalAuthors, author) {
                val q = author.trim().lowercase()
                if (q.isEmpty()) historicalAuthors
                else historicalAuthors.filter {
                    it.author.lowercase().contains(q) || it.accountId.lowercase().contains(q)
                }
            }

            ExposedDropdownMenuBox(
                expanded = authorMenuExpanded && filteredAuthors.isNotEmpty(),
                onExpandedChange = { authorMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = author,
                    onValueChange = {
                        author = it
                        authorMenuExpanded = true
                    },
                    label = { Text("博主名字 (author)") },
                    trailingIcon = {
                        if (filteredAuthors.isNotEmpty()) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = authorMenuExpanded)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    singleLine = true
                )
                ExposedDropdownMenu(
                    expanded = authorMenuExpanded && filteredAuthors.isNotEmpty(),
                    onDismissRequest = { authorMenuExpanded = false }
                ) {
                    filteredAuthors.forEach { hist ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(hist.author)
                                    if (hist.accountId.isNotBlank()) {
                                        Text(
                                            text = "@${hist.accountId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            onClick = {
                                author = hist.author
                                accountId = hist.accountId
                                fansCount = hist.fansCount
                                worksCount = hist.worksCount
                                ipLocation = hist.ipLocation
                                bio = hist.bio
                                authorMenuExpanded = false
                                statusMessage = "已复用历史博主「${hist.author}」信息"
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("视频标题 (title)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = accountId,
                    onValueChange = { accountId = it },
                    label = { Text("账号ID") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = ipLocation,
                    onValueChange = { ipLocation = it },
                    label = { Text("IP属地") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fansCount,
                    onValueChange = { fansCount = it },
                    label = { Text("粉丝数") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = worksCount,
                    onValueChange = { worksCount = it },
                    label = { Text("作品数") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("博主简介 (bio)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("标签 (tags，逗号分隔)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注 (note)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val updated = record.copy(
                        title = title.trim(),
                        author = author.trim(),
                        accountId = accountId.trim(),
                        fansCount = fansCount.trim(),
                        worksCount = worksCount.trim(),
                        ipLocation = ipLocation.trim(),
                        bio = bio.trim(),
                        tags = tags.trim(),
                        note = note.trim(),
                        contentType = contentType,
                        imageUrl = imageUrl
                    )
                    onUpdateAndSync(updated) { ok, msg ->
                        statusMessage = msg
                        if (ok) onBack()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSyncing && !isRecognizing && !isUploadingImage
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null)
                Text(" 更新并同步")
            }

            OutlinedButton(
                onClick = {
                    deleteFromCloudChecked = true
                    showDeleteConfirm = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSyncing && !isRecognizing
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(" 删除记录", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (previewImageUrl != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { previewImageUrl = null }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .clickable { previewImageUrl = null }
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = loadedThumbnails[previewImageUrl]
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "大图预览",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(480.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text("图片加载中...", color = Color.White, modifier = Modifier.padding(32.dp))
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("未保存的修改") },
            text = { Text("本次编辑还没有保存，确定放弃修改并返回主页吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onBack()
                    }
                ) {
                    Text("放弃并返回", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("继续编辑")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        val isSynced = record.status == SyncStatus.SYNCED
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除记录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("确定要删除这条记录吗？")
                    if (isSynced) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(
                                checked = deleteFromCloudChecked,
                                onCheckedChange = { deleteFromCloudChecked = it }
                            )
                            Text("同时从 Google 在线表格删除")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cloud = isSynced && deleteFromCloudChecked
                        showDeleteConfirm = false
                        onDeleteRecord(record, cloud) { ok, msg ->
                            statusMessage = msg
                            if (ok) onBack()
                        }
                    }
                ) {
                    Text(
                        text = if (isSynced && deleteFromCloudChecked) "删除（含云端）" else "仅删手机记录",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

private fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (_: Exception) {
        null
    }
}

private fun readBitmapFromClipboard(context: Context): Bitmap? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    val uri = clip.getItemAt(0).uri ?: return null
    return decodeUriToBitmap(context, uri)
}
