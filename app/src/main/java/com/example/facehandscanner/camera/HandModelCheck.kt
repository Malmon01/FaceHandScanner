package com.example.facehandscanner.camera

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun HandModelCheck() {
    val context = LocalContext.current

    val detector = remember(context) {
        HandDetector(context)
    }

    val worker = remember {
        Executors.newSingleThreadExecutor()
    }

    val active = remember {
        AtomicBoolean(true)
    }

    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf("ยังไม่ได้ทดสอบโมเดลมือ")
    }

    DisposableEffect(detector, worker) {
        onDispose {
            active.set(false)

            // ปิดโมเดลบน worker หลังงานโหลดที่อาจยังทำอยู่
            worker.execute {
                detector.close()
            }
            worker.shutdown()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .padding(horizontal = 16.dp)
    ) {
        Button(
            enabled = !busy && !loaded,
            onClick = {
                if (!busy && !loaded) {
                    busy = true
                    message = "กำลังโหลดโมเดลมือ"

                    val mainExecutor =
                        ContextCompat.getMainExecutor(context)

                    worker.execute {
                        val success = try {
                            detector.initialize()
                        } catch (error: Exception) {
                            Log.e(
                                "HandModelCheck",
                                "ทดสอบโหลดโมเดลไม่สำเร็จ",
                                error
                            )
                            false
                        }

                        mainExecutor.execute {
                            if (active.get()) {
                                busy = false
                                loaded = success
                                message = if (success) {
                                    "โหลดโมเดลมือสำเร็จ"
                                } else {
                                    "โหลดไม่สำเร็จ ดู Logcat: HandDetector"
                                }
                            }
                        }
                    }
                }
            }
        ) {
            Text("ทดสอบโหลดโมเดลมือ")
        }

        Text(text = message)
    }
}