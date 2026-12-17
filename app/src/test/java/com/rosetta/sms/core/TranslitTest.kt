package com.rosetta.sms.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslitTest {
    @Test fun georgianBasic() {
        assertEquals("გამარჯობა, როგორ ხარ?", Translit.toNative("gamarjoba, rogor xar?", "ka"))
        assertEquals("მადლობა", Translit.toNative("madloba", "ka"))
    }

    @Test fun georgianDigraphsAndCapitals() {
        assertEquals("შენ", Translit.toNative("shen", "ka"))
        assertEquals("ხარ", Translit.toNative("khar", "ka"))
        assertEquals("ღამე", Translit.toNative("ghame", "ka"))
        assertEquals("წიგნი", Translit.toNative("wigni", "ka"))
        assertEquals("წ", Translit.toNative("ts'", "ka"))
        assertEquals("მოგეწონა", Translit.toNative("mogewona", "ka"))
        // Mid-word capital picks the aspirated/alternate sound, a sentence-initial one does not.
        assertEquals("ტბილისი", Translit.toNative("Tbilisi", "ka"))
        assertEquals("ვუთხარი", Translit.toNative("vuTxari", "ka"))
    }

    @Test fun georgianKeepsPunctuationAndDigits() {
        assertEquals("ხვალ 8:30-ზე!", Translit.toNative("xval 8:30-ze!", "ka"))
    }

    @Test fun russian() {
        assertEquals("привет как дела", Translit.toNative("privet kak dela", "ru"))
        assertEquals("спасибо", Translit.toNative("spasibo", "ru"))
        assertEquals("хорошо", Translit.toNative("khorosho", "ru"))
        assertEquals("мой", Translit.toNative("moy", "ru"))
        assertEquals("Я пришёл", Translit.toNative("Ya prishyol", "ru"))
    }

    @Test fun detectsRomanizedGeorgian() {
        assertTrue(Translit.looksLikeRomanizedGeorgian("gamarjoba, rogor xar?"))
        assertTrue(Translit.looksLikeRomanizedGeorgian("Dges saxlshi var, xval shevxvdet"))
        assertTrue(Translit.looksLikeRomanizedGeorgian("madloba"))
    }

    @Test fun doesNotMistakeOtherLanguages() {
        assertFalse(Translit.looksLikeRomanizedGeorgian("Hello, how are you? See you at eight o'clock."))
        assertFalse(Translit.looksLikeRomanizedGeorgian("ok"))
        assertFalse(Translit.looksLikeRomanizedGeorgian("Hola, como estas? Nos vemos manana"))
        assertFalse(Translit.looksLikeRomanizedGeorgian("Привет, как дела?"))
        assertFalse(Translit.looksLikeRomanizedGeorgian("გამარჯობა, როგორ ხარ?"))
    }

    @Test fun ruleMatchesRomanizedByBaseLanguage() {
        val msg = IncomingMessage("pkg", "s", "t")
        val rule = Rule(id = "1", name = "ka", fromLang = "ka", mode = Mode.AUTO, target = "en")
        assertTrue(RuleEngine.matches(rule, msg, "ka-Latn"))
        assertTrue(RuleEngine.matches(rule, msg, "ka"))
        assertFalse(RuleEngine.matches(rule, msg, "ru-Latn"))
    }
}
