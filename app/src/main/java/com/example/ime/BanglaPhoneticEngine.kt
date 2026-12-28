package com.example.ime

import kotlin.math.abs

/**
 * Deterministic Ridmik / Avro-inspired Romanized Banglish -> Bengali script transliterator
 * upgraded with:
 * - Rich BanglishLexicon (400+ words including English-in-Bangla loanwords like science -> সায়েন্স)
 * - Prefix completion BEFORE finishing typing (e.g., "sci" -> সায়েন্স, "bangl" -> বাংলা/বাংলাদেশ)
 * - Phonetic skeleton & fuzzy edit-distance ranking
 * - Personal learned word frequency boosting
 */
object BanglaPhoneticEngine {

    private val latinSkeletonIndex: Map<String, List<String>> by lazy {
        BanglishLexicon.latinKeys.groupBy { KeyboardSuggestionEngine.latinSkeleton(it) }
    }

    private val banglaPriorMap: Map<String, Int> by lazy {
        BanglaVocab.words.withIndex().associate { (idx, w) -> w to (BanglaVocab.words.size - idx) }
    }

    // Longest-match-first consonant / conjunct / special tokens
    private val CONSONANTS = listOf(
        "chh" to "ছ",
        "kSh" to "ক্ষ",
        "kkh" to "ক্ষ",
        "jNG" to "জ্ঞ",
        "shr" to "শ্র",
        "kh" to "খ",
        "gh" to "ঘ",
        "Ng" to "ঙ",
        "ng" to "ং",
        "ch" to "চ",
        "jh" to "ঝ",
        "NG" to "ঞ",
        "Th" to "ঠ",
        "Dh" to "ঢ",
        "th" to "থ",
        "dh" to "ধ",
        "ph" to "ফ",
        "bh" to "ভ",
        "sh" to "শ",
        "Sh" to "ষ",
        "Rh" to "ঢ়",
        "pr" to "প্র",
        "kr" to "ক্র",
        "gr" to "গ্র",
        "tr" to "ত্র",
        "dr" to "দ্র",
        "br" to "ব্র",
        "fr" to "ফ্র",
        "nt" to "ন্ত",
        "nd" to "ন্দ",
        "st" to "স্ট",
        "k" to "ক",
        "g" to "গ",
        "c" to "চ",
        "j" to "জ",
        "T" to "ট",
        "D" to "ড",
        "N" to "ণ",
        "t" to "ত",
        "d" to "দ",
        "n" to "ন",
        "p" to "প",
        "f" to "ফ",
        "b" to "ব",
        "v" to "ভ",
        "m" to "ম",
        "z" to "য",
        "r" to "র",
        "l" to "ল",
        "S" to "শ",
        "s" to "স",
        "h" to "হ",
        "R" to "ড়",
        "y" to "য়",
        "w" to "ও",
        "x" to "ক্স",
        "q" to "ক"
    )

    // (latin, independent vowel, dependent vowel sign / kar)
    private val VOWELS = listOf(
        Triple("rri", "ঋ", "ৃ"),
        Triple("aa", "আ", "া"),
        Triple("ee", "ঈ", "ী"),
        Triple("oo", "ঊ", "ূ"),
        Triple("oi", "ঐ", "ৈ"),
        Triple("OI", "ঐ", "ৈ"),
        Triple("ou", "ঔ", "ৌ"),
        Triple("OU", "ঔ", "ৌ"),
        Triple("A", "আ", "া"),
        Triple("a", "অ", "া"),
        Triple("i", "ই", "ি"),
        Triple("I", "ঈ", "ী"),
        Triple("u", "উ", "ু"),
        Triple("U", "ঊ", "ূ"),
        Triple("e", "এ", "ে"),
        Triple("E", "এ", "ে"),
        Triple("o", "অ", ""),
        Triple("O", "ও", "ো")
    )

    private val DIGITS = mapOf(
        '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
        '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
    )

    fun suggestions(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Direct cross-script recovery if Devanagari text is passed
        BanglishLexicon.devanagariToBangla[trimmed]?.let { recovered ->
            return listOf(recovered, trimmed)
        }

        val lower = trimmed.lowercase()
        val scored = LinkedHashMap<String, Int>()

        fun addCandidate(bn: String, score: Int) {
            if (bn.isBlank()) return
            val boosted = score + PersonalDictionaryStore.frequencyOf(bn) * 160 + (banglaPriorMap[bn] ?: 0) / 8
            val prev = scored[bn]
            if (prev == null || boosted > prev) {
                scored[bn] = boosted
            }
        }

        // 1. Exact Banglish/loanword lexicon match (highest accuracy)
        BanglishLexicon.wordMap[lower]?.let { addCandidate(it, 12_000) }

        // 2. Prefix completion in BanglishLexicon (predicts BEFORE finishing typing!)
        if (lower.length >= 2) {
            BanglishLexicon.latinKeys.forEach { key ->
                if (key.startsWith(lower) && key != lower) {
                    val bn = BanglishLexicon.wordMap[key] ?: return@forEach
                    val score = 7_500 - (key.length - lower.length) * 80
                    addCandidate(bn, score)
                }
            }
        }

        // 3. Phonetic skeleton match (e.g., "sience", "sayens", "saiens" -> "সায়েন্স")
        if (lower.length >= 2) {
            val skel = KeyboardSuggestionEngine.latinSkeleton(lower)
            latinSkeletonIndex[skel]?.forEach { key ->
                val bn = BanglishLexicon.wordMap[key] ?: return@forEach
                addCandidate(bn, 6_400 - abs(key.length - lower.length) * 40)
            }
        }

        // 4. Deterministic rule-based Avro transliteration
        val phonetic = transliterateRules(trimmed)
        if (phonetic.isNotBlank()) {
            addCandidate(phonetic, 5_600)
            // Also check personal learned Bangla words & BanglaVocab starting with phonetic output
            if (phonetic.length >= 2) {
                PersonalDictionaryStore.learnedWordsStartingWith(phonetic, isBangla = true, limit = 4)
                    .forEach { (w, freq) -> addCandidate(w, 8_200 + freq * 120) }
                BanglaVocab.words.forEach { word ->
                    if (word.startsWith(phonetic) && word != phonetic) {
                        addCandidate(word, 5_900 - (word.length - phonetic.length) * 35)
                    }
                }
            }
        }

        // 5. Fuzzy typo fallback across BanglishLexicon (for words len >= 4)
        if (lower.length >= 4 && scored.size < 3) {
            val maxDist = if (lower.length >= 6) 2 else 1
            BanglishLexicon.latinKeys.forEach { key ->
                if (key == lower || abs(key.length - lower.length) > maxDist) return@forEach
                val d = KeyboardSuggestionEngine.damerauLevenshtein(lower, key, maxDist)
                if (d in 1..maxDist) {
                    val bn = BanglishLexicon.wordMap[key] ?: return@forEach
                    addCandidate(bn, if (d == 1) 4_800 else 3_900)
                }
            }
        }

        val ranked = scored.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .toMutableList()

        // Ensure raw Romanized word can still be picked as 3rd fallback if space remains
        if (ranked.size < 3 && trimmed !in ranked) {
            ranked.add(trimmed)
        }

        // Subtle 'ো' alternative when helpful and slots still open
        if (ranked.size < 3 && lower.endsWith("o") && phonetic.isNotBlank() && !ranked.any { it.endsWith("ো") }) {
            val withOkar = phonetic.trimEnd() + "ো"
            if (withOkar.length <= 24) ranked.add(withOkar)
        }

        return ranked.take(3)
    }

    fun transliterate(input: String): String {
        if (input.isEmpty()) return ""
        BanglishLexicon.devanagariToBangla[input]?.let { return it }
        BanglishLexicon.wordMap[input.lowercase()]?.let { return it }
        return transliterateRules(input)
    }

    private fun transliterateRules(input: String): String {
        val sb = StringBuilder()
        var i = 0
        var afterConsonant = false

        while (i < input.length) {
            val ch = input[i]

            DIGITS[ch]?.let {
                sb.append(it)
                afterConsonant = false
                i++
                continue
            }

            when (ch) {
                ':' -> {
                    sb.append('ঃ')
                    afterConsonant = false
                    i++
                    continue
                }
                '^' -> {
                    sb.append('ঁ')
                    afterConsonant = false
                    i++
                    continue
                }
                '.' -> {
                    sb.append('।')
                    afterConsonant = false
                    i++
                    continue
                }
                '`' -> {
                    sb.append('্')
                    afterConsonant = false
                    i++
                    continue
                }
            }

            val matchedVowel = matchVowel(input, i)
            if (matchedVowel != null) {
                val (len, ind, kar) = matchedVowel
                val token = input.substring(i, i + len)
                if (afterConsonant) {
                    if (token == "o" && i == input.length - 1) {
                        sb.append("")
                    } else if (token == "a" && i == 0) {
                        sb.append(ind)
                    } else {
                        sb.append(kar)
                    }
                } else {
                    if (token == "a" && i == 0 && input.length >= 2) {
                        sb.append("আ")
                    } else {
                        sb.append(ind)
                    }
                }
                afterConsonant = false
                i += len
                continue
            }

            val matchedConsonant = matchConsonant(input, i)
            if (matchedConsonant != null) {
                val (len, bn) = matchedConsonant
                sb.append(bn)
                afterConsonant = bn != "ং"
                i += len
                continue
            }

            sb.append(ch)
            afterConsonant = false
            i++
        }

        return sb.toString()
    }

    private fun matchVowel(text: String, index: Int): Triple<Int, String, String>? {
        for ((lat, ind, kar) in VOWELS) {
            if (text.startsWith(lat, index)) {
                return Triple(lat.length, ind, kar)
            }
        }
        val lower = text.lowercase()
        for ((lat, ind, kar) in VOWELS) {
            if (lat == lat.lowercase() && lower.startsWith(lat, index)) {
                return Triple(lat.length, ind, kar)
            }
        }
        return null
    }

    private fun matchConsonant(text: String, index: Int): Pair<Int, String>? {
        for ((lat, bn) in CONSONANTS) {
            if (text.startsWith(lat, index)) {
                return lat.length to bn
            }
        }
        val lower = text.lowercase()
        for ((lat, bn) in CONSONANTS) {
            if (lat == lat.lowercase() && lower.startsWith(lat, index)) {
                return lat.length to bn
            }
        }
        return null
    }
}
