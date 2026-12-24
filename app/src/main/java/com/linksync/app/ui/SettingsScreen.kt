package com.linksync.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.linksync.app.data.prefs.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    uiState: MainUiState,
    onSave: (String, String, String) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onPullAllFromCloud: ((String) -> Unit) -> Unit,
    onClearAllRecords: () -> Unit,
    onBack: () -> Unit
) {
    var webAppUrl by remember(settings.webAppUrl) { mutableStateOf(settings.webAppUrl) }
    var token by remember(settings.token) { mutableStateOf(settings.token) }
    var geminiApiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("云端同步设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = webAppUrl,
                onValueChange = { webAppUrl = it },
                label = { Text("Apps Script Web App URL") },
                placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                maxLines = 3
            )

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("访问密钥 (Token)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = geminiApiKey,
                onValueChange = { geminiApiKey = it },
                label = { Text("Gemini API Key（用于截图识别）") },
                placeholder = { Text("AIza...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onSave(webAppUrl, token, geminiApiKey) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("保存设置")
                }

                OutlinedButton(
                    onClick = { onTestConnection(webAppUrl, token) },
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.isTestingConnection
                ) {
                    Text(if (uiState.isTestingConnection) "测试中..." else "测试连接")
                }
            }

            uiState.testConnectionResult?.let { resultMsg ->
                Text(
                    text = resultMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (resultMsg.contains("成功") || resultMsg.contains("已保存")) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            var pullResult by remember { mutableStateOf<String?>(null) }
            OutlinedButton(
                onClick = { onPullAllFromCloud { pullResult = it } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isSyncing
            ) {
                Text(if (uiState.isSyncing) "正在从云端拉取..." else "从云端拉取全部记录")
            }
            pullResult?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (msg.contains("已从云端拉取")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            var showClearConfirm by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("一键清空本地历史记录", color = MaterialTheme.colorScheme.error)
            }

            if (showClearConfirm) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text("确认清空") },
                    text = { Text("确定要清空手机本地的所有历史记录吗？（云端表格数据保留，之后可从云端拉回）") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                showClearConfirm = false
                                onClearAllRecords()
                            }
                        ) {
                            Text("确定清空", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showClearConfirm = false }) {
                            Text("取消")
                        }
                    }
                )
            }
        }
    }
}
