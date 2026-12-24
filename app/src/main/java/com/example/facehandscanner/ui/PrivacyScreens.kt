package com.example.facehandscanner.ui

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.facehandscanner.camera.savedPhotoDate
import com.example.facehandscanner.core.ConsentStore
import com.example.facehandscanner.storage.SavedPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 2026-12-24 (user approved): shown before the camera. Both answers look the same; only AGREE counts as consent. */
@Composable
internal fun ConsentContent(onAgree: () -> Boolean, onDecline: () -> Unit, modifier: Modifier = Modifier) {
    var showPolicy by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), Arrangement.spacedBy(14.dp)) {
            Text(PrivacyText.CONSENT_TITLE, style = MaterialTheme.typography.headlineSmall)
            PrivacyText.CONSENT_POINTS.forEach { point ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("•")
                    Text(point, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
            TextButton({ showPolicy = true }, Modifier.heightIn(min = 48.dp)) { Text(PrivacyText.READ_POLICY) }
        }
        if (saveFailed) Text(PrivacyText.SAVE_FAILED, Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error)
        Text(PrivacyText.DECLINE_NOTE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
            val button = Modifier.weight(1f).heightIn(min = 48.dp)
            OutlinedButton(onDecline, button) { Text(PrivacyText.DECLINE) }
            OutlinedButton({ saveFailed = !onAgree() }, button) { Text(PrivacyText.AGREE) }
        }
    }
    if (showPolicy) PrivacyPolicyDialog({ showPolicy = false }, showConsent = false)
}

/** The full policy, readable offline. With [showConsent] it also shows when consent was given and lets people withdraw it. */
@Composable
internal fun PrivacyPolicyDialog(onDismiss: () -> Unit, showConsent: Boolean, onWithdrawn: () -> Unit = {}) {
    val filesDir = LocalContext.current.applicationContext.filesDir
    val consent = remember(filesDir) { ConsentStore(filesDir, PrivacyText.VERSION) }
    val scope = rememberCoroutineScope()
    var givenAt by remember { mutableStateOf(consent.givenAt()) }
    var asking by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }

    fun withdraw() {
        if (working) return
        asking = false
        working = true
        message = null
        scope.launch {
            try {
                // Consent ends first, so a photo that cannot be deleted never keeps scanning allowed.
                val (withdrawn, cleared) = withContext(NonCancellable + Dispatchers.IO) {
                    val ended = consent.withdraw()
                    ended to (ended && runCatching { SavedPhotoStore(filesDir).deleteAll() }.getOrDefault(false))
                }
                Log.i("Consent", "event=withdraw success=$withdrawn photosCleared=$cleared")
                givenAt = consent.givenAt()
                failed = !withdrawn || !cleared
                message = when {
                    !withdrawn -> PrivacyText.WITHDRAW_FAILED
                    !cleared -> PrivacyText.WITHDRAWN_PHOTOS_LEFT
                    else -> PrivacyText.WITHDRAWN
                }
                if (withdrawn) onWithdrawn()
            } finally {
                working = false
            }
        }
    }

    val close = { if (!working) onDismiss() }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        val view = LocalView.current
        val lightBackground = MaterialTheme.colorScheme.background.luminance() > .5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = lightBackground
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(PrivacyText.POLICY_TITLE, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(close, enabled = !working) { Text(PrivacyText.CLOSE) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
                    Text(PrivacyText.EFFECTIVE, style = MaterialTheme.typography.bodyMedium)
                    Text(PrivacyText.INTRO)
                    PrivacyText.SECTIONS.forEach { section ->
                        Text(section.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                        Text(section.body)
                    }
                }
                if (showConsent) {
                    HorizontalDivider()
                    val time = givenAt
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
                        message?.let { Text(it, color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground) }
                        Text(if (working) PrivacyText.WITHDRAWING else if (time != null) PrivacyText.givenAt(savedPhotoDate(time)) else PrivacyText.NOT_GIVEN,
                            style = MaterialTheme.typography.bodyMedium)
                        if (time != null) OutlinedButton({ asking = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !working,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text(PrivacyText.WITHDRAW)
                        }
                    }
                }
            }
        }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(PrivacyText.WITHDRAW_TITLE) },
        text = { Text(PrivacyText.WITHDRAW_TEXT) },
        confirmButton = {
            TextButton(::withdraw, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(PrivacyText.WITHDRAW_CONFIRM)
            }
        },
        dismissButton = { TextButton({ asking = false }) { Text(PrivacyText.CANCEL) } }
    )
}
