package com.rosetta.sms.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rosetta.sms.core.Langs
import com.rosetta.sms.core.TResult
import com.rosetta.sms.rosetta
import kotlinx.coroutines.launch

@Composable
fun TryScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val app = ctx.rosetta
    val settings by app.store.settings.collectAsState()
    val scope = rememberCoroutineScope()

    var text by remember { mutableStateOf("") }
    var from by remember { mutableStateOf<String?>(null) }
    var to by remember { mutableStateOf<String?>(null) }
    var out by remember { mutableStateOf<UiResult>(UiResult.Idle) }
    val target = to ?: settings.defaultTarget

    Column(
        modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Translate", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(text, { text = it }, label = { Text("Text") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguagePicker("From", from, { from = it }, Modifier.weight(1f), anyLabel = "Detect")
            LanguagePicker("To", target, { to = it }, Modifier.weight(1f))
        }
        Button(
            onClick = {
                out = UiResult.Loading
                scope.launch { out = app.engine.translate(text, target, from, wifiOnly = false).toUi() }
            },
            enabled = text.isNotBlank() && out != UiResult.Loading,
        ) { Text("Translate") }
        ResultView(out) { t -> ctx.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("translation", t)) }
    }
}

sealed interface UiResult {
    data object Idle : UiResult
    data object Loading : UiResult
    data class Done(val text: String, val from: String) : UiResult
    data class Message(val text: String) : UiResult
}

fun TResult.toUi(): UiResult = when (this) {
    is TResult.Ok -> UiResult.Done(text, from)
    is TResult.Same -> UiResult.Message("Already in ${Langs.name(lang)}.")
    TResult.Undetermined -> UiResult.Message("Couldn't detect the language — pick the source language manually.")
    is TResult.Failed -> UiResult.Message("Translation failed. The language pack may need a connection to download. (${error.message})")
}

@Composable
fun ResultView(r: UiResult, onCopy: (String) -> Unit) {
    when (r) {
        UiResult.Idle -> Unit
        UiResult.Loading -> Text("Translating…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        is UiResult.Message -> Text(r.text, color = MaterialTheme.colorScheme.error)
        is UiResult.Done -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Detected: ${Langs.name(r.from)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer { Text(r.text, style = MaterialTheme.typography.bodyLarge) }
            OutlinedButton({ onCopy(r.text) }) { Text("Copy") }
        }
    }
}
