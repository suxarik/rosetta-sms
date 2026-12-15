package com.rosetta.sms.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rosetta.sms.rosetta

/**
 * Manual translation entry point. Appears in the text-selection menu of every app
 * (ACTION_PROCESS_TEXT) and in the share sheet (ACTION_SEND).
 * When the selection is editable, "Replace" writes the translation back into the text field.
 */
class TranslateTextActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = rosetta
        val isProcessText = intent.action == Intent.ACTION_PROCESS_TEXT
        val text = (
            if (isProcessText) intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            )?.toString().orEmpty()
        val editable = isProcessText && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

        if (text.isBlank()) { finish(); return }

        setContent {
            RosettaTheme {
                val settings by app.store.settings.collectAsState()
                var target by remember { mutableStateOf(if (editable) settings.outgoingTarget else settings.defaultTarget) }
                var result by remember { mutableStateOf<UiResult>(UiResult.Loading) }

                LaunchedEffect(target) {
                    result = UiResult.Loading
                    result = app.engine.translate(text, target, wifiOnly = false).toUi()
                }

                AlertDialog(
                    onDismissRequest = { finish() },
                    title = { Text("Rosetta") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LanguagePicker(
                                label = if (editable) "Translate my text into" else "Translate into",
                                selected = target,
                                onSelect = { c ->
                                    if (c != null) {
                                        target = c
                                        if (editable) app.store.updateSettings { it.copy(outgoingTarget = c) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ResultView(result) { }
                            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    confirmButton = {
                        val done = result as? UiResult.Done
                        if (done != null) {
                            if (editable) TextButton({ replaceWith(done.text) }) { Text("Replace") }
                            else TextButton({ copy(done.text); finish() }) { Text("Copy") }
                        }
                    },
                    dismissButton = {
                        val done = result as? UiResult.Done
                        Column {
                            if (done != null && editable) TextButton({ copy(done.text); finish() }) { Text("Copy") }
                            TextButton({ finish() }) { Text("Close") }
                        }
                    },
                )
            }
        }
    }

    private fun replaceWith(t: String) {
        setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, t))
        finish()
    }

    private fun copy(t: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("translation", t))
    }
}
