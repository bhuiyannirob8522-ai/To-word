package com.example.ime

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-latency on-device personal word frequency & next-word bigram learner.
 * Stored in memory for instant keypress lookup and flushed asynchronously via SharedPreferences.apply().
 * Never records passwords or fields flagged with IME_FLAG_NO_PERSONALIZED_LEARNING.
 */
object PersonalDictionaryStore {

    private const val PREFS_NAME = "transkey_ime_prefs"
    private const val KEY_WORDS = "learned_words_v1"
    private const val KEY_BIGRAMS = "learned_bigrams_v1"
    private const val ENTRY_SEP = '\u001E'
    private const val PAIR_SEP = '\u001F'
    private const val MAX_WORDS = 600
    private const val MAX_BIGRAMS = 400

    private val wordFreq = ConcurrentHashMap<String, Int>()
    private val bigrams = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()

    private val _learnedWordCount = MutableStateFlow(0)
    val learnedWordCount: StateFlow<Int> = _learnedWordCount.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp

            wordFreq.clear()
            sp.getString(KEY_WORDS, null)
                ?.split(ENTRY_SEP)
                ?.forEach { raw ->
                    if (raw.isNotEmpty()) {
                        val parts = raw.split(PAIR_SEP)
                        if (parts.size == 2) {
                            val w = parts[0]
                            val c = parts[1].toIntOrNull() ?: 0
                            if (w.isNotBlank() && c > 0) wordFreq[w] = c
                        }
                    }
                }

            bigrams.clear()
            sp.getString(KEY_BIGRAMS, null)
                ?.split(ENTRY_SEP)
                ?.forEach { raw ->
                    if (raw.isNotEmpty()) {
                        val parts = raw.split(PAIR_SEP)
                        if (parts.size == 3) {
                            val prev = parts[0]
                            val next = parts[1]
                            val c = parts[2].toIntOrNull() ?: 0
                            if (prev.isNotBlank() && next.isNotBlank() && c > 0) {
                                bigrams.getOrPut(prev) { ConcurrentHashMap() }[next] = c
                            }
                        }
                    }
                }

            _learnedWordCount.value = wordFreq.size
            loaded = true
        }
    }

    fun recordWord(rawWord: String, rawPrevWord: String? = null, allowLearning: Boolean = true) {
        if (!allowLearning) return
        val word = normalize(rawWord)
        if (word.length < 2 || word.length > 32) return
        if (word.all { it.isDigit() }) return

        wordFreq.merge(word, 1) { old, add -> (old + add).coerceAtMost(9999) }

        val prev = rawPrevWord?.let { normalize(it) }?.takeIf { it.length >= 2 && it != word }
        if (prev != null) {
            val inner = bigrams.getOrPut(prev) { ConcurrentHashMap() }
            inner.merge(word, 1) { old, add -> (old + add).coerceAtMost(999) }
        }

        trimIfNeeded()
        _learnedWordCount.value = wordFreq.size
        persistAsync()
    }

    fun frequencyOf(rawWord: String): Int {
        val key = normalize(rawWord)
        return wordFreq[key] ?: 0
    }

    fun learnedWordsStartingWith(prefix: String, isBangla: Boolean, limit: Int = 6): List<Pair<String, Int>> {
        val p = normalize(prefix)
        if (p.isEmpty()) return emptyList()
        return wordFreq.entries
            .asSequence()
            .filter { (w, _) ->
                val scriptMatch = if (isBangla) isBanglaWord(w) else !isBanglaWord(w)
                scriptMatch && w.startsWith(p) && w != p
            }
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
            .toList()
    }

    fun topNextWords(prevWord: String, isBangla: Boolean, limit: Int = 3): List<String> {
        val key = normalize(prevWord)
        val inner = bigrams[key] ?: return emptyList()
        return inner.entries
            .asSequence()
            .filter { (w, _) -> if (isBangla) isBanglaWord(w) else !isBanglaWord(w) }
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
            .toList()
    }

    fun clearAll(context: Context) {
        ensureLoaded(context)
        wordFreq.clear()
        bigrams.clear()
        _learnedWordCount.value = 0
        prefs?.edit()
            ?.remove(KEY_WORDS)
            ?.remove(KEY_BIGRAMS)
            ?.apply()
    }

    private fun normalize(raw: String): String {
        val trimmed = raw.trim().trim { it == '.' || it == ',' || it == '!' || it == '?' || it == '।' || it == '"' || it == '\'' }
        return if (isBanglaWord(trimmed)) trimmed else trimmed.lowercase()
    }

    private fun isBanglaWord(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

    private fun trimIfNeeded() {
        if (wordFreq.size > MAX_WORDS) {
            val dropCount = wordFreq.size - MAX_WORDS
            wordFreq.entries
                .sortedBy { it.value }
                .take(dropCount)
                .forEach { wordFreq.remove(it.key) }
        }
        var totalPairs = bigrams.values.sumOf { it.size }
        if (totalPairs > MAX_BIGRAMS) {
            val flat = mutableListOf<Triple<String, String, Int>>()
            bigrams.forEach { (prev, inner) ->
                inner.forEach { (next, c) -> flat.add(Triple(prev, next, c)) }
            }
            flat.sortBy { it.third }
            var removed = 0
            val toRemove = totalPairs - MAX_BIGRAMS
            for ((prev, next, _) in flat) {
                if (removed >= toRemove) break
                val inner = bigrams[prev] ?: continue
                inner.remove(next)
                if (inner.isEmpty()) bigrams.remove(prev)
                removed++
            }
        }
    }

    private fun persistAsync() {
        val sp = prefs ?: return
        val wordsStr = wordFreq.entries
            .sortedByDescending { it.value }
            .take(MAX_WORDS)
            .joinToString(ENTRY_SEP.toString()) { "${it.key}$PAIR_SEP${it.value}" }

        val flatPairs = mutableListOf<Triple<String, String, Int>>()
        bigrams.forEach { (prev, inner) ->
            inner.forEach { (next, c) -> flatPairs.add(Triple(prev, next, c)) }
        }
        val bigramsStr = flatPairs
            .sortedByDescending { it.third }
            .take(MAX_BIGRAMS)
            .joinToString(ENTRY_SEP.toString()) { "${it.first}$PAIR_SEP${it.second}$PAIR_SEP${it.third}" }

        sp.edit()
            .putString(KEY_WORDS, wordsStr)
            .putString(KEY_BIGRAMS, bigramsStr)
            .apply()
    }
}
