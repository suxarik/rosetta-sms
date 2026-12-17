package com.rosetta.sms.core

/**
 * Messages typed in Latin letters for a language that has its own script ("gamarjoba, rogor xar?").
 * Translation models only understand the native script, so we convert first and translate after.
 * This is a best-effort, rule-based conversion: chat spelling isn't standardised, so some words come out
 * slightly off. Supported: Georgian (detected by vocabulary) and Russian (detected by ML Kit as "ru-Latn").
 */
object Translit {
    const val SUFFIX = "-Latn"
    val supported = setOf("ka", "ru")

    fun isRomanized(code: String) = code.endsWith(SUFFIX)
    fun base(code: String) = code.substringBefore('-')

    /** True when nearly all letters are plain Latin (so the text can't already be in the native script). */
    fun isMostlyLatin(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        return letters.count { it in 'a'..'z' || it in 'A'..'Z' }.toDouble() / letters.length >= 0.9
    }

    fun toNative(text: String, lang: String): String = when (lang) {
        "ka" -> georgian(text)
        "ru" -> russian(text)
        else -> text
    }

    // ---------- detection (Georgian) ----------

    /** ML Kit can't identify Georgian written in Latin letters, so recognise it by common words. */
    fun looksLikeRomanizedGeorgian(text: String): Boolean {
        if (!isMostlyLatin(text)) return false
        val tokens = Regex("[a-z']+").findAll(text.lowercase()).map { it.value.trim('\'') }.filter { it.isNotEmpty() }.toList()
        if (tokens.isEmpty()) return false
        var score = 0.0
        for (t in tokens) score += when (t) { in STRONG -> 1.0; in WEAK -> 0.5; else -> 0.0 }
        return score >= 2.0 && score / tokens.size >= 0.2 || score >= 1.0 && tokens.size <= 3
    }

    private val STRONG = setOf(
        "gamarjoba", "gamarjobat", "gagimarjos", "rogor", "rogora", "xar", "khar", "kargad", "kargia", "kargi", "diax", "diakh",
        "madloba", "gmadlob", "gmadlobt", "nakhvamdis", "naxvamdis", "minda", "mindoda", "aris", "aqvs", "aqvt", "gaqvs", "gaqvt",
        "chemi", "sheni", "chveni", "tkveni", "chven", "tkven", "shen", "rodis", "ratom", "magram", "shemidzlia", "sheidzleba",
        "unda", "undoda", "dges", "dghes", "xval", "khval", "gushin", "dilit", "saghamo", "saxli", "sakhli", "samushao",
        "mshobeli", "megobari", "gtxov", "gtkhov", "bodishi", "mgoni", "vici", "gaxsovs", "gakhsovs", "shemdeg", "axla", "akhla",
        "ukve", "kvelaferi", "yvelaferi", "rogorc", "mivdivar", "movdivar", "modi", "mova", "midis", "movida", "var", "vart",
        "qartulad", "kartulad", "kartuli", "qartuli", "xo", "kho", "shevxvdet", "gadmogidzaxeb", "dagirekav",
        "damidzaxe", "gamomigzavne", "gamogzavne", "gaigzavna", "mogwer", "momwere", "gilocav", "gilocavt", "bednieri",
    )

    private val WEAK = setOf("ra", "me", "da", "ar", "ara", "ki", "es", "is", "ik", "aq", "mere", "jer", "tu", "rom", "sad", "vin", "rac", "ase", "nu")

    // ---------- Georgian: Latin chat spelling → Mkhedruli ----------

    private val KA_DIGRAPHS = listOf(
        "sh" to 'შ', "ch" to 'ჩ', "kh" to 'ხ', "gh" to 'ღ', "zh" to 'ჟ', "dz" to 'ძ', "ts" to 'ც', "th" to 'თ', "ph" to 'ფ',
    )
    private val KA_EJECTIVE = mapOf("ts" to 'წ', "ch" to 'ჭ')
    private val KA = mapOf(
        'a' to 'ა', 'b' to 'ბ', 'c' to 'ც', 'd' to 'დ', 'e' to 'ე', 'f' to 'ფ', 'g' to 'გ', 'h' to 'ჰ', 'i' to 'ი', 'j' to 'ჯ',
        'k' to 'კ', 'l' to 'ლ', 'm' to 'მ', 'n' to 'ნ', 'o' to 'ო', 'p' to 'პ', 'q' to 'ქ', 'r' to 'რ', 's' to 'ს', 't' to 'ტ',
        'u' to 'უ', 'v' to 'ვ', 'w' to 'წ', 'x' to 'ხ', 'y' to 'ყ', 'z' to 'ზ',
    )
    /** Capital letters in the middle of a word are the usual shorthand for the "other" sound. */
    private val KA_CAPITAL = mapOf('T' to 'თ', 'S' to 'შ', 'C' to 'ჩ', 'Z' to 'ძ', 'W' to 'ჭ', 'R' to 'ღ', 'J' to 'ჟ')

    private fun georgian(text: String): String {
        val out = StringBuilder()
        var i = 0
        var wordStart = true
        while (i < text.length) {
            val ch = text[i]
            if (!(ch in 'a'..'z' || ch in 'A'..'Z')) {
                out.append(ch); wordStart = !ch.isLetterOrDigit() && ch != '\''; i++; continue
            }
            // Word-initial capitals are just sentence case; mid-word capitals select the alternate sound.
            val word = Regex("[A-Za-z]+").find(text, i)!!.value
            val allCaps = word.length > 1 && word.all { it.isUpperCase() }
            val isStart = wordStart
            val c = if (allCaps || isStart) ch.lowercaseChar() else ch
            val cap = KA_CAPITAL[ch]
            if (cap != null && !isStart && !allCaps) { out.append(cap); i++; wordStart = false; continue }
            val two = text.substring(i, minOf(i + 2, text.length)).lowercase()
            val dg = KA_DIGRAPHS.firstOrNull { two == it.first }
            if (dg != null) {
                val next = text.getOrNull(i + 2)
                val ej = if (next == '\'' || next == '’') KA_EJECTIVE[dg.first] else null
                if (ej != null) { out.append(ej); i += 3 } else { out.append(dg.second); i += 2 }
                wordStart = false; continue
            }
            out.append(KA[c.lowercaseChar()] ?: ch)
            i++; wordStart = false
        }
        return out.toString()
    }

    // ---------- Russian: Latin chat spelling → Cyrillic ----------

    private val RU_MULTI = listOf(
        "shch" to "щ", "sch" to "щ", "yo" to "ё", "jo" to "ё", "yu" to "ю", "ju" to "ю", "ya" to "я", "ja" to "я",
        "ye" to "е", "zh" to "ж", "kh" to "х", "ts" to "ц", "ch" to "ч", "sh" to "ш",
    )
    private val RU = mapOf(
        'a' to "а", 'b' to "б", 'c' to "ц", 'd' to "д", 'e' to "е", 'f' to "ф", 'g' to "г", 'h' to "х", 'i' to "и", 'j' to "й",
        'k' to "к", 'l' to "л", 'm' to "м", 'n' to "н", 'o' to "о", 'p' to "п", 'q' to "к", 'r' to "р", 's' to "с", 't' to "т",
        'u' to "у", 'v' to "в", 'w' to "в", 'x' to "х", 'y' to "ы", 'z' to "з",
    )
    private val VOWELS = "aeiouy"

    private fun russian(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val lower = ch.lowercaseChar()
            if (!(lower in 'a'..'z')) {
                out.append(when (ch) { '\'', '’' -> "ь"; else -> ch.toString() }); i++; continue
            }
            val rest = text.substring(i).lowercase()
            val multi = RU_MULTI.firstOrNull { rest.startsWith(it.first) }
            val prevVowel = i > 0 && text[i - 1].lowercaseChar() in VOWELS.toList()
            val piece: String
            val len: Int
            if (multi != null) { piece = multi.second; len = multi.first.length }
            else if (lower == 'y' && prevVowel) { piece = "й"; len = 1 }
            else { piece = RU[lower]!!; len = 1 }
            out.append(if (ch.isUpperCase()) piece.replaceFirstChar { it.uppercase() } else piece)
            i += len
        }
        return out.toString()
    }
}
