package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.vault.VaultEntry
import com.example.vault.VaultStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen swipeable & pinch-to-zoom photo viewer for encrypted Vault photos.
 * Images are decrypted directly into memory on Dispatchers.IO; zero plaintext files touch disk.
 */
@Composable
fun VaultPhotoPagerViewer(
    photos: List<VaultEntry>,
    initialIndex: Int,
    vaultStorage: VaultStorageManager,
    onClose: () -> Unit,
    onDelete: (VaultEntry) -> Unit,
    onShare: (VaultEntry) -> Unit,
) {
    if (photos.isEmpty()) {
        onClose()
        return
    }
    BackHandler { onClose() }
    val safeInitial = initialIndex.coerceIn(0, photos.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { photos.size })
    val currentPhoto = photos.getOrNull(pagerState.currentPage) ?: photos.first()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("vault_photo_viewer"),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val entry = photos[page]
            VaultZoomablePhotoPage(
                entry = entry,
                vaultStorage = vaultStorage,
            )
        }

        // Top overlay bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.56f))
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(48.dp).testTag("vault_photo_close_btn"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "${pagerState.currentPage + 1}/${photos.size}  ${currentPhoto.displayName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onShare(currentPhoto) },
                modifier = Modifier.size(48.dp).testTag("vault_photo_share_btn"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
            }
            IconButton(
                onClick = { onDelete(currentPhoto) },
                modifier = Modifier.size(48.dp).testTag("vault_photo_delete_btn"),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun VaultZoomablePhotoPage(
    entry: VaultEntry,
    vaultStorage: VaultStorageManager,
) {
    var bitmap by remember(entry.id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(entry.id) { mutableStateOf(true) }
    var scale by remember(entry.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(entry.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(entry.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(entry.id) {
        loading = true
        val decoded = withContext(Dispatchers.IO) {
            val bytes = vaultStorage.readDecryptedImageBytes(entry)
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    var sample = 1
                    while (opts.outWidth / sample > 2048 || opts.outHeight / sample > 2048) sample *= 2
                    val readOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, readOpts)?.asImageBitmap()
                }.getOrNull()
            } else null
        }
        bitmap = decoded
        loading = false
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val safeZoom = if (zoomChange.isFinite()) zoomChange else 1f
        val nextScale = (scale * safeZoom).coerceIn(1f, 5f)
        scale = nextScale
        if (nextScale > 1.02f) {
            val dx = if (panChange.x.isFinite()) panChange.x else 0f
            val dy = if (panChange.y.isFinite()) panChange.y else 0f
            offsetX = (offsetX + dx).coerceIn(-1200f, 1200f)
            offsetY = (offsetY + dy).coerceIn(-1200f, 1200f)
        } else {
            offsetX = 0f
            offsetY = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(entry.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .transformable(state = transformState, canPan = { scale > 1.05f }),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> CircularProgressIndicator(color = Color.White)
            bitmap != null -> Image(
                bitmap = bitmap!!,
                contentDescription = entry.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    },
            )
            else -> Text(
                text = "Could not decrypt photo.",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
