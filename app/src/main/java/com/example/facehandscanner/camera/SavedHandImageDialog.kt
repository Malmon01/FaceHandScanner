package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.facehandscanner.storage.SavedHandImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SavedHandImageDialog(
    savedImage: SavedHandImage,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val palm = savedImage.palmImage

    var showPalm by remember(
        savedImage.file.absolutePath,
        palm?.file?.absolutePath
    ) {
        mutableStateOf(palm != null)
    }

    val displayingPalm = showPalm && palm != null

    val selectedFile = if (displayingPalm) {
        checkNotNull(palm).file
    } else {
        savedImage.file
    }

    val selectedWidth = if (displayingPalm) {
        checkNotNull(palm).width
    } else {
        savedImage.width
    }

    val selectedHeight = if (displayingPalm) {
        checkNotNull(palm).height
    } else {
        savedImage.height
    }

    val imageLabel = if (displayingPalm) {
        "ภาพฝ่ามือ"
    } else {
        "ภาพมือ"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("ภาพมือใช้ได้")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ผ่านการตรวจภาพและบันทึกมือกับฝ่ามือแล้ว")
                Text(savedImage.side.message)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            showPalm = false
                        },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (!displayingPalm) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (!displayingPalm) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    ) {
                        Text(
                            if (!displayingPalm) {
                                "✓ ภาพมือ"
                            } else {
                                "ภาพมือ"
                            }
                        )
                    }

                    TextButton(
                        onClick = {
                            showPalm = true
                        },
                        enabled = palm != null,
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = if (displayingPalm) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (displayingPalm) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    ) {
                        Text(
                            if (displayingPalm) {
                                "✓ ภาพฝ่ามือ"
                            } else {
                                "ภาพฝ่ามือ"
                            }
                        )
                    }
                }

                if (palm == null) {
                    Text("ภาพรายการนี้ยังไม่มีภาพฝ่ามือแยก")
                }

                Text(
                    "กำลังดู${imageLabel}: " +
                            "${selectedWidth} × ${selectedHeight} พิกเซล"
                )

                key(selectedFile.absolutePath, imageLabel) {
                    SavedHandFilePreview(
                        filePath = selectedFile.absolutePath,
                        imageLabel = imageLabel
                    )
                }

                Text("ไฟล์: ${selectedFile.name}")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("ปิด")
            }
        },
        dismissButton = onDelete?.let { delete ->
            {
                TextButton(
                    onClick = delete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(SavedPhotosText.DELETE)
                }
            }
        }
    )
}

@Composable
private fun SavedHandFilePreview(
    filePath: String,
    imageLabel: String
) {
    val loadResult by produceState<Result<Bitmap>?>(
        initialValue = null,
        key1 = filePath,
        key2 = imageLabel
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val bitmap = checkNotNull(
                    BitmapFactory.decodeFile(
                        filePath,
                        options
                    )
                ) {
                    "อ่านไฟล์ภาพไม่สำเร็จ"
                }

                Log.i(
                    "HandImagePreview",
                    "เปิด${imageLabel}: " +
                            "path=$filePath, " +
                            "size=${bitmap.width}x${bitmap.height}"
                )

                Result.success(bitmap)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(
                    "HandImagePreview",
                    "เปิด${imageLabel}ไม่สำเร็จ: $filePath",
                    error
                )

                Result.failure<Bitmap>(error)
            }
        }
    }

    val current = loadResult

    when {
        current == null -> {
            Text("กำลังเปิด${imageLabel}…")
        }

        current.isFailure -> {
            Text("เปิด${imageLabel}ไม่สำเร็จ")
        }

        else -> {
            val bitmap = current.getOrThrow()

            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "${imageLabel}ที่บันทึก",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}