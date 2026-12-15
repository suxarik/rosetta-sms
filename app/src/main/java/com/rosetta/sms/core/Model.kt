package com.rosetta.sms.core

import java.util.UUID

/** What to do with a message that matches a rule. */
enum class Mode { AUTO, MANUAL, OFF }

/**
 * One translation rule. Rules are evaluated top to bottom; the first enabled rule whose
 * conditions ALL hold decides what happens. A null condition means "don't care".
 */
data class Rule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New rule",
    val enabled: Boolean = true,
    /** Only messages from this app (package name). */
    val app: String? = null,
    /** Sender/contact filter. Plain text = case-insensitive "contains"; prefix `re:` = regex. */
    val sender: String? = null,
    /** Only when the detected source language is this one (ML Kit code, e.g. "es"). */
    val fromLang: String? = null,
    val mode: Mode = Mode.AUTO,
    /** Language to translate into (ML Kit code). Ignored for [Mode.OFF]. */
    val target: String = "en",
)

data class Settings(
    val enabled: Boolean = true,
    val defaultMode: Mode = Mode.AUTO,
    val defaultTarget: String = "en",
    /** Target used when translating text you are composing (select-text menu on an editable field). */
    val outgoingTarget: String = "en",
    /** Cancel the original notification once the translated one is shown. */
    val replaceOriginal: Boolean = true,
    /** Download language packs on unmetered networks only (for background/auto translation). */
    val wifiOnlyDownloads: Boolean = true,
    /** Show a quiet "Translate" prompt notification for messages handled in manual mode. */
    val manualPrompts: Boolean = true,
    /** Extra apps (beyond auto-detected SMS apps) whose notifications are translated. */
    val extraApps: Set<String> = emptySet(),
)

data class IncomingMessage(val pkg: String, val sender: String, val text: String)

data class Decision(val mode: Mode, val target: String, val reason: String)
