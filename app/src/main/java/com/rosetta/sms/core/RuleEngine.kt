package com.rosetta.sms.core

object RuleEngine {

    /** @param detected ML Kit code of the message language, or null if it couldn't be detected. */
    fun decide(rules: List<Rule>, settings: Settings, msg: IncomingMessage, detected: String?): Decision {
        for (rule in rules) {
            if (rule.enabled && matches(rule, msg, detected)) {
                return Decision(rule.mode, rule.target, rule.name)
            }
        }
        return Decision(settings.defaultMode, settings.defaultTarget, "Default")
    }

    fun matches(rule: Rule, msg: IncomingMessage, detected: String?): Boolean {
        if (rule.app != null && rule.app != msg.pkg) return false
        if (rule.fromLang != null && (detected == null || Translit.base(rule.fromLang) != Translit.base(detected))) return false
        val pattern = rule.sender?.trim().orEmpty()
        if (pattern.isNotEmpty() && !senderMatches(pattern, msg.sender)) return false
        return true
    }

    fun senderMatches(pattern: String, sender: String): Boolean =
        if (pattern.startsWith("re:", ignoreCase = true)) {
            runCatching { Regex(pattern.substring(3), RegexOption.IGNORE_CASE).containsMatchIn(sender) }
                .getOrDefault(false)
        } else {
            sender.contains(pattern, ignoreCase = true)
        }

    /** True if [pattern] is a `re:` pattern that fails to compile (for editor validation). */
    fun isBadRegex(pattern: String): Boolean =
        pattern.startsWith("re:", ignoreCase = true) &&
            runCatching { Regex(pattern.substring(3)) }.isFailure
}
