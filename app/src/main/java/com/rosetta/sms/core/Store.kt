package com.rosetta.sms.core

import android.content.Context
import com.google.mlkit.nl.translate.TranslateLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Tiny persistence layer: settings + rules as JSON in SharedPreferences, exposed as StateFlows. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("rosetta", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings

    private val _rules = MutableStateFlow(loadRules())
    val rules: StateFlow<List<Rule>> = _rules

    fun updateSettings(block: (Settings) -> Settings) {
        val next = block(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY_SETTINGS, next.toJson().toString()).apply()
    }

    fun updateRules(block: (List<Rule>) -> List<Rule>) {
        val next = block(_rules.value)
        _rules.value = next
        prefs.edit().putString(KEY_RULES, JSONArray(next.map { it.toJson() }).toString()).apply()
    }

    private fun loadSettings(): Settings {
        val raw = prefs.getString(KEY_SETTINGS, null)
        val deviceLang = TranslateLanguage.fromLanguageTag(Locale.getDefault().language) ?: TranslateLanguage.ENGLISH
        val base = Settings(defaultTarget = deviceLang, outgoingTarget = deviceLang)
        return if (raw == null) base else runCatching { settingsFromJson(JSONObject(raw), base) }.getOrDefault(base)
    }

    private fun loadRules(): List<Rule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { ruleFromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_RULES = "rules"
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key) || !has(key)) null else getString(key).takeIf { it.isNotEmpty() }

private fun Rule.toJson() = JSONObject()
    .put("id", id).put("name", name).put("enabled", enabled)
    .put("app", app ?: JSONObject.NULL).put("sender", sender ?: JSONObject.NULL)
    .put("fromLang", fromLang ?: JSONObject.NULL)
    .put("mode", mode.name).put("target", target)

private fun ruleFromJson(o: JSONObject) = Rule(
    id = o.getString("id"),
    name = o.optString("name", "Rule"),
    enabled = o.optBoolean("enabled", true),
    app = o.optStringOrNull("app"),
    sender = o.optStringOrNull("sender"),
    fromLang = o.optStringOrNull("fromLang"),
    mode = runCatching { Mode.valueOf(o.getString("mode")) }.getOrDefault(Mode.AUTO),
    target = o.optString("target", "en"),
)

private fun Settings.toJson() = JSONObject()
    .put("enabled", enabled).put("defaultMode", defaultMode.name)
    .put("defaultTarget", defaultTarget).put("outgoingTarget", outgoingTarget)
    .put("replaceOriginal", replaceOriginal).put("wifiOnlyDownloads", wifiOnlyDownloads)
    .put("manualPrompts", manualPrompts)
    .put("extraApps", JSONArray(extraApps.toList()))

private fun settingsFromJson(o: JSONObject, d: Settings): Settings {
    val apps = o.optJSONArray("extraApps")
    return Settings(
        enabled = o.optBoolean("enabled", d.enabled),
        defaultMode = runCatching { Mode.valueOf(o.getString("defaultMode")) }.getOrDefault(d.defaultMode),
        defaultTarget = o.optString("defaultTarget", d.defaultTarget),
        outgoingTarget = o.optString("outgoingTarget", d.outgoingTarget),
        replaceOriginal = o.optBoolean("replaceOriginal", d.replaceOriginal),
        wifiOnlyDownloads = o.optBoolean("wifiOnlyDownloads", d.wifiOnlyDownloads),
        manualPrompts = o.optBoolean("manualPrompts", d.manualPrompts),
        extraApps = if (apps == null) emptySet() else (0 until apps.length()).map { apps.getString(it) }.toSet(),
    )
}
