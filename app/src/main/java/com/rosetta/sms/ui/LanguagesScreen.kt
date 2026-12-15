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
import com.rosetta.sms.core.Langs
import com.rosetta.sms.rosetta
import kotlinx.coroutines.launch

@Composable
fun LanguagesScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val engine = ctx.rosetta.engine
    val settings by ctx.rosetta.store.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var downloaded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf<Set<String>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { downloaded = runCatching { engine.downloadedLanguages() }.getOrDefault(emptySet()) }

    fun run(code: String, block: suspend () -> Unit) {
        busy += code
        error = null
        scope.launch {
            try { block() } catch (e: Exception) { error = "${Langs.name(code)}: ${e.message ?: "failed"}" }
            downloaded = runCatching { engine.downloadedLanguages() }.getOrDefault(downloaded)
            busy -= code
        }
    }

    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Text("Languages", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "Translation runs fully on your phone using downloaded language packs. Pre-download the ones you use so auto mode works instantly and offline. " +
                "Pairs between two non-English languages also need English.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(Modifier.fillMaxSize()) {
            items(Langs.all, key = { it }) { code ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(Langs.name(code), style = MaterialTheme.typography.bodyLarge)
                        Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when {
                        code in busy -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        code in downloaded -> TextButton({ run(code) { engine.deleteLanguage(code) } }) { Text("Remove") }
                        else -> OutlinedButton({ run(code) { engine.downloadLanguage(code, settings.wifiOnlyDownloads) } }) { Text("Download") }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
