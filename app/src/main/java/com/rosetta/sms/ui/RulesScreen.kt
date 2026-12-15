package com.rosetta.sms.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.rosetta.sms.core.Apps
import com.rosetta.sms.core.Langs
import com.rosetta.sms.core.Mode
import com.rosetta.sms.core.Rule
import com.rosetta.sms.core.RuleEngine
import com.rosetta.sms.rosetta

@Composable
fun RulesScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val store = ctx.rosetta.store
    val rules by store.rules.collectAsState()
    val settings by store.settings.collectAsState()
    var editing by remember { mutableStateOf<Rule?>(null) }
    var isNew by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Text("Rules", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
            Text(
                "Checked top to bottom — the first rule that matches wins. If none match, the default behaviour from Home applies.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            if (rules.isEmpty()) {
                Text(
                    "No rules yet. Example: “sender contains BANK → Off”, or “Spanish → English, Auto”.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 24.dp),
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)) {
                itemsIndexed(rules, key = { _, r -> r.id }) { i, r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                                    Text(describe(ctx, r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(r.enabled, { v -> store.updateRules { l -> l.map { if (it.id == r.id) it.copy(enabled = v) else it } } })
                            }
                            Row {
                                IconButton({ store.updateRules { it.move(i, -1) } }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move up") }
                                IconButton({ store.updateRules { it.move(i, +1) } }, enabled = i < rules.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Move down") }
                                Box(Modifier.weight(1f))
                                IconButton({ editing = r; isNew = false }) { Icon(Icons.Default.Edit, "Edit") }
                                IconButton({ store.updateRules { l -> l.filter { it.id != r.id } } }) { Icon(Icons.Default.Delete, "Delete") }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { editing = Rule(target = settings.defaultTarget); isNew = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Default.Add, "Add rule") }
    }

    editing?.let { draft ->
        RuleEditor(draft, onDismiss = { editing = null }) { saved ->
            store.updateRules { l -> if (isNew) l + saved else l.map { if (it.id == saved.id) saved else it } }
            editing = null
        }
    }
}

private fun List<Rule>.move(i: Int, delta: Int): List<Rule> {
    val j = i + delta
    if (j !in indices) return this
    return toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
}

private fun describe(ctx: android.content.Context, r: Rule): String {
    val whens = buildList {
        add(r.app?.let { "app: ${Apps.label(ctx, it)}" } ?: "any app")
        r.sender?.takeIf { it.isNotBlank() }?.let { add("sender: $it") }
        r.fromLang?.let { add("language: ${Langs.name(it)}") }
    }.joinToString(" · ")
    val then = when (r.mode) {
        Mode.OFF -> "don't translate"
        Mode.AUTO -> "auto → ${Langs.name(r.target)}"
        Mode.MANUAL -> "manual → ${Langs.name(r.target)}"
    }
    return "$whens\n$then"
}

@Composable
private fun RuleEditor(initial: Rule, onDismiss: () -> Unit, onSave: (Rule) -> Unit) {
    val ctx = LocalContext.current
    val settings by ctx.rosetta.store.settings.collectAsState()
    var r by remember { mutableStateOf(initial) }
    val appChoices = remember(settings) { (Apps.smsApps(ctx) + settings.extraApps).sortedBy { Apps.label(ctx, it).lowercase() } }
    var appMenu by remember { mutableStateOf(false) }
    val badRegex = r.sender?.let(RuleEngine::isBadRegex) == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rule") },
        confirmButton = { TextButton({ onSave(r) }, enabled = !badRegex) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(r.name, { r = r.copy(name = it) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("When…", style = MaterialTheme.typography.labelLarge)
                Box {
                    OutlinedButton({ appMenu = true }, Modifier.fillMaxWidth()) {
                        Text("App: " + (r.app?.let { Apps.label(ctx, it) } ?: "any"), Modifier.weight(1f))
                    }
                    DropdownMenu(appMenu, { appMenu = false }) {
                        DropdownMenuItem({ Text("Any app") }, { r = r.copy(app = null); appMenu = false })
                        appChoices.forEach { p -> DropdownMenuItem({ Text(Apps.label(ctx, p)) }, { r = r.copy(app = p); appMenu = false }) }
                    }
                }
                OutlinedTextField(
                    r.sender.orEmpty(), { r = r.copy(sender = it.ifBlank { null }) },
                    label = { Text("Sender contains (empty = anyone)") },
                    supportingText = { Text(if (badRegex) "Invalid regex" else "Name or number. Prefix with re: for a regex, e.g. re:^\\+49") },
                    isError = badRegex, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                LanguagePicker("Message language is", r.fromLang, { r = r.copy(fromLang = it) }, anyLabel = "Any language")

                Text("Then…", style = MaterialTheme.typography.labelLarge)
                ModePicker(r.mode) { r = r.copy(mode = it) }
                if (r.mode != Mode.OFF) {
                    LanguagePicker("Translate into", r.target, { if (it != null) r = r.copy(target = it) })
                }
            }
        },
    )
}
