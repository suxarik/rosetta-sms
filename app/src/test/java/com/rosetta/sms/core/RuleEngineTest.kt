package com.rosetta.sms.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private val settings = Settings(defaultMode = Mode.AUTO, defaultTarget = "en")
    private val msg = IncomingMessage("com.sms.app", "Mama", "Hola, ¿cómo estás?")

    @Test fun `no rules falls back to defaults`() {
        val d = RuleEngine.decide(emptyList(), settings, msg, "es")
        assertEquals(Decision(Mode.AUTO, "en", "Default"), d)
    }

    @Test fun `first matching rule wins`() {
        val rules = listOf(
            Rule(name = "bank off", sender = "bank", mode = Mode.OFF),
            Rule(name = "mama de", sender = "mama", mode = Mode.MANUAL, target = "de"),
            Rule(name = "catch all", mode = Mode.AUTO, target = "fr"),
        )
        assertEquals(Decision(Mode.MANUAL, "de", "mama de"), RuleEngine.decide(rules, settings, msg, "es"))
    }

    @Test fun `disabled rules are skipped`() {
        val rules = listOf(Rule(name = "off", enabled = false, mode = Mode.OFF))
        assertEquals("Default", RuleEngine.decide(rules, settings, msg, "es").reason)
    }

    @Test fun `app and language conditions are ANDed`() {
        val r = Rule(app = "com.sms.app", fromLang = "es", target = "ru")
        assertTrue(RuleEngine.matches(r, msg, "es"))
        assertFalse(RuleEngine.matches(r, msg, "pt"))
        assertFalse(RuleEngine.matches(r, msg, null))
        assertFalse(RuleEngine.matches(r, msg.copy(pkg = "other"), "es"))
    }

    @Test fun `sender matching is case-insensitive contains, or regex with re prefix`() {
        assertTrue(RuleEngine.senderMatches("MAMA", "mama"))
        assertTrue(RuleEngine.senderMatches("re:^\\+49", "+4915112345"))
        assertFalse(RuleEngine.senderMatches("re:^\\+49", "+3815112345"))
        assertFalse(RuleEngine.senderMatches("re:(", "anything")) // bad regex never matches
        assertTrue(RuleEngine.isBadRegex("re:("))
        assertFalse(RuleEngine.isBadRegex("plain ("))
    }

    @Test fun `blank sender pattern matches everyone`() {
        assertTrue(RuleEngine.matches(Rule(sender = "  "), msg, "es"))
    }
}
