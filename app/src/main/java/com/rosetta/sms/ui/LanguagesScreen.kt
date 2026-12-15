package com.rosetta.sms.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.nl.translate.TranslateLanguage
import com.rosetta.sms.core.Langs
import com.rosetta.sms.rosetta
import kotlinx.coroutines.launch

/** Rough size of one ML Kit language pack, per Google's documentation. */
private const val PACK_MB = 30

@Composable
fun LanguagesScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val engine = ctx.rosetta.engine
    val settings by ctx.rosetta.store.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var downloaded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf<Set<String>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<List<String>?>(null) } // languages pending deletion

    suspend fun refresh() {
        downloaded = runCatching { engine.downloadedLanguages() }.getOrDefault(downloaded)
    }
    LaunchedEffect(Unit) { refresh() }

    fun run(codes: List<String>, block: suspend (String) -> Unit) {
        busy += codes
        error = null
        scope.launch {
            for (code in codes) {
                try { block(code) } catch (e: Exception) { error = "${Langs.name(code)}: ${e.message ?: "failed"}" }
                busy -= code
                refresh()
            }
        }
    }

    val have = Langs.all.filter { it in downloaded }
    val available = Langs.all.filter { it !in downloaded }

    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Text("Languages", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "Translation runs fully on your phone using language packs (about $PACK_MB MB each). Once a pack is on the device it works with no network. " +
                "Translating between two non-English languages needs the English pack as well.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "dl-header") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("On this device", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (have.isEmpty()) "No language packs downloaded" else "${have.size} downloaded · ≈ ${have.size * PACK_MB} MB",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (have.isNotEmpty()) {
                        Button(
                            onClick = { confirm = have },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        ) { Text("Delete all") }
                    }
                }
            }
            items(have, key = { "have-$it" }) { code -> LangRow(code, code in busy) {
                TextButton({ confirm = listOf(code) }) { Text("Delete") }
            } }
            item(key = "av-header") {
                Text("Available to download", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            }
            items(available, key = { "av-$it" }) { code -> LangRow(code, code in busy) {
                OutlinedButton({ run(listOf(code)) { engine.downloadLanguage(it, settings.wifiOnlyDownloads) } }) { Text("Download") }
            } }
        }
    }

    confirm?.let { codes ->
        val dropsEnglish = TranslateLanguage.ENGLISH in codes && downloaded.size > codes.size
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (codes.size == 1) "Delete ${Langs.name(codes.single())}?" else "Delete all ${codes.size} language packs?") },
            text = {
                Text(
                    buildString {
                        append("Frees about ${codes.size * PACK_MB} MB. You can download again later, which needs a connection.")
                        if (dropsEnglish) append("\n\nEnglish is used as a bridge for translating between other languages — those pairs will stop working offline.")
                    }
                )
            },
            confirmButton = { TextButton({ run(codes) { engine.deleteLanguage(it) }; confirm = null }) { Text("Delete") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LangRow(code: String, busy: Boolean, action: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(Langs.name(code), style = MaterialTheme.typography.bodyLarge)
                Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) else action()
        }
        HorizontalDivider()
    }
}
