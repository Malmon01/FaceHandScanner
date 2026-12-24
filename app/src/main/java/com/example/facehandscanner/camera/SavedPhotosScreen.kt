package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.storage.SavedPhotoStore
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gregorian year, Thai month name. */
internal fun savedPhotoDate(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern("d MMM uuuu HH:mm", Locale.forLanguageTag("th-TH")).format(Instant.ofEpochMilli(ms).atZone(zone))

private data class SavedPhotos(val faces: List<SavedPhotoStore.SavedFacePhoto>, val hands: List<SavedHandImage>, val anyFile: Boolean)

private class PendingDelete(val title: String, val text: String, val confirm: String, val kind: String, val action: () -> Boolean)

/** 2026-12-24 (user approved): saved face and hand photos, with delete per item or all. Every delete asks first. */
@Composable
internal fun SavedPhotosScreen(
    loadHands: suspend () -> List<SavedHandImage>,
    onOpenHand: (SavedHandImage) -> Unit,
    onChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context) { SavedPhotoStore(context.applicationContext.filesDir) }
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<SavedPhotos?>(null) }
    // Faces and hands have their own tab and scroll position. The first load opens on hands only when there are no faces.
    var showHands by remember { mutableStateOf<Boolean?>(null) }
    val faceScroll = rememberLazyListState()
    val handScroll = rememberLazyListState()
    var message by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingDelete?>(null) }
    var openFace by remember { mutableStateOf<SavedPhotoStore.SavedFacePhoto?>(null) }
    var openHand by remember { mutableStateOf<SavedHandImage?>(null) }

    suspend fun reload() {
        try {
            val loaded = withContext(Dispatchers.IO) { SavedPhotos(store.faces(), loadHands(), store.hasAnyFile()) }
            if (showHands == null) showHands = loaded.faces.isEmpty() && loaded.hands.isNotEmpty()
            photos = loaded
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "event=load_failed type=${error.javaClass.simpleName}")
            // Delete all stays available when the list itself cannot be read.
            photos = SavedPhotos(emptyList(), emptyList(), true)
            message = SavedPhotosText.LOAD_FAILED
        }
    }

    fun delete(request: PendingDelete) {
        if (deleting) return
        deleting = true
        pending = null
        openFace = null
        openHand = null
        message = null
        scope.launch {
            try {
                val deleted = withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { request.action() }.getOrDefault(false)
                }
                Log.i(TAG, "event=delete kind=${request.kind} success=$deleted")
                if (!deleted) message = SavedPhotosText.DELETE_FAILED
                onChanged()
                reload()
            } finally {
                deleting = false
            }
        }
    }

    fun askFace(photo: SavedPhotoStore.SavedFacePhoto) {
        pending = PendingDelete(SavedPhotosText.DELETE_FACE_TITLE, SavedPhotosText.DELETE_FACE_TEXT, SavedPhotosText.DELETE, "face") {
            store.deleteFace(photo)
        }
    }

    fun askHand(image: SavedHandImage) {
        pending = PendingDelete(SavedPhotosText.DELETE_HAND_TITLE, SavedPhotosText.DELETE_HAND_TEXT, SavedPhotosText.DELETE, "hand") {
            image.deleteFiles()
        }
    }

    LaunchedEffect(Unit) { reload() }

    val danger = MaterialTheme.colorScheme.error
    val close = { if (!deleting) onDismiss() }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        val view = LocalView.current
        val lightBackground = MaterialTheme.colorScheme.background.luminance() > .5f
        SideEffect {
            // Dark status bar icons on the light list, light icons in dark mode.
            (view.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = lightBackground
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(SavedPhotosText.TITLE, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(close, enabled = !deleting) { Text(SavedPhotosText.CLOSE) }
                }
                message?.let { Text(it, Modifier.padding(bottom = 8.dp), color = danger) }
                if (deleting) Text(SavedPhotosText.DELETING, Modifier.padding(bottom = 8.dp))
                val list = photos
                val hands = showHands == true
                if (list != null && (list.faces.isNotEmpty() || list.hands.isNotEmpty())) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                        ScanModeButton(SavedPhotosText.FACE, !hands, !deleting, Modifier.weight(1f)) { showHands = false }
                        ScanModeButton(SavedPhotosText.HAND, hands, !deleting, Modifier.weight(1f)) { showHands = true }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (list == null) Text(SavedPhotosText.LOADING)
                    else if (list.faces.isEmpty() && list.hands.isEmpty()) { if (message == null) Text(SavedPhotosText.EMPTY) }
                    else if (hands && list.hands.isEmpty()) GroupHeader(SavedPhotosText.NO_HANDS)
                    else if (!hands && list.faces.isEmpty()) GroupHeader(SavedPhotosText.NO_FACES)
                    else if (!hands) LazyColumn(Modifier.fillMaxSize(), faceScroll) {
                        item(key = "faces") { GroupHeader(SavedPhotosText.faceHeader(list.faces.size)) }
                        items(list.faces, key = { it.directory.path }) { photo ->
                            PhotoRow(photo.file, SavedPhotosText.FACE, photo.savedAtMs, !deleting, { openFace = photo }, { askFace(photo) })
                        }
                    }
                    else LazyColumn(Modifier.fillMaxSize(), handScroll) {
                        item(key = "hands") { GroupHeader(SavedPhotosText.handHeader(list.hands.size)) }
                        items(list.hands, key = { it.file.path }) { image ->
                            PhotoRow(image.palmImage?.file ?: image.file, image.side.message, image.file.lastModified(), !deleting,
                                { onOpenHand(image); openHand = image }, { askHand(image) })
                        }
                    }
                }
                if (list?.anyFile == true) OutlinedButton(
                    onClick = {
                        pending = PendingDelete(SavedPhotosText.DELETE_ALL_TITLE,
                            SavedPhotosText.deleteAllText(list.faces.size, list.hands.size), SavedPhotosText.DELETE_ALL_CONFIRM, "all") {
                            store.deleteAll()
                        }
                    },
                    enabled = !deleting,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = danger)
                ) { Text(SavedPhotosText.DELETE_ALL) }
            }
        }
    }

    openFace?.let { photo ->
        AlertDialog(
            onDismissRequest = { openFace = null },
            title = { Text(SavedPhotosText.FACE) },
            text = {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                    PhotoPreview(photo.file, 1024, Modifier.fillMaxWidth().height(320.dp), ContentScale.Fit, showFailure = true)
                    Text(savedPhotoDate(photo.savedAtMs), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton({ openFace = null }) { Text(SavedPhotosText.CLOSE) } },
            dismissButton = {
                TextButton({ askFace(photo) }, colors = ButtonDefaults.textButtonColors(contentColor = danger)) { Text(SavedPhotosText.DELETE) }
            }
        )
    }
    openHand?.let { image -> SavedHandImageDialog(image, { openHand = null }, onDelete = { askHand(image) }) }
    pending?.let { request ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(request.title) },
            text = { Text(request.text) },
            confirmButton = {
                TextButton({ delete(request) }, colors = ButtonDefaults.textButtonColors(contentColor = danger)) { Text(request.confirm) }
            },
            dismissButton = { TextButton({ pending = null }) { Text(SavedPhotosText.CANCEL) } }
        )
    }
}

@Composable
private fun GroupHeader(text: String) {
    Text(text, Modifier.padding(top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PhotoRow(preview: File, name: String, savedAtMs: Long, enabled: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    val date = remember(savedAtMs) { savedPhotoDate(savedAtMs) }
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onOpen).padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        PhotoPreview(preview, 160, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), ContentScale.Crop, showFailure = false)
        Column(Modifier.weight(1f)) {
            Text(name)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onDelete, Modifier.heightIn(min = 48.dp).semantics { contentDescription = SavedPhotosText.deleteItem(name, date) },
            enabled = enabled, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Text(SavedPhotosText.DELETE)
        }
    }
    HorizontalDivider()
}

@Composable
private fun PhotoPreview(file: File, longSide: Int, modifier: Modifier, scale: ContentScale, showFailure: Boolean) {
    // null while loading; the bitmaps are small and left to the garbage collector because Compose may still draw them.
    val loaded by produceState<Result<Bitmap>?>(null, file.path) {
        value = withContext(Dispatchers.IO) { runCatching { checkNotNull(decodeSampled(file, longSide)) } }
    }
    val bitmap = loaded?.getOrNull()
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(remember(bitmap) { bitmap.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = scale)
        else if (showFailure && loaded != null) Text(SavedPhotosText.PREVIEW_FAILED)
    }
}

private fun decodeSampled(file: File, longSide: Int): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    val sample = savedPhotoSampleSize(maxOf(options.outWidth, options.outHeight), longSide)
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    })
}

/** Smallest power of two that brings the long side to [target] or below. */
internal fun savedPhotoSampleSize(longSide: Int, target: Int): Int {
    var sample = 1
    while (longSide / sample > target) sample *= 2
    return sample
}

private const val TAG = "SavedPhotos"
