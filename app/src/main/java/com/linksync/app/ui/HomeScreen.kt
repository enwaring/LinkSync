package com.linksync.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.data.model.SyncStatus
import com.linksync.app.data.prefs.AppSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: MainUiState,
    settings: AppSettings,
    records: List<LinkRecord>,
    onToggleAutoCapture: (Boolean) -> Unit,
    onManualInputChange: (String) -> Unit,
    onPasteAndSync: () -> Unit,
    onSyncAllPending: () -> Unit,
    onDeleteRecord: (LinkRecord, Boolean) -> Unit,
    onClearAllRecords: () -> Unit,
    onSelectRecord: (LinkRecord) -> Unit,
    onToggleFavorite: (LinkRecord) -> Unit,
    onOpenSettings: () -> Unit,
    onClearBanner: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDeleteRecord by remember { mutableStateOf<LinkRecord?>(null) }
    var deleteFromCloudChecked by remember { mutableStateOf(true) }

    LaunchedEffect(uiState.bannerMessage) {
        uiState.bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearBanner()
        }
    }

    val pendingCount = records.count { it.status == SyncStatus.PENDING || it.status == SyncStatus.FAILED }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LinkSync 视频链接助手") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "设置")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        var searchQuery by remember { mutableStateOf("") }
        var onlyFavorites by remember { mutableStateOf(false) }
        val filteredRecords = remember(records, searchQuery, onlyFavorites) {
            val q = searchQuery.trim().lowercase()
            records.filter { r ->
                val matchesFav = !onlyFavorites || r.isFavorite
                val matchesQuery = q.isEmpty() || (
                    r.title.lowercase().contains(q) ||
                        r.author.lowercase().contains(q) ||
                        r.tags.lowercase().contains(q) ||
                        r.note.lowercase().contains(q) ||
                        r.platform.lowercase().contains(q) ||
                        r.url.lowercase().contains(q)
                    )
                matchesFav && matchesQuery
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (uiState.isSyncing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Auto-capture & live status card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "自动采集并同步",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "打开 App 时自动识别剪贴板链接并上传",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoCaptureEnabled,
                                onCheckedChange = onToggleAutoCapture
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val capture = uiState.currentCapture
                        if (capture.url.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text(capture.platform) }
                                )
                                StatusBadge(status = capture.status ?: SyncStatus.PENDING)
                            }
                            Text(
                                text = capture.url,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = capture.statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = capture.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Manual input card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "手动补充 / 粘贴链接",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = uiState.manualInput,
                            onValueChange = onManualInputChange,
                            label = { Text("粘贴抖音/小红书口令或链接") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                        val context = androidx.compose.ui.platform.LocalContext.current
                        Button(
                            onClick = {
                                if (uiState.manualInput.isBlank()) {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clipText.isNotBlank()) {
                                        onManualInputChange(clipText)
                                    }
                                }
                                onPasteAndSync()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !uiState.isSyncing
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("粘贴并同步")
                        }
                    }
                }
            }

            // Queue header + Sync All button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "历史记录 (${records.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (records.isNotEmpty()) {
                            FilterChip(
                                selected = onlyFavorites,
                                onClick = { onlyFavorites = !onlyFavorites },
                                label = { Text("收藏夹 (${records.count { it.isFavorite }})") }
                            )
                            OutlinedButton(
                                onClick = { records.randomOrNull()?.let(onSelectRecord) }
                            ) {
                                Text("随机复盘")
                            }
                        }
                        if (pendingCount > 0) {
                            OutlinedButton(
                                onClick = onSyncAllPending,
                                enabled = !uiState.isSyncing
                            ) {
                                Text("补传 ($pendingCount)")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索标题、博主、标签、备注或链接...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "清空搜索")
                            }
                        }
                    },
                    singleLine = true
                )
            }

            items(filteredRecords, key = { it.id }) { record ->
                RecordItemCard(
                    record = record,
                    onClick = { onSelectRecord(record) },
                    onToggleFavorite = { onToggleFavorite(record) },
                    onDelete = {
                        deleteFromCloudChecked = true
                        pendingDeleteRecord = record
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("确认清空") },
            text = { Text("仅清空手机本地历史记录，不影响 Google 在线表格") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllRecords()
                    }
                ) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    pendingDeleteRecord?.let { target ->
        val isSynced = target.status == SyncStatus.SYNCED
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text("删除记录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("确定要删除这条记录吗？")
                    if (isSynced) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                        pendingDeleteRecord = null
                        onDeleteRecord(target, cloud)
                    }
                ) {
                    Text(
                        text = if (isSynced && deleteFromCloudChecked) "删除（含云端）" else "仅删手机记录",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun RecordItemCard(
    record: LinkRecord,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = record.platform,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusBadge(status = record.status)
                    if (record.contentType == "IMAGE_TEXT") {
                        Badge(containerColor = Color(0xFF7B1FA2), contentColor = Color.White) {
                            Text(
                                text = "图文",
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (record.imageUrl.isNotBlank()) {
                        Badge(containerColor = Color(0xFF0288D1), contentColor = Color.White) {
                            Text(
                                text = "已传图",
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (record.author.isNotBlank()) {
                        Text(
                            text = "@${record.author}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (record.tags.isNotBlank()) {
                        Text(
                            text = record.tags,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                if (record.title.isNotBlank()) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = record.url,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatLocalTime(record.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.note.isNotBlank()) {
                    Text(
                        text = "备注: ${record.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (record.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "收藏",
                    tint = if (record.isFavorite) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private val LOCAL_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

private fun formatLocalTime(isoTimestamp: String): String {
    return try {
        LOCAL_TIME_FORMATTER.format(Instant.parse(isoTimestamp))
    } catch (_: Exception) {
        isoTimestamp
    }
}

@Composable
private fun StatusBadge(status: SyncStatus) {
    val (label, containerColor) = when (status) {
        SyncStatus.SYNCED -> "已同步" to Color(0xFF2E7D32)
        SyncStatus.PENDING -> "待同步" to Color(0xFFED6C02)
        SyncStatus.FAILED -> "同步失败" to Color(0xFFD32F2F)
    }
    Badge(containerColor = containerColor, contentColor = Color.White) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}
