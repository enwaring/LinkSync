package com.linksync.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.linksync.app.data.model.LinkRecord
import com.linksync.app.ui.DetailScreen
import com.linksync.app.ui.HomeScreen
import com.linksync.app.ui.MainViewModel
import com.linksync.app.ui.SettingsScreen
import com.linksync.app.ui.theme.LinkSyncTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        handleShareIntent(intent)

        setContent {
            LinkSyncTheme {
                val uiState by viewModel.uiState.collectAsState()
                val settings by viewModel.settings.collectAsState()
                val records by viewModel.records.collectAsState()
                var showSettings by remember { mutableStateOf(false) }
                var selectedRecord by remember { mutableStateOf<LinkRecord?>(null) }

                when {
                    showSettings -> {
                        SettingsScreen(
                            settings = settings,
                            uiState = uiState,
                            onSave = viewModel::saveConnectionSettings,
                            onTestConnection = viewModel::testConnection,
                            onPullAllFromCloud = viewModel::pullAllFromCloud,
                            onClearAllRecords = viewModel::clearAllRecords,
                            onBack = { showSettings = false }
                        )
                    }
                    selectedRecord != null -> {
                        DetailScreen(
                            record = selectedRecord!!,
                            allRecords = records,
                            isSyncing = uiState.isSyncing,
                            onRecognizeProfile = viewModel::recognizeProfileScreenshot,
                            onRecognizeFullTitle = viewModel::recognizeFullTitleScreenshot,
                            onUploadImage = viewModel::uploadRecordImage,
                            onDeleteImage = viewModel::deleteRecordImage,
                            onUpdateAndSync = viewModel::updateRecordAndSync,
                            onDeleteRecord = { target, cloud, onDone ->
                                viewModel.deleteRecord(target, cloud, onDone)
                            },
                            onBack = { selectedRecord = null }
                        )
                    }
                    else -> {
                        HomeScreen(
                            uiState = uiState,
                            settings = settings,
                            records = records,
                            onToggleAutoCapture = viewModel::setAutoCaptureEnabled,
                            onManualInputChange = viewModel::updateManualInput,
                            onPasteAndSync = {
                                viewModel.submitManualLink { syncedRecord ->
                                    selectedRecord = syncedRecord
                                }
                            },
                            onSyncAllPending = viewModel::syncAllPending,
                            onDeleteRecord = viewModel::deleteRecord,
                            onClearAllRecords = viewModel::clearAllRecords,
                            onSelectRecord = { selectedRecord = it },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenSettings = { showSettings = true },
                            onClearBanner = viewModel::clearBanner
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    /**
     * Android 10+ (API 29+) restricts background clipboard access.
     * Reading ClipboardManager when hasFocus == true ensures reliable access on Android 10-15.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val clipboardText = readClipboardText()
            viewModel.onClipboardTextDetected(clipboardText)
        }
    }

    private fun readClipboardText(): String? {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.onSharedTextReceived(sharedText)
        }
    }
}
