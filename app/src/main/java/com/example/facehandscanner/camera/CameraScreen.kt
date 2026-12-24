package com.example.facehandscanner.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.facehandscanner.core.LensFacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.ui.theme.FaceHandScannerTheme

private enum class ScanMode {
    FACE,
    HAND
}

@Composable
fun CameraScreen(
    modifier: Modifier = Modifier,
    onImageSaved: ((SavedHandImage) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val appContext = context.applicationContext

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    var permissionGranted by remember {
        mutableStateOf(hasCameraPermission())
    }

    var lensFacing by remember {
        mutableIntStateOf(LensFacing.FRONT)
    }

    var scanMode by remember {
        mutableStateOf(ScanMode.FACE)
    }

    // 2026-12-23: hand models are only kept in hand mode (about 200 MB).
    val handCore = if (scanMode == ScanMode.HAND) remember(appContext) {
        HandDetectionCore(appContext)
    } else null
    DisposableEffect(handCore) {
        onDispose { handCore?.close() }
    }

    var showInstructions by remember { mutableStateOf(true) }
    var faceBusy by remember { mutableStateOf(false) }

    var guidance by remember {
        mutableStateOf("กำลังเตรียมกล้อง")
    }

    var cameraSettings by remember {
        mutableStateOf(CameraSettings())
    }

    var cameraInfo by remember {
        mutableStateOf("กำลังอ่านความละเอียดจริง")
    }

    var draftSettings by remember {
        mutableStateOf(CameraSettings())
    }

    var showCameraSettings by remember {
        mutableStateOf(false)
    }

    BackHandler(enabled = !showInstructions) {
        showCameraSettings = false
        showInstructions = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        Log.i("CameraPermission", "ผลการอนุญาตกล้อง: $granted")
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = hasCameraPermission()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (
        showCameraSettings &&
        permissionGranted &&
        scanMode == ScanMode.HAND
    ) {
        AlertDialog(
            onDismissRequest = { showCameraSettings = false },
            title = { Text("ตั้งค่ากล้องสแกนมือ") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("สัดส่วนภาพ")

                    Row {
                        // Hand photos are 4:3 only (HandCameraPreview); 16:9 is no longer offered.
                        listOf(CameraRatio.FOUR_THREE).forEach { ratio ->
                            TextButton(
                                onClick = {
                                    draftSettings = draftSettings.copy(
                                        ratio = ratio
                                    )
                                }
                            ) {
                                val mark =
                                    if (draftSettings.ratio == ratio) "✓ " else ""

                                Text("$mark${ratio.label}")
                            }
                        }
                    }

                    Text("ความละเอียดที่ขอใช้")

                    Column {
                        CameraResolution.values().forEach { resolution ->
                            val option = draftSettings.copy(
                                resolution = resolution
                            )

                            TextButton(
                                onClick = { draftSettings = option }
                            ) {
                                val mark =
                                    if (draftSettings.resolution == resolution) {
                                        "✓ "
                                    } else {
                                        ""
                                    }

                                Text("$mark${option.resolutionLabel}")
                            }
                        }
                    }

                    Text("กล้องอาจเลือกขนาดอื่นตามที่อุปกรณ์รองรับ")
                    if (com.example.facehandscanner.BuildConfig.DEBUG &&
                        lensFacing == LensFacing.FRONT) {
                        TextButton(onClick = {
                            draftSettings = draftSettings.copy(
                                forceNormalHandExposure = !draftSettings.forceNormalHandExposure
                            )
                        }) {
                            Text("ใช้ AE ปกติ " +
                                if (draftSettings.forceNormalHandExposure) "✓" else "")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (cameraSettings != draftSettings) {
                            guidance = "กำลังปรับการตั้งค่ากล้อง"
                            cameraSettings = draftSettings
                        }

                        showCameraSettings = false
                    }
                ) {
                    Text("เลือก")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCameraSettings = false }
                ) {
                    Text("ยกเลิก")
                }
            }
        )
    }

    if (showInstructions) {
        Column(modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ScanModeButton("ใบหน้า", scanMode == ScanMode.FACE, !faceBusy, Modifier.weight(1f)) {
                    scanMode = ScanMode.FACE
                }
                ScanModeButton("มือ", scanMode == ScanMode.HAND, !faceBusy, Modifier.weight(1f)) {
                    scanMode = ScanMode.HAND
                }
            }
            ScanInstructions(hand = scanMode == ScanMode.HAND,
                onContinue = { showInstructions = false }, modifier = Modifier.weight(1f))
        }
    } else if (permissionGranted) {
        val screenLight = rememberHandScreenLight(scanMode == ScanMode.HAND, lensFacing == LensFacing.FRONT)
        HandScreenBrightness(screenLight)
        val outsideContentColor = LocalContentColor.current
        FaceHandScannerTheme(darkTheme = if (screenLight) false else isSystemInDarkTheme()) {
            CompositionLocalProvider(LocalContentColor provides if (screenLight) MaterialTheme.colorScheme.onSurface else outsideContentColor) {
        ScanViewportLayout(guidance = guidance, modifier = if (screenLight) modifier.background(Color.White) else modifier,
            showGuidanceHeader = false,
            controls = {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScanModeButton("ใบหน้า",scanMode == ScanMode.FACE,!faceBusy,Modifier) {
                        guidance = FacePlacementGuidance.WAITING; scanMode = ScanMode.FACE; showInstructions = true
                    }
                    ScanModeButton("มือ",scanMode == ScanMode.HAND,!faceBusy,Modifier) {
                        guidance = "กางนิ้วและวางมือในกรอบ"; scanMode = ScanMode.HAND; showInstructions = true
                    }
                    Button(enabled = !faceBusy, onClick = {
                        guidance = "กำลังสลับกล้อง"
                        lensFacing = if (lensFacing == LensFacing.FRONT)
                            LensFacing.BACK else LensFacing.FRONT
                    }) { Text("สลับกล้อง",maxLines = 1) }
                    if (scanMode == ScanMode.HAND) TextButton(enabled = !faceBusy, onClick = {
                        draftSettings = cameraSettings; showCameraSettings = true
                    }) { Text("ตั้งค่ากล้อง",maxLines = 1) }
                }
            }, camera = {
                // เปลี่ยนโหมดหรือกล้อง ให้ปิดส่วนเก่าแล้วสร้างส่วนใหม่
                key(scanMode, lensFacing, cameraSettings) {
                    when (scanMode) {
                        ScanMode.FACE -> {
                            FaceScanViewport {
                                CameraPreview(
                                    modifier = Modifier.fillMaxSize(),
                                    lensFacing = lensFacing,
                                    onGuidance = { guidance = it },
                                    onCaptureBusy = { faceBusy = it },
                                    guidance = guidance
                                )
                            }
                        }

                        ScanMode.HAND -> {
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                // โทรศัพท์แนวตั้ง: 4:3 แสดงเป็น 3:4
                                // และ 16:9 แสดงเป็น 9:16
                                val portraitRatio = if (maxWidth > maxHeight)
                                    cameraSettings.ratio.widthPart.toFloat() / cameraSettings.ratio.heightPart
                                else cameraSettings.ratio.heightPart.toFloat() / cameraSettings.ratio.widthPart

                                val previewWidth = minOf(
                                    maxWidth,
                                    maxHeight * portraitRatio
                                )
                                val previewHeight = previewWidth / portraitRatio

                                Box(
                                    modifier = Modifier.size(
                                        width = previewWidth,
                                        height = previewHeight
                                    )
                                ) {
                                    HandCameraPreview(
                                        core = checkNotNull(handCore),
                                        modifier = Modifier.fillMaxSize(),
                                        lensFacing = lensFacing,
                                        settings = cameraSettings,
                                        onCameraInfo = { cameraInfo = it },
                                        onGuidance = { guidance = it },
                                        onCaptureBusy = { faceBusy = it },
                                        onImageSaved = onImageSaved,
                                        guidance = guidance,
                                        screenLight = screenLight
                                    )
                                }
                            }
                        }
                    }
                }
            })
            }
        }
    } else {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("แอปต้องใช้กล้องสำหรับสแกนใบหน้าและมือ")

                Button(
                    onClick = {
                        permissionLauncher.launch(
                            Manifest.permission.CAMERA
                        )
                    }
                ) {
                    Text("อนุญาตใช้กล้อง")
                }

                Text(
                    "หากไม่มีหน้าต่างถามสิทธิ์ " +
                            "ให้เปิดสิทธิ์กล้องในการตั้งค่าแอป"
                )

                Button(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                ) {
                    Text("เปิดการตั้งค่าแอป")
                }
            }
        }
    }
}

/** Selection has its own readable style; it is not represented by a disabled button. */
@Composable
internal fun ScanModeButton(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = { if (!isSelected) onClick() },
        enabled = enabled,
        modifier = modifier.semantics { selected = isSelected; role = Role.Tab },
        border = if (isSelected) null else BorderStroke(1.dp, colors.outline),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) colors.primary else colors.surfaceVariant,
            contentColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant
        )
    ) {
        Text(if (isSelected) "✓ $label" else label, maxLines = 1)
    }
}
