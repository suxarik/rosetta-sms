package com.rosetta.sms.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column as Col
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rosetta.sms.core.Apps
import com.rosetta.sms.core.EventLog
import com.rosetta.sms.core.ListenerHealth
import com.rosetta.sms.rosetta
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val store = ctx.rosetta.store
    val settings by store.settings.collectAsState()

    // Re-check permissions every time the user comes back from system settings.
    var listenerOk by remember { mutableStateOf(false) }
    var postOk by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        listenerOk = ctx.packageName in NotificationManagerCompat.getEnabledListenerPackages(ctx)
        // If the OS stopped our listener (e.g. app swiped away on an aggressive ROM), opening the app revives it.
        if (listenerOk && EventLog.connectedAt.value == null) ListenerHealth.rebind(ctx)
        postOk = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { postOk = it }

    val connectedAt by EventLog.connectedAt.collectAsState()
    val events by EventLog.events.collectAsState()
    var picking by remember { mutableStateOf(false) }
    val smsApps = remember { Apps.smsApps(ctx) }

    Column(
        modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Rosetta SMS", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Translates incoming messages from any SMS app on-device. Works through notifications, so there's nothing to replace or configure in your messaging app.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionCard("Setup") {
            StatusRow("Notification access", listenerOk, "Lets Rosetta see incoming messages") {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            if (!listenerOk) Text(
                "If the switch is greyed out or refuses to turn on (apps installed from a file/GitHub are \"restricted\"): open Android Settings → Apps → Rosetta SMS → ⋮ menu → Allow restricted settings, then try again.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (listenerOk) {
                StatusRow(
                    "Listening for messages", connectedAt != null,
                    if (connectedAt != null) "Connected since ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(connectedAt!!))}"
                    else "Not connected — the system stopped it or hasn't started it yet",
                    fixLabel = "Reconnect",
                ) { ListenerHealth.rebind(ctx) }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                StatusRow("Post notifications", postOk, "Needed to show translations") {
                    askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            SwitchRow("Translation enabled", checked = settings.enabled) { v -> store.updateSettings { it.copy(enabled = v) } }
            Text(
                "Phones from vivo, Xiaomi, Huawei, OnePlus, Samsung… may stop background apps. If automatic translation stops working, allow Rosetta to run in the background (Autostart / unrestricted battery) and lock it in the recent-apps list — swiping it away can disable it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text("Battery settings") }
        }

        SectionCard("Recent activity") {
            Text(
                "What Rosetta did with notifications from watched apps — no message text is shown or stored. If nothing appears here after you receive an SMS, the SMS app's notifications aren't reaching Rosetta.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (events.isEmpty()) Text("No activity yet.", style = MaterialTheme.typography.bodyMedium)
            events.take(12).forEach { e ->
                Col(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Col(Modifier.weight(1f)) {
                            Text(
                                "${DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(e.time))} · ${Apps.label(ctx, e.pkg)} · ${e.kind}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            if (e.detail.isNotBlank()) Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (e.candidate) Button({ store.updateSettings { it.copy(extraApps = it.extraApps + e.pkg) } }) { Text("Watch") }
                    }
                }
            }
            if (events.isNotEmpty()) TextButton({ EventLog.clear() }) { Text("Clear") }
        }

        SectionCard("Default behaviour") {
            Text("Used when no rule matches. Add rules for specific senders, apps or languages in the Rules tab.", style = MaterialTheme.typography.bodySmall)
            ModePicker(settings.defaultMode) { m -> store.updateSettings { it.copy(defaultMode = m) } }
            LanguagePicker("Translate incoming messages into", settings.defaultTarget, { c -> if (c != null) store.updateSettings { it.copy(defaultTarget = c) } })
            LanguagePicker("Translate my outgoing text into", settings.outgoingTarget, { c -> if (c != null) store.updateSettings { it.copy(outgoingTarget = c) } })
            SwitchRow("Replace original notification", "Dismiss the original once the translation is shown (reply actions are kept)", settings.replaceOriginal) { v ->
                store.updateSettings { it.copy(replaceOriginal = v) }
            }
            SwitchRow("Manual prompts", "In manual mode, show a quiet notification with a Translate button", settings.manualPrompts) { v ->
                store.updateSettings { it.copy(manualPrompts = v) }
            }
            SwitchRow("Wi-Fi only for auto downloads", "Language packs are ~30 MB each", settings.wifiOnlyDownloads) { v ->
                store.updateSettings { it.copy(wifiOnlyDownloads = v) }
            }
        }

        SectionCard("Watched apps") {
            Text("Your default SMS app is detected automatically (and follows you if you switch). Add RCS/chat apps if you want them translated too.", style = MaterialTheme.typography.bodySmall)
            smsApps.sortedBy { Apps.label(ctx, it).lowercase() }.forEach { pkg ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Apps.label(ctx, pkg), Modifier.weight(1f))
                    Text("auto-detected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            settings.extraApps.minus(smsApps).sortedBy { Apps.label(ctx, it).lowercase() }.forEach { pkg ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Apps.label(ctx, pkg), Modifier.weight(1f))
                    IconButton({ store.updateSettings { it.copy(extraApps = it.extraApps - pkg) } }) { Icon(Icons.Default.Close, "Remove") }
                }
            }
            OutlinedButton({ picking = true }) { Text("Add app…") }
        }

        SectionCard("Manual translation anywhere") {
            Text(
                "Select text in any app and choose “Translate with Rosetta” from the selection menu (it may be under ⋮ / More). " +
                    "In a text box it can replace your text with the translation — handy for replying in the other person's language. " +
                    "You can also use Share → Rosetta SMS.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (picking) AppPickerDialog(onDismiss = { picking = false }) { pkg ->
        store.updateSettings { it.copy(extraApps = it.extraApps + pkg) }
        picking = false
    }
}

@Composable
private fun StatusRow(title: String, ok: Boolean, hint: String, fixLabel: String = "Grant", onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.Warning, null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) Button(onFix) { Text(fixLabel) }
    }
}

@Composable
private fun AppPickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps = remember { Apps.launcherApps(ctx) }
    var q by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text("Watch which app?") },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                        TextButton({ onPick(a.pkg) }, Modifier.fillMaxWidth()) { Text(a.label, Modifier.fillMaxWidth()) }
                    }
                }
            }
        },
    )
}
