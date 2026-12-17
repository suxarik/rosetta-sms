package com.rosetta.sms.ui

import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.rosetta.sms.core.Apps
import com.rosetta.sms.core.Langs

/**
 * What the translated notification opens: the full translation to read at your own pace, with the original
 * text underneath and a button that goes to the original conversation in the SMS/chat app.
 *
 * The texts travel inside the notification's own PendingIntent (held by the system only while the
 * notification exists); Rosetta never stores them.
 */
class MessageActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sender = intent.getStringExtra(EXTRA_SENDER).orEmpty()
        val original = intent.getStringExtra(EXTRA_ORIGINAL).orEmpty()
        val translation = intent.getStringExtra(EXTRA_TRANSLATION).orEmpty()
        val from = intent.getStringExtra(EXTRA_FROM).orEmpty()
        val to = intent.getStringExtra(EXTRA_TO).orEmpty()
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val openOriginal = IntentCompat.getParcelableExtra(intent, EXTRA_OPEN_ORIGINAL, PendingIntent::class.java)
        if (translation.isEmpty()) { finish(); return }
        val appLabel = Apps.label(this, pkg)

        setContent {
            RosettaTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(sender, style = MaterialTheme.typography.titleLarge)
                            if (from.isNotEmpty()) {
                                Text(
                                    "${Langs.name(from)} → ${Langs.name(to)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            SelectionContainer { Text(translation, style = MaterialTheme.typography.bodyLarge) }
                            Original(original)
                        }
                        Actions(
                            appLabel = appLabel,
                            onOriginal = { openOriginal(openOriginal, pkg) },
                            onCopy = { copy(translation) },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun Original(text: String) {
        if (text.isEmpty()) return
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Original", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContainer { Text(text, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }

    @Composable
    private fun Actions(appLabel: String, onOriginal: () -> Unit, onCopy: () -> Unit) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onOriginal, Modifier.fillMaxWidth()) { Text("Original in $appLabel") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onCopy, Modifier.weight(1f)) { Text("Copy translation") }
                TextButton({ finish() }, Modifier.weight(1f)) { Text("Close") }
            }
        }
    }

    /** Jump to the conversation in the app that posted it; falls back to just opening that app. */
    private fun openOriginal(pi: PendingIntent?, pkg: String) {
        val sent = pi != null && runCatching { pi.send() }.isSuccess
        if (!sent) packageManager.getLaunchIntentForPackage(pkg)?.let { runCatching { startActivity(it) } }
        finish()
    }

    private fun copy(t: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("translation", t))
    }

    companion object {
        const val EXTRA_SENDER = "sender"
        const val EXTRA_ORIGINAL = "original"
        const val EXTRA_TRANSLATION = "translation"
        const val EXTRA_FROM = "from"
        const val EXTRA_TO = "to"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_OPEN_ORIGINAL = "open_original"
    }
}
