package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.VeloPlayApp
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.theme.LocalAppTheme
import com.example.vault.VaultEntry
import com.example.vault.VaultFilterTab
import com.example.vault.VaultFolder
import com.example.vault.VaultImportAction
import com.example.vault.VaultIndex
import com.example.vault.VaultMediaType
import com.example.vault.VaultOperationResult
import com.example.vault.VaultProgressState
import com.example.vault.VaultSortMode
import com.example.vault.VaultStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EncryptedVaultView(
    vaultStorage: VaultStorageManager,
    vaultIndex: VaultIndex,
    vaultProgress: VaultProgressState,
    firstNoticeDismissed: Boolean,
    hasVaultPin: Boolean,
    bottomContentPadding: Dp,
    onDismissFirstNotice: () -> Unit,
    onOpenPhotoViewer: (List<VaultEntry>, Int) -> Unit,
    onPlayMedia: (VaultEntry, List<VaultEntry>) -> Unit,
    onOpenDocument: (VaultEntry) -> Unit,
    onRequestPickFromLibrary: () -> Unit,
    onLockVault: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSetPickingFiles: (Boolean) -> Unit,
    applyFlagSecure: Boolean = false,
    keepSecureOnDispose: Boolean = false,
    errorMessage: String? = null,
    onRetryLoad: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalAppTheme.current

    // Apply FLAG_SECURE automatically while Vault is visible.
    // Clear on dispose unless app-wide Hide Screen in Recents is enabled.
    DisposableEffect(context, applyFlagSecure, keepSecureOnDispose) {
        val window = context.findHostActivity()?.window
        if (applyFlagSecure && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else if (!keepSecureOnDispose) {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!keepSecureOnDispose) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(VaultFilterTab.ALL) }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) } // null = All, "__unfiled__" = Unfiled
    var sortMode by rememberSaveable { mutableStateOf(VaultSortMode.NEWEST) }
    var isGrid by rememberSaveable { mutableStateOf(true) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedIds.isNotEmpty()

    var pendingImportUris by remember { mutableStateOf<List<Uri>?>(null) }
    var pendingImportType by remember { mutableStateOf<VaultMediaType?>(null) }
    var pendingDeleteOriginals by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingRestoreEntries by remember { mutableStateOf<List<VaultEntry>?>(null) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameFolderTarget by remember { mutableStateOf<VaultFolder?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<VaultFolder?>(null) }
    var renameEntryTarget by remember { mutableStateOf<VaultEntry?>(null) }
    var moveFolderTargets by remember { mutableStateOf<Set<String>?>(null) }
    var deleteEntriesConfirm by remember { mutableStateOf<Set<String>?>(null) }

    var storageUsedBytes by remember(vaultIndex.entries.size) { mutableStateOf(0L) }
    LaunchedEffect(vaultIndex.entries.size) {
        storageUsedBytes = runCatching {
            vaultStorage.getVaultStorageUsedBytes()
        }.onFailure { err ->
            VeloPlayApp.recordNonFatal(context, "VaultStorageSize", err)
        }.getOrDefault(0L)
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        onSetPickingFiles(false)
        val count = pendingDeleteOriginals.size
        pendingDeleteOriginals = emptyList()
        if (result.resultCode == Activity.RESULT_OK) {
            onShowMessage("Added to Vault and removed $count original file(s).")
        } else {
            onShowMessage("Saved in Vault. Original file(s) were kept.")
        }
    }

    val restoreTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        onSetPickingFiles(false)
        val entries = pendingRestoreEntries ?: return@rememberLauncherForActivityResult
        pendingRestoreEntries = null
        if (treeUri != null) {
            scope.launch {
                val res = vaultStorage.restoreEntries(entries, customTreeUri = treeUri)
                onShowMessage(
                    when (res) {
                        is VaultOperationResult.Success -> res.message
                        is VaultOperationResult.Failure -> res.message
                    },
                )
            }
        }
    }

    fun executeImport(uris: List<Uri>, defaultType: VaultMediaType?, action: VaultImportAction) {
        if (uris.isEmpty()) return
        val folderId = selectedFolderId?.takeIf { it != UNFILED_FOLDER_ID }
        scope.launch {
            val (added, result) = vaultStorage.importUris(
                uris = uris,
                defaultType = defaultType,
                targetFolderId = folderId,
            )
            when (result) {
                is VaultOperationResult.Success -> {
                    if (action == VaultImportAction.MOVE && added.isNotEmpty()) {
                        val importedUris = added.mapNotNull { runCatching { Uri.parse(it.originalPath) }.getOrNull() }
                        val mediaStoreUris = importedUris.filter { it.authority == MediaStore.AUTHORITY }
                        val safUris = importedUris.filter { it.authority != MediaStore.AUTHORITY }
                        var safDeleted = 0
                        var safFailed = 0
                        if (safUris.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                safUris.forEach { u ->
                                    val ok = runCatching {
                                        DocumentsContract.deleteDocument(context.contentResolver, u)
                                    }.getOrDefault(false)
                                    if (ok) safDeleted++ else safFailed++
                                }
                            }
                        }
                        if (mediaStoreUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val req = runCatching {
                                MediaStore.createDeleteRequest(context.contentResolver, mediaStoreUris)
                            }.getOrNull()
                            if (req != null) {
                                pendingDeleteOriginals = mediaStoreUris
                                onSetPickingFiles(true)
                                runCatching {
                                    deleteRequestLauncher.launch(IntentSenderRequest.Builder(req.intentSender).build())
                                }.onFailure {
                                    onSetPickingFiles(false)
                                    pendingDeleteOriginals = emptyList()
                                    onShowMessage("Saved in Vault, but could not prompt to delete original(s).")
                                }
                                return@launch
                            }
                        }
                        val note = when {
                            safDeleted > 0 && safFailed == 0 && mediaStoreUris.isEmpty() ->
                                "Moved ${added.size} item(s) to Vault and removed originals."
                            mediaStoreUris.isNotEmpty() || safFailed > 0 ->
                                "Saved in Vault. Some original file(s) could not be removed and were kept."
                            else -> result.message
                        }
                        onShowMessage(note)
                    } else {
                        onShowMessage(result.message)
                    }
                }
                is VaultOperationResult.Failure -> onShowMessage(result.message)
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        onSetPickingFiles(false)
        if (uris.isNotEmpty()) {
            pendingImportType = VaultMediaType.PHOTO
            pendingImportUris = uris
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        onSetPickingFiles(false)
        if (uris.isNotEmpty()) {
            pendingImportType = VaultMediaType.VIDEO
            pendingImportUris = uris
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        onSetPickingFiles(false)
        if (uris.isNotEmpty()) {
            pendingImportType = VaultMediaType.AUDIO
            pendingImportUris = uris
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        onSetPickingFiles(false)
        if (uris.isNotEmpty()) {
            pendingImportType = null // auto-classify per MIME/extension
            pendingImportUris = uris
        }
    }

    fun shareEntries(entries: List<VaultEntry>) {
        if (entries.isEmpty()) return
        scope.launch {
            val uris = ArrayList<Uri>()
            entries.forEach { entry ->
                val temp = vaultStorage.prepareTempDecryptedDocument(entry)
                if (temp != null) {
                    val contentUri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", temp)
                    }.getOrNull()
                    if (contentUri != null) uris.add(contentUri)
                }
            }
            if (uris.isEmpty()) {
                onShowMessage("Could not prepare files for sharing.")
                return@launch
            }
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = entries.first().mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            onSetPickingFiles(true)
            runCatching {
                context.startActivity(Intent.createChooser(intent, "Share from Vault"))
            }.onFailure {
                onSetPickingFiles(false)
                onShowMessage("No app available to share.")
            }
        }
    }

    val filteredEntries = remember(vaultIndex.entries, selectedTab, selectedFolderId, sortMode, searchQuery) {
        val q = searchQuery.trim().lowercase()
        vaultIndex.entries
            .asSequence()
            .filter { entry ->
                when (selectedTab) {
                    VaultFilterTab.ALL -> true
                    VaultFilterTab.PHOTOS -> entry.mediaType == VaultMediaType.PHOTO
                    VaultFilterTab.VIDEOS -> entry.mediaType == VaultMediaType.VIDEO
                    VaultFilterTab.AUDIO -> entry.mediaType == VaultMediaType.AUDIO
                    VaultFilterTab.DOCUMENTS -> entry.mediaType == VaultMediaType.DOCUMENT
                }
            }
            .filter { entry ->
                when (selectedFolderId) {
                    null -> true
                    UNFILED_FOLDER_ID -> entry.folderId == null
                    else -> entry.folderId == selectedFolderId
                }
            }
            .filter { entry ->
                q.isBlank() || entry.displayName.lowercase().contains(q)
            }
            .let { seq ->
                when (sortMode) {
                    VaultSortMode.NEWEST -> seq.sortedByDescending { it.addedAtMs }
                    VaultSortMode.OLDEST -> seq.sortedBy { it.addedAtMs }
                    VaultSortMode.NAME_ASC -> seq.sortedBy { it.displayName.lowercase() }
                    VaultSortMode.SIZE_DESC -> seq.sortedByDescending { it.sizeBytes }
                }
            }
            .toList()
    }

    val visiblePhotos = remember(filteredEntries) {
        filteredEntries.filter { it.mediaType == VaultMediaType.PHOTO }
    }
    val visibleVideos = remember(filteredEntries) {
        filteredEntries.filter { it.mediaType == VaultMediaType.VIDEO }
    }
    val visibleAudio = remember(filteredEntries) {
        filteredEntries.filter { it.mediaType == VaultMediaType.AUDIO }
    }

    val cardRadius = theme.shapes.cardCornerDp
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Vault Top Action Header
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.size(48.dp).testTag("vault_back_btn"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        } else {
                            Spacer(Modifier.width(4.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Private Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${vaultIndex.entries.size} item${if (vaultIndex.entries.size != 1) "s" else ""} · ${formatFileSize(storageUsedBytes).ifBlank { "0 KB" }} encrypted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { showSearch = !showSearch },
                            modifier = Modifier.size(48.dp).testTag("vault_search_btn"),
                        ) {
                            Icon(
                                if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search Vault",
                            )
                        }
                        IconButton(
                            onClick = { isGrid = !isGrid },
                            modifier = Modifier.size(48.dp).testTag("vault_layout_toggle_btn"),
                        ) {
                            Icon(
                                if (isGrid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = "Toggle grid or list",
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.size(48.dp).testTag("vault_sort_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                VaultSortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mode.label,
                                                fontWeight = if (mode == sortMode) FontWeight.Bold else FontWeight.Medium,
                                                color = if (mode == sortMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        onClick = {
                                            sortMode = mode
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showHeaderMenu = true },
                                modifier = Modifier.size(48.dp).testTag("vault_header_more_btn"),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Vault options")
                            }
                            DropdownMenu(
                                expanded = showHeaderMenu,
                                onDismissRequest = { showHeaderMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("New Vault Folder", fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        showCreateFolderDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Encrypted Backup", fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Rounded.CloudUpload, null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        if (!hasVaultPin) {
                                            onShowMessage("Set a Vault PIN first to protect your backup.")
                                        } else {
                                            onExportBackup()
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Import Backup", fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Rounded.CloudDownload, null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        onImportBackup()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Lock Vault Now", fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                    onClick = {
                                        showHeaderMenu = false
                                        onLockVault()
                                    },
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search encrypted Vault...") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(cardRadius.coerceAtLeast(12.dp)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("vault_search_input"),
                        )
                    }

                    // Filter tabs: All / Photos / Videos / Audio / Documents
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab.ordinal,
                        edgePadding = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ) {
                        VaultFilterTab.entries.forEach { tab ->
                            Tab(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                text = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Progress banner (encrypt/restore/backup)
            AnimatedVisibility(visible = vaultProgress.active, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("vault_progress_banner"),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val pct = if (vaultProgress.fraction.isFinite()) {
                                    (vaultProgress.fraction * 100f).toInt().coerceIn(0, 100)
                                } else 0
                                Text(
                                    text = "${vaultProgress.label} (${vaultProgress.currentItem}/${vaultProgress.totalItems}) · $pct%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (vaultProgress.detail.isNotBlank()) {
                                    Text(
                                        text = vaultProgress.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            TextButton(
                                onClick = { vaultStorage.requestCancel() },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("vault_cancel_job_btn"),
                            ) {
                                Text("Cancel", fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        val safeFrac = if (vaultProgress.fraction.isFinite()) vaultProgress.fraction.coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(
                            progress = { safeFrac },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }

            // First-time notice & uninstall warning
            if (!firstNoticeDismissed) {
                Surface(
                    color = surfaceBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(cardRadius),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("How Your Vault Works", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Files added here are encrypted inside VeloPlay's private app storage using Android Keystore keys and hidden from the library, search, recents, and notifications. Uninstalling VeloPlay or clearing app data permanently deletes them—export an encrypted backup regularly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = onDismissFirstNotice,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("vault_notice_got_it_btn"),
                            ) {
                                Text("Got it", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Folder chips bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "folder_all") {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { selectedFolderId = null },
                        label = { Text("All Folders", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                item(key = "folder_unfiled") {
                    FilterChip(
                        selected = selectedFolderId == UNFILED_FOLDER_ID,
                        onClick = { selectedFolderId = UNFILED_FOLDER_ID },
                        label = { Text("Unfiled", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                items(vaultIndex.folders, key = { it.id }) { folder ->
                    var chipMenu by remember { mutableStateOf(false) }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedFolderId == folder.id) MaterialTheme.colorScheme.secondaryContainer else surfaceBg,
                            border = BorderStroke(
                                1.dp,
                                if (selectedFolderId == folder.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .combinedClickable(
                                    onClick = { selectedFolderId = folder.id },
                                    onLongClick = { chipMenu = true },
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(folder.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        DropdownMenu(expanded = chipMenu, onDismissRequest = { chipMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename Folder", fontWeight = FontWeight.Bold) },
                                onClick = {
                                    chipMenu = false
                                    renameFolderTarget = folder
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Folder", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    chipMenu = false
                                    deleteFolderTarget = folder
                                },
                            )
                        }
                    }
                }
                item(key = "folder_new_btn") {
                    FilterChip(
                        selected = false,
                        onClick = { showCreateFolderDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("New", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("vault_new_folder_btn"),
                    )
                }
            }

            // Multi-select contextual bar
            AnimatedVisibility(visible = selectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                val chosen = vaultIndex.entries.filter { it.id in selectedIds }
                                selectedIds = emptySet()
                                scope.launch {
                                    val res = vaultStorage.restoreEntries(chosen)
                                    onShowMessage(
                                        when (res) {
                                            is VaultOperationResult.Success -> res.message
                                            is VaultOperationResult.Failure -> res.message
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.size(48.dp).testTag("vault_multi_restore_btn"),
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = "Restore selected")
                        }
                        IconButton(
                            onClick = { moveFolderTargets = selectedIds },
                            modifier = Modifier.size(48.dp).testTag("vault_multi_move_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move to folder")
                        }
                        IconButton(
                            onClick = {
                                val chosen = vaultIndex.entries.filter { it.id in selectedIds }
                                selectedIds = emptySet()
                                shareEntries(chosen)
                            },
                            modifier = Modifier.size(48.dp).testTag("vault_multi_share_btn"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                        }
                        IconButton(
                            onClick = { deleteEntriesConfirm = selectedIds },
                            modifier = Modifier.size(48.dp).testTag("vault_multi_delete_btn"),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Visible error state with Retry (never leave a blank/black screen)
            if (!errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = surfaceBg,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(cardRadius.coerceAtLeast(16.dp)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("vault_error_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "Could Not Load Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onRetryLoad,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("vault_retry_btn"),
                            ) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp),
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) "No Matching Vault Files" else "Your Vault is Empty",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "Try a different search term or folder."
                            } else {
                                "Tap the + button below to encrypt photos, videos, audio, or documents inside VeloPlay."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (isGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomContentPadding + 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    gridItems(filteredEntries, key = { it.id }) { entry ->
                        val isSelected = entry.id in selectedIds
                        VaultGridCard(
                            entry = entry,
                            vaultStorage = vaultStorage,
                            isSelected = isSelected,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                                } else {
                                    when (entry.mediaType) {
                                        VaultMediaType.PHOTO -> {
                                            val idx = visiblePhotos.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)
                                            onOpenPhotoViewer(visiblePhotos, idx)
                                        }
                                        VaultMediaType.VIDEO -> onPlayMedia(entry, visibleVideos)
                                        VaultMediaType.AUDIO -> onPlayMedia(entry, visibleAudio)
                                        VaultMediaType.DOCUMENT -> onOpenDocument(entry)
                                    }
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                            },
                            onRestorePublic = {
                                scope.launch {
                                    val res = vaultStorage.restoreEntries(listOf(entry))
                                    onShowMessage(
                                        when (res) {
                                            is VaultOperationResult.Success -> res.message
                                            is VaultOperationResult.Failure -> res.message
                                        },
                                    )
                                }
                            },
                            onRestoreSaf = {
                                pendingRestoreEntries = listOf(entry)
                                onSetPickingFiles(true)
                                runCatching { restoreTreeLauncher.launch(null) }
                                    .onFailure {
                                        onSetPickingFiles(false)
                                        pendingRestoreEntries = null
                                        onShowMessage("Could not open folder picker.")
                                    }
                            },
                            onMoveToFolder = { moveFolderTargets = setOf(entry.id) },
                            onRename = { renameEntryTarget = entry },
                            onShare = { shareEntries(listOf(entry)) },
                            onDelete = { deleteEntriesConfirm = setOf(entry.id) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomContentPadding + 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val isSelected = entry.id in selectedIds
                        VaultListRow(
                            entry = entry,
                            vaultStorage = vaultStorage,
                            isSelected = isSelected,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                                } else {
                                    when (entry.mediaType) {
                                        VaultMediaType.PHOTO -> {
                                            val idx = visiblePhotos.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)
                                            onOpenPhotoViewer(visiblePhotos, idx)
                                        }
                                        VaultMediaType.VIDEO -> onPlayMedia(entry, visibleVideos)
                                        VaultMediaType.AUDIO -> onPlayMedia(entry, visibleAudio)
                                        VaultMediaType.DOCUMENT -> onOpenDocument(entry)
                                    }
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                            },
                            onRestorePublic = {
                                scope.launch {
                                    val res = vaultStorage.restoreEntries(listOf(entry))
                                    onShowMessage(
                                        when (res) {
                                            is VaultOperationResult.Success -> res.message
                                            is VaultOperationResult.Failure -> res.message
                                        },
                                    )
                                }
                            },
                            onRestoreSaf = {
                                pendingRestoreEntries = listOf(entry)
                                onSetPickingFiles(true)
                                runCatching { restoreTreeLauncher.launch(null) }
                                    .onFailure {
                                        onSetPickingFiles(false)
                                        pendingRestoreEntries = null
                                        onShowMessage("Could not open folder picker.")
                                    }
                            },
                            onMoveToFolder = { moveFolderTargets = setOf(entry.id) },
                            onRename = { renameEntryTarget = entry },
                            onShare = { shareEntries(listOf(entry)) },
                            onDelete = { deleteEntriesConfirm = setOf(entry.id) },
                        )
                    }
                }
            }
        }

        // Theme-styled floating "+" button with import menu
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomContentPadding + 16.dp),
        ) {
            FloatingActionButton(
                onClick = { showAddMenu = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(theme.shapes.buttonCornerDp.coerceAtLeast(16.dp)),
                modifier = Modifier.testTag("vault_add_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add files to Vault")
            }
            DropdownMenu(
                expanded = showAddMenu,
                onDismissRequest = { showAddMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Photos", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Rounded.Image, null) },
                    onClick = {
                        showAddMenu = false
                        onSetPickingFiles(true)
                        runCatching {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }.onFailure { err ->
                            VeloPlayApp.recordNonFatal(context, "VaultPhotoPicker", err)
                            onSetPickingFiles(false)
                            onShowMessage("Photo picker unavailable.")
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text("Videos", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Rounded.VideoLibrary, null) },
                    onClick = {
                        showAddMenu = false
                        onSetPickingFiles(true)
                        runCatching {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }.onFailure { err ->
                            VeloPlayApp.recordNonFatal(context, "VaultVideoPicker", err)
                            onSetPickingFiles(false)
                            onShowMessage("Video picker unavailable.")
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text("Audio", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Rounded.AudioFile, null) },
                    onClick = {
                        showAddMenu = false
                        onSetPickingFiles(true)
                        runCatching { audioPicker.launch(arrayOf("audio/*")) }
                            .onFailure { err ->
                                VeloPlayApp.recordNonFatal(context, "VaultAudioPicker", err)
                                onSetPickingFiles(false)
                                onShowMessage("Audio picker unavailable.")
                            }
                    },
                )
                DropdownMenuItem(
                    text = { Text("Documents / Files", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Rounded.Description, null) },
                    onClick = {
                        showAddMenu = false
                        onSetPickingFiles(true)
                        runCatching { docPicker.launch(arrayOf("*/*")) }
                            .onFailure { err ->
                                VeloPlayApp.recordNonFatal(context, "VaultDocPicker", err)
                                onSetPickingFiles(false)
                                onShowMessage("File picker unavailable.")
                            }
                    },
                )
                DropdownMenuItem(
                    text = { Text("From library", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Rounded.LibraryMusic, null) },
                    onClick = {
                        showAddMenu = false
                        onRequestPickFromLibrary()
                    },
                )
            }
        }
    }

    // Move vs Copy dialog after picking files
    pendingImportUris?.let { uris ->
        AlertDialog(
            onDismissRequest = { pendingImportUris = null },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Add ${uris.size} file${if (uris.size != 1) "s" else ""} to Vault?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Choose whether to move (encrypt and request removing the original) or copy (keep the original outside the Vault).")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val type = pendingImportType
                        pendingImportUris = null
                        executeImport(uris, type, VaultImportAction.MOVE)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("vault_import_move_btn"),
                ) {
                    Text("Move (hide original)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        val type = pendingImportType
                        pendingImportUris = null
                        executeImport(uris, type, VaultImportAction.COPY)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("vault_import_copy_btn"),
                ) {
                    Text("Copy", fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showCreateFolderDialog) {
        VaultTextPromptDialog(
            title = "New Vault Folder",
            initialText = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                showCreateFolderDialog = false
                scope.launch { vaultStorage.createFolder(name) }
            },
            onDismiss = { showCreateFolderDialog = false },
        )
    }

    renameFolderTarget?.let { folder ->
        VaultTextPromptDialog(
            title = "Rename Folder",
            initialText = folder.name,
            confirmLabel = "Save",
            onConfirm = { name ->
                renameFolderTarget = null
                scope.launch { vaultStorage.renameFolder(folder.id, name) }
            },
            onDismiss = { renameFolderTarget = null },
        )
    }

    deleteFolderTarget?.let { folder ->
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text("Delete folder \"${folder.name}\"?", fontWeight = FontWeight.Bold) },
            text = { Text("Files inside this folder will stay encrypted in your Vault under Unfiled.") },
            confirmButton = {
                Button(
                    onClick = {
                        val id = folder.id
                        deleteFolderTarget = null
                        if (selectedFolderId == id) selectedFolderId = null
                        scope.launch { vaultStorage.deleteFolder(id) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) { Text("Cancel") }
            },
        )
    }

    renameEntryTarget?.let { entry ->
        VaultTextPromptDialog(
            title = "Rename File",
            initialText = entry.displayName,
            confirmLabel = "Rename",
            onConfirm = { name ->
                renameEntryTarget = null
                scope.launch { vaultStorage.renameEntry(entry.id, name) }
            },
            onDismiss = { renameEntryTarget = null },
        )
    }

    moveFolderTargets?.let { ids ->
        AlertDialog(
            onDismissRequest = { moveFolderTargets = null },
            title = { Text("Move ${ids.size} item(s) to folder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            moveFolderTargets = null
                            selectedIds = emptySet()
                            scope.launch { vaultStorage.moveEntriesToFolder(ids, null) }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text("Unfiled", fontWeight = FontWeight.Bold)
                        }
                    }
                    vaultIndex.folders.forEach { folder ->
                        TextButton(
                            onClick = {
                                moveFolderTargets = null
                                selectedIds = emptySet()
                                scope.launch { vaultStorage.moveEntriesToFolder(ids, folder.id) }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text(folder.name, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveFolderTargets = null }) { Text("Close") }
            },
        )
    }

    deleteEntriesConfirm?.let { ids ->
        AlertDialog(
            onDismissRequest = { deleteEntriesConfirm = null },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete ${ids.size} encrypted file(s)?", fontWeight = FontWeight.Bold) },
            text = { Text("This permanently removes the selected files from your Private Vault. This cannot be undone unless you have an exported backup.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteEntriesConfirm = null
                        selectedIds = emptySet()
                        scope.launch {
                            val removed = vaultStorage.deleteEntries(ids)
                            onShowMessage("Deleted $removed item(s) from Vault.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteEntriesConfirm = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultGridCard(
    entry: VaultEntry,
    vaultStorage: VaultStorageManager,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRestorePublic: () -> Unit,
    onRestoreSaf: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val theme = LocalAppTheme.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(theme.shapes.cardCornerDp.coerceAtLeast(10.dp)),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                VaultThumbnailImage(entry = entry, vaultStorage = vaultStorage, modifier = Modifier.fillMaxSize())
                if (entry.mediaType == VaultMediaType.VIDEO && entry.durationMs > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    ) {
                        Text(
                            text = formatDuration(entry.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
                if (selectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(22.dp)
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape),
                    )
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "Item actions",
                            tint = Color.White,
                            modifier = Modifier.background(Color.Black.copy(alpha = 0.42f), CircleShape).padding(3.dp),
                        )
                    }
                    VaultEntryMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onOpen = onClick,
                        onRestorePublic = onRestorePublic,
                        onRestoreSaf = onRestoreSaf,
                        onMoveToFolder = onMoveToFolder,
                        onRename = onRename,
                        onShare = onShare,
                        onDelete = onDelete,
                    )
                }
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entry.mediaType.label} · ${formatFileSize(entry.sizeBytes).ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultListRow(
    entry: VaultEntry,
    vaultStorage: VaultStorageManager,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRestorePublic: () -> Unit,
    onRestoreSaf: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val theme = LocalAppTheme.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(theme.shapes.cardCornerDp.coerceAtLeast(10.dp)),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                VaultThumbnailImage(entry = entry, vaultStorage = vaultStorage, modifier = Modifier.fillMaxSize())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val durPart = if (entry.durationMs > 0L) " · ${formatDuration(entry.durationMs)}" else ""
                Text(
                    text = "${entry.mediaType.label} · ${formatFileSize(entry.sizeBytes).ifBlank { "—" }}$durPart",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Item actions")
                }
                VaultEntryMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onOpen = onClick,
                    onRestorePublic = onRestorePublic,
                    onRestoreSaf = onRestoreSaf,
                    onMoveToFolder = onMoveToFolder,
                    onRename = onRename,
                    onShare = onShare,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun VaultEntryMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRestorePublic: () -> Unit,
    onRestoreSaf: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open", fontWeight = FontWeight.Bold) },
            onClick = { onDismiss(); onOpen() },
        )
        DropdownMenuItem(
            text = { Text("Restore to Public Folder", fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Rounded.Restore, null) },
            onClick = { onDismiss(); onRestorePublic() },
        )
        DropdownMenuItem(
            text = { Text("Restore to Chosen Folder…", fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
            onClick = { onDismiss(); onRestoreSaf() },
        )
        DropdownMenuItem(
            text = { Text("Move to Vault Folder", fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
            onClick = { onDismiss(); onMoveToFolder() },
        )
        DropdownMenuItem(
            text = { Text("Rename", fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
            onClick = { onDismiss(); onRename() },
        )
        DropdownMenuItem(
            text = { Text("Share", fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Rounded.Share, null) },
            onClick = { onDismiss(); onShare() },
        )
        DropdownMenuItem(
            text = { Text("Delete Permanently", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
private fun VaultThumbnailImage(
    entry: VaultEntry,
    vaultStorage: VaultStorageManager,
    modifier: Modifier = Modifier,
) {
    var imageBitmap by remember(entry.id, entry.thumbFileName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(entry.id, entry.thumbFileName) {
        if (entry.thumbFileName == null) return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            val bytes = vaultStorage.readDecryptedThumbnail(entry) ?: return@withContext null
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
        imageBitmap = bmp
    }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap!!,
            contentDescription = entry.displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        val icon: ImageVector = when (entry.mediaType) {
            VaultMediaType.PHOTO -> Icons.Rounded.Image
            VaultMediaType.VIDEO -> Icons.Rounded.VideoLibrary
            VaultMediaType.AUDIO -> Icons.Rounded.AudioFile
            VaultMediaType.DOCUMENT -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = entry.displayName, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun VaultTextPromptDialog(
    title: String,
    initialText: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        },
    )
}

private const val UNFILED_FOLDER_ID = "__unfiled__"

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
