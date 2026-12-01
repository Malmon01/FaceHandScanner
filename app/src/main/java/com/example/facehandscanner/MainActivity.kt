package com.example.facehandscanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.facehandscanner.camera.HandSavedImageTester
import com.example.facehandscanner.camera.HandSide
import com.example.facehandscanner.camera.SavedHandImageDialog
import com.example.facehandscanner.camera.ScannerModal
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.storage.SavedPalmImage
import com.example.facehandscanner.ui.OpenSourceLicencesDialog
import com.example.facehandscanner.ui.theme.FaceHandScannerTheme
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FaceHandScannerTheme {
                val appContext =
                    LocalContext.current.applicationContext

                val scope = rememberCoroutineScope()

                val imageTestCore = remember(appContext) {
                    HandDetectionCore(appContext)
                }

                DisposableEffect(imageTestCore) {
                    onDispose {
                        imageTestCore.close()
                    }
                }

                var repeatImageTest by remember {
                    mutableStateOf(false)
                }

                var showQualityDebug by remember {
                    mutableStateOf(false)
                }

                var testingImage by remember {
                    mutableStateOf(false)
                }

                var imageTestResult by remember {
                    mutableStateOf("")
                }

                var sharpnessDebug by remember {
                    mutableStateOf<Pair<Bitmap, Bitmap>?>(null)
                }

                var showScanner by remember {
                    mutableStateOf(false)
                }

                var selectedImage by remember {
                    mutableStateOf<SavedHandImage?>(null)
                }

                var showSavedImage by remember {
                    mutableStateOf(false)
                }

                var showImageList by remember {
                    mutableStateOf(false)
                }

                var loadingImages by remember {
                    mutableStateOf(false)
                }

                var savedImages by remember {
                    mutableStateOf<List<SavedHandImage>>(emptyList())
                }

                var imageListError by remember {
                    mutableStateOf("")
                }

                var showLicences by remember {
                    mutableStateOf(false)
                }


                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalAlignment =
                            Alignment.CenterHorizontally,
                        verticalArrangement =
                            Arrangement.spacedBy(16.dp)
                    ) {
                        Text("สแกนใบหน้าและฝ่ามือ")

                        Button(
                            enabled = !testingImage && !loadingImages,
                            onClick = {
                                showScanner = true
                            }
                        ) {
                            Text("เปิดสแกน")
                        }

                        Button(
                            enabled = !testingImage && !loadingImages,
                            onClick = {
                                showImageList = true
                                loadingImages = true
                                imageListError = ""
                                savedImages = emptyList()

                                scope.launch {
                                    try {
                                        savedImages = withContext(
                                            Dispatchers.IO
                                        ) {
                                            readSavedHandImages(
                                                appContext
                                            )
                                        }
                                    } catch (
                                        error: CancellationException
                                    ) {
                                        throw error
                                    } catch (error: Exception) {
                                        imageListError =
                                            "อ่านรายการภาพไม่สำเร็จ: " +
                                                    error.message

                                        Log.e(
                                            "HandImageList",
                                            "อ่านรายการภาพไม่สำเร็จ",
                                            error
                                        )
                                    } finally {
                                        loadingImages = false
                                    }
                                }
                            }
                        ) {
                            Text("เลือกภาพที่บันทึกไว้")
                        }

                        selectedImage?.let { image ->
                            Text(
                                "ภาพที่เลือก: ${image.file.name}"
                            )

                            Text(
                                "${image.side.message} • " +
                                        "${image.width} × " +
                                        "${image.height} พิกเซล"
                            )

                            Button(
                                onClick = {
                                    showSavedImage = true
                                }
                            ) {
                                Text("ดูภาพที่เลือก")
                            }

                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = repeatImageTest,
                                    enabled = !testingImage,
                                    onCheckedChange = {
                                        repeatImageTest = it
                                    }
                                )

                                Text(
                                    "ตรวจไฟล์เดิม 2 รอบเพื่อเทียบเวลา"
                                )
                            }

                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = showQualityDebug,
                                    enabled = !testingImage,
                                    onCheckedChange = {
                                        showQualityDebug = it
                                    }
                                )

                                Text("แสดงภาพพื้นที่วัดเพิ่มเติม")
                            }

                            Button(
                                enabled =
                                    !testingImage && !loadingImages,
                                onClick = {
                                    val repeats =
                                        if (repeatImageTest) 2 else 1

                                    val debugRequested =
                                        showQualityDebug

                                    testingImage = true
                                    imageTestResult =
                                        "กำลังทดสอบภาพที่เลือก…"

                                    scope.launch {
                                        try {
                                            imageTestResult =
                                                HandSavedImageTester.test(
                                                    context = appContext,
                                                    savedImage = image,
                                                    onDebugReady =
                                                        if (debugRequested) {
                                                            {
                                                                    annotated: Bitmap,
                                                                    patch: Bitmap ->
                                                                sharpnessDebug =
                                                                    annotated to patch
                                                            }
                                                        } else {
                                                            null
                                                        },
                                                    detectionCore =
                                                        imageTestCore,
                                                    repeatCount = repeats
                                                )
                                        } catch (
                                            error: CancellationException
                                        ) {
                                            throw error
                                        } catch (error: Exception) {
                                            imageTestResult =
                                                "ทดสอบไม่สำเร็จ: " +
                                                        (
                                                                error.cause?.message
                                                                    ?: error.message
                                                                )
                                        } finally {
                                            testingImage = false
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (testingImage) {
                                        "กำลังทดสอบ…"
                                    } else {
                                        "ทดสอบภาพที่เลือก"
                                    }
                                )
                            }
                        }

                        if (selectedImage == null) {
                            Text(
                                "เปิดสแกนเพื่อถ่ายภาพ " +
                                        "หรือเลือกภาพที่เคยบันทึกไว้"
                            )
                        }

                        if (imageTestResult.isNotEmpty()) {
                            Text(imageTestResult)
                        }

                        TextButton(
                            onClick = {
                                showLicences = true
                            }
                        ) {
                            Text("สัญญาอนุญาตโอเพนซอร์ส")
                        }

                        // 2026-11-26 C10: the Camera2 test screen, the CameraX switches and the CameraX fallback were removed.
                    }
                }

                if (showLicences) {
                    OpenSourceLicencesDialog(
                        onDismiss = {
                            showLicences = false
                        }
                    )
                }

                if (showScanner) {
                    ScannerModal(
                        onDismiss = {
                            showScanner = false
                        },
                        onImageSaved = { image ->
                            selectedImage = image
                            imageTestResult = ""
                            showScanner = false
                        }
                    )
                }

                if (showSavedImage) {
                    selectedImage?.let { image ->
                        SavedHandImageDialog(
                            savedImage = image,
                            onDismiss = {
                                showSavedImage = false
                            }
                        )
                    }
                }

                if (showImageList) {
                    AlertDialog(
                        onDismissRequest = {
                            showImageList = false
                        },
                        title = {
                            Text("เลือกภาพที่บันทึกไว้")
                        },
                        text = {
                            when {
                                loadingImages -> {
                                    Text("กำลังอ่านรายการภาพ…")
                                }

                                imageListError.isNotEmpty() -> {
                                    Text(imageListError)
                                }

                                savedImages.isEmpty() -> {
                                    Text(
                                        "ยังไม่มีภาพที่อ่านได้ " +
                                                "กรุณาสแกนและบันทึกภาพก่อน"
                                    )
                                }

                                else -> {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 420.dp),
                                        verticalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(
                                            items = savedImages,
                                            key = {
                                                it.file.absolutePath
                                            }
                                        ) { image ->
                                            TextButton(
                                                modifier =
                                                    Modifier.fillMaxWidth(),
                                                onClick = {
                                                    selectedImage = image
                                                    imageTestResult = ""
                                                    showImageList = false
                                                }
                                            ) {
                                                Column(
                                                    modifier =
                                                        Modifier.fillMaxWidth()
                                                ) {
                                                    Text(image.file.name)

                                                    Text(
                                                        "${image.side.message} • " +
                                                                "${image.width} × " +
                                                                "${image.height} พิกเซล"
                                                    )

                                                    Text(
                                                        if (
                                                            image.palmImage != null
                                                        ) {
                                                            "มีภาพมือและภาพฝ่ามือ"
                                                        } else {
                                                            "มีเฉพาะภาพมือ"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showImageList = false
                                }
                            ) {
                                Text("ปิด")
                            }
                        }
                    )
                }

                sharpnessDebug?.let { images ->
                    DisposableEffect(images) {
                        onDispose {
                            if (!images.first.isRecycled) {
                                images.first.recycle()
                            }

                            if (!images.second.isRecycled) {
                                images.second.recycle()
                            }
                        }
                    }

                    AlertDialog(
                        onDismissRequest = {
                            sharpnessDebug = null
                        },
                        title = {
                            Text("ตรวจพื้นที่วัดความชัด")
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 480.dp)
                                    .verticalScroll(
                                        rememberScrollState()
                                    ),
                                verticalArrangement =
                                    Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "กรอบสีเขียวคือพื้นที่ที่ใช้วัด"
                                )

                                Image(
                                    bitmap =
                                        images.first.asImageBitmap(),
                                    contentDescription =
                                        "พื้นที่วัดบนฝ่ามือ",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 280.dp),
                                    contentScale = ContentScale.Fit
                                )

                                Text(
                                    "ภาพเทา 64 × 64 ที่ใช้คำนวณ " +
                                            "แสดงขยาย"
                                )

                                Image(
                                    bitmap =
                                        images.second.asImageBitmap(),
                                    contentDescription =
                                        "รายละเอียดพื้นที่วัด",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    sharpnessDebug = null
                                }
                            ) {
                                Text("ปิด")
                            }
                        }
                    )
                }
            }
        }
    }
}

// เรียกบน Dispatchers.IO
// อ่านเฉพาะขนาดภาพ ไม่โหลด Bitmap เต็มทุกรายการ
private fun readSavedHandImages(
    context: Context
): List<SavedHandImage> {
    val directory = File(
        context.filesDir,
        "hand_captures"
    )

    if (!directory.exists()) {
        return emptyList()
    }

    val palmDirectory = File(
        directory,
        "palms"
    )

    val files = checkNotNull(directory.listFiles()) {
        "ไม่สามารถเปิดโฟลเดอร์ภาพได้"
    }

    val images = files
        .filter {
            it.isFile &&
                    it.extension.equals(
                        "jpg",
                        ignoreCase = true
                    )
        }
        .sortedByDescending {
            it.lastModified()
        }
        .mapNotNull { file ->
            val side = when {
                file.name.startsWith(
                    "right_",
                    ignoreCase = true
                ) -> HandSide.RIGHT

                file.name.startsWith(
                    "left_",
                    ignoreCase = true
                ) -> HandSide.LEFT

                else -> return@mapNotNull null
            }

            val handSize = readImageDimensions(file)

            if (handSize == null) {
                Log.w(
                    "HandImageList",
                    "ข้ามภาพมือที่อ่านขนาดไม่ได้: " +
                            file.absolutePath
                )
                return@mapNotNull null
            }

            // ภาพคู่ใช้ชื่อเดียวกัน แต่เก็บคนละโฟลเดอร์
            val palmFile = File(
                palmDirectory,
                file.name
            )

            val palmImage = if (palmFile.isFile) {
                val palmSize =
                    readImageDimensions(palmFile)

                if (palmSize != null) {
                    SavedPalmImage(
                        file = palmFile,
                        width = palmSize.first,
                        height = palmSize.second
                    )
                } else {
                    Log.w(
                        "HandImageList",
                        "พบไฟล์ฝ่ามือแต่อ่านขนาดไม่ได้: " +
                                palmFile.absolutePath
                    )
                    null
                }
            } else {
                null
            }

            Log.i(
                "HandImageList",
                "file=${file.name} " +
                        "hand=${handSize.first}x${handSize.second} " +
                        "palmExists=${palmFile.isFile} " +
                        "palmLoaded=${palmImage != null} " +
                        "palm=${palmImage?.width}x${palmImage?.height}"
            )

            SavedHandImage(
                file = file,
                width = handSize.first,
                height = handSize.second,
                side = side,
                palmImage = palmImage
            )
        }

    Log.i(
        "HandImageList",
        "อ่านรายการเสร็จ total=${images.size} " +
                "paired=${images.count { it.palmImage != null }}"
    )

    return images
}

private fun readImageDimensions(
    file: File
): Pair<Int, Int>? {
    val options = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }

    BitmapFactory.decodeFile(
        file.absolutePath,
        options
    )

    if (
        options.outWidth <= 0 ||
        options.outHeight <= 0
    ) {
        return null
    }

    return options.outWidth to options.outHeight
}