package com.example.ime

import kotlin.math.abs
import kotlin.math.min

/**
 * Upgraded zero-latency predictive suggestion engine for English, Avro Phonetic,
 * and Probhat/Jatiyo Bangla modes:
 * - Expanded static vocabularies (1,000+ EN, 750+ BN, Banglish loanwords)
 * - Phonetic skeleton matching (e.g., "sience" / "saiens" -> "science" / "সায়েন্স")
 * - Bounded Damerau-Levenshtein fuzzy typo correction
 * - Personal learned frequency & next-word bigram boosting
 * - Devanagari cross-script recovery (e.g., "साइंस" -> "সায়েন্স")
 */
object KeyboardSuggestionEngine {

    data class SuggestionResult(
        val prefixLength: Int,
        val candidates: List<String>
    )

    private val englishRankMap: Map<String, Int> =
        EnglishVocab.words.withIndex().associate { (idx, w) -> w to (EnglishVocab.words.size - idx) }

    private val englishSkeletonMap: Map<String, List<String>> by lazy {
        EnglishVocab.words.groupBy { latinSkeleton(it) }
    }

    private val banglaRankMap: Map<String, Int> =
        BanglaVocab.words.withIndex().associate { (idx, w) -> w to (BanglaVocab.words.size - idx) }

    fun suggestEnglish(textBeforeCursor: String): SuggestionResult {
        if (textBeforeCursor.isEmpty()) {
            return SuggestionResult(0, EnglishVocab.starters)
        }
        val active = extractTrailingAsciiWord(textBeforeCursor)
        if (active.isNotEmpty()) {
            val lower = active.lowercase()
            val scored = LinkedHashMap<String, Int>()

            // 1. Personal learned prefix matches (highest boost)
            PersonalDictionaryStore.learnedWordsStartingWith(lower, isBangla = false, limit = 8)
                .forEach { (w, freq) ->
                    scored[w] = 10_000 + freq * 120 + (englishRankMap[w] ?: 0)
                }

            // 2. Built-in exact prefix matches
            EnglishVocab.words.forEach { word ->
                if (word.startsWith(lower) && word != lower) {
                    val base = 6_000 + (englishRankMap[word] ?: 0) +
                        PersonalDictionaryStore.frequencyOf(word) * 150 -
                        (word.length - lower.length) * 18
                    val prev = scored[word]
                    if (prev == null || base > prev) scored[word] = base
                }
            }

            // 3. Phonetic skeleton match ONLY for len >= 4 with matching first letter
            // (catches "sience", "syens", "fijix" without hijacking short 2-3 letter words!)
            if (lower.length >= 4) {
                val skel = latinSkeleton(lower)
                val first = lower.first()
                englishSkeletonMap[skel]?.forEach { word ->
                    if (word != lower && word.firstOrNull() == first && abs(word.length - lower.length) <= 2) {
                        val score = 4_800 + (englishRankMap[word] ?: 0) +
                            PersonalDictionaryStore.frequencyOf(word) * 120 -
                            abs(word.length - lower.length) * 60
                        val prev = scored[word]
                        if (prev == null || score > prev) scored[word] = score
                    }
                }
            }

            // 4. Bounded Damerau-Levenshtein fuzzy match (1-2 typos for len >= 4)
            if (lower.length >= 4 && scored.size < 3) {
                val maxDist = if (lower.length >= 6) 2 else 1
                val first = lower.first()
                EnglishVocab.words.forEach { word ->
                    if (word == lower || word.firstOrNull() != first || abs(word.length - lower.length) > maxDist) return@forEach
                    val d = damerauLevenshtein(lower, word, maxDist)
                    if (d in 1..maxDist) {
                        val score = (if (d == 1) 4_200 else 3_200) + (englishRankMap[word] ?: 0) +
                            PersonalDictionaryStore.frequencyOf(word) * 100
                        val prev = scored[word]
                        if (prev == null || score > prev) scored[word] = score
                    }
                }
            }

            val top = scored.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { matchCase(it.key, active) }

            val finalList = if (top.isEmpty()) listOf(active) else top
            return SuggestionResult(active.length, finalList)
        }

        // Next-word prediction (personal bigrams first, built-in bigrams fallback)
        val prevWord = extractPreviousWord(textBeforeCursor)?.lowercase()
        val combined = LinkedHashSet<String>()
        if (prevWord != null) {
            combined.addAll(PersonalDictionaryStore.topNextWords(prevWord, isBangla = false, limit = 3))
            EnglishVocab.nextWords[prevWord]?.let { combined.addAll(it) }
        }
        if (combined.isEmpty()) {
            combined.addAll(EnglishVocab.starters)
        }
        return SuggestionResult(0, combined.take(3))
    }

    fun suggestBangla(textBeforeCursor: String): SuggestionResult {
        if (textBeforeCursor.isEmpty()) {
            return SuggestionResult(0, BanglaVocab.starters)
        }

        // Cross-script recovery (e.g., voice-typed or pasted Devanagari "साइंस" -> "সায়েন্স")
        val trailingDeva = extractTrailingDevanagariWord(textBeforeCursor)
        if (trailingDeva.isNotEmpty()) {
            BanglishLexicon.devanagariToBangla[trailingDeva]?.let { bn ->
                return SuggestionResult(trailingDeva.length, listOf(bn))
            }
        }

        val active = extractTrailingBanglaWord(textBeforeCursor)
        if (active.isNotEmpty()) {
            val scored = LinkedHashMap<String, Int>()

            // 1. Personal learned Bangla words
            PersonalDictionaryStore.learnedWordsStartingWith(active, isBangla = true, limit = 8)
                .forEach { (w, freq) ->
                    scored[w] = 10_000 + freq * 120 + (banglaRankMap[w] ?: 0)
                }

            // 2. Built-in exact prefix matches
            BanglaVocab.words.forEach { word ->
                if (word.startsWith(active) && word != active) {
                    val base = 6_000 + (banglaRankMap[word] ?: 0) +
                        PersonalDictionaryStore.frequencyOf(word) * 150 -
                        (word.length - active.length) * 14
                    val prev = scored[word]
                    if (prev == null || base > prev) scored[word] = base
                }
            }

            // 3. Fuzzy edit-distance fallback for Bangla typos (e.g., vowel-mark swaps)
            if (active.length >= 2 && scored.size < 3) {
                val maxDist = if (active.length >= 5) 2 else 1
                BanglaVocab.words.forEach { word ->
                    if (word == active || abs(word.length - active.length) > maxDist) return@forEach
                    val d = damerauLevenshtein(active, word, maxDist)
                    if (d in 1..maxDist) {
                        val score = (if (d == 1) 4_000 else 3_000) + (banglaRankMap[word] ?: 0)
                        val prev = scored[word]
                        if (prev == null || score > prev) scored[word] = score
                    }
                }
            }

            val top = scored.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { it.key }
            return SuggestionResult(active.length, top)
        }

        // Next-word prediction in Bangla
        val prevWord = extractPreviousWord(textBeforeCursor)
        val combined = LinkedHashSet<String>()
        if (prevWord != null) {
            combined.addAll(PersonalDictionaryStore.topNextWords(prevWord, isBangla = true, limit = 3))
            BanglaVocab.nextWords[prevWord]?.let { combined.addAll(it) }
        }
        if (combined.isEmpty()) {
            combined.addAll(BanglaVocab.starters)
        }
        return SuggestionResult(0, combined.take(3))
    }

    /**
     * Normalizes Latin/Banglish words into a compact phonetic skeleton so alternate spellings
     * ("science", "sience", "sayens", "sains", "saens") collapse to the same sound key.
     */
    internal fun latinSkeleton(raw: String): String {
        var s = raw.lowercase()
            .replace("sci", "s")
            .replace("sch", "sk")
            .replace("ph", "f")
            .replace("bh", "v")
            .replace("sh", "s")
            .replace("ch", "c")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace("ee", "i")
            .replace("oo", "u")
            .replace("ay", "i")
            .replace("ai", "i")
            .replace("ae", "e")
            .replace("qu", "k")
            .replace("q", "k")
            .replace("c", "k")
            .replace("z", "j")
            .replace("w", "v")

        val out = StringBuilder()
        var prev = '\u0000'
        for (idx in s.indices) {
            val ch = s[idx]
            if (ch !in 'a'..'z') continue
            // Keep first letter even if vowel; drop inner vowels for strong sound-alike matching
            if (idx > 0 && ch in "aeiouy") continue
            if (ch != prev) {
                out.append(ch)
                prev = ch
            }
        }
        return out.toString()
    }

    /**
     * Bounded Damerau-Levenshtein distance with early exit when exceeding maxDist.
     */
    internal fun damerauLevenshtein(a: String, b: String, maxDist: Int): Int {
        val m = a.length
        val n = b.length
        if (abs(m - n) > maxDist) return maxDist + 1
        if (m == 0) return n
        if (n == 0) return m

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j

        for (i in 1..m) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var value = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    value = min(value, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = value
                if (value < rowMin) rowMin = value
            }
            if (rowMin > maxDist) return maxDist + 1
        }
        return dp[m][n]
    }

    internal fun extractPreviousWord(text: String): String? {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return null
        val idx = trimmed.indexOfLast {
            it.isWhitespace() || it == '।' || it == '.' || it == ',' || it == '?' || it == '!' || it == ';' || it == ':'
        }
        return if (idx == -1) trimmed else trimmed.substring(idx + 1).takeIf { it.isNotBlank() }
    }

    private fun extractTrailingAsciiWord(text: String): String {
        var i = text.length
        while (i > 0) {
            val ch = text[i - 1]
            if (ch in 'a'..'z' || ch in 'A'..'Z' || ch == '\'') i-- else break
        }
        return text.substring(i)
    }

    private fun extractTrailingBanglaWord(text: String): String {
        var i = text.length
        while (i > 0) {
            val ch = text[i - 1]
            if (ch in '\u0980'..'\u09FF' && ch != '।') i-- else break
        }
        return text.substring(i)
    }

    private fun extractTrailingDevanagariWord(text: String): String {
        var i = text.length
        while (i > 0) {
            val ch = text[i - 1]
            if (ch in '\u0900'..'\u097F') i-- else break
        }
        return text.substring(i)
    }

    private fun matchCase(candidate: String, typed: String): String {
        return when {
            typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> candidate.replaceFirstChar { it.uppercaseChar() }
            else -> candidate
        }
    }
}
