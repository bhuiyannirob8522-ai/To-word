package com.vibekey.desktop.engine

/**
 * Deterministic Ridmik / Avro-inspired Romanized Banglish -> Bengali script transliterator.
 * Runs 100% offline with zero latency and returns ranked candidate suggestions
 * plus active-token helpers for hardware keyboard typing on Windows PC.
 */
object BanglaPhoneticEngine {

    private val COMMON_WORDS = mapOf(
        "ami" to "আমি",
        "amake" to "আমাকে",
        "amar" to "আমার",
        "amra" to "আমরা",
        "amader" to "আমাদের",
        "tumi" to "তুমি",
        "tomake" to "তোমাকে",
        "tomar" to "তোমার",
        "tomra" to "তোমরা",
        "tomader" to "তোমাদের",
        "apni" to "আপনি",
        "apnar" to "আপনার",
        "apnake" to "আপনাকে",
        "tui" to "তুই",
        "tor" to "তোর",
        "toke" to "তোকে",
        "se" to "সে",
        "she" to "সে",
        "tar" to "তার",
        "take" to "তাকে",
        "tara" to "তারা",
        "tader" to "তাদের",
        "ora" to "ওরা",
        "oder" to "ওদের",
        "kemon" to "কেমন",
        "acho" to "আছো",
        "achen" to "আছেন",
        "achis" to "আছিস",
        "achi" to "আছি",
        "asi" to "আছি",
        "ase" to "আছে",
        "ache" to "আছে",
        "nei" to "নেই",
        "nai" to "নাই",
        "valo" to "ভালো",
        "bhalo" to "ভালো",
        "valobashi" to "ভালোবাসি",
        "bhalobashi" to "ভালোবাসি",
        "bhalobasha" to "ভালোবাসা",
        "valobasha" to "ভালোবাসা",
        "bangla" to "বাংলা",
        "bangladesh" to "বাংলাদেশ",
        "dhaka" to "ঢাকা",
        "bondhu" to "বন্ধু",
        "bhai" to "ভাই",
        "vai" to "ভাই",
        "vaia" to "ভাইয়া",
        "bhaiya" to "ভাইয়া",
        "apu" to "আপু",
        "dost" to "দোস্ত",
        "ki" to "কি",
        "kee" to "কী",
        "kobe" to "কবে",
        "kothay" to "কোথায়",
        "kotha" to "কথা",
        "koto" to "কত",
        "keno" to "কেন",
        "kivabe" to "কিভাবে",
        "kar" to "কার",
        "ekhon" to "এখন",
        "ekhono" to "এখনো",
        "aj" to "আজ",
        "ajke" to "আজকে",
        "kal" to "কাল",
        "kalke" to "কালকে",
        "porshu" to "পরশু",
        "kore" to "করে",
        "koro" to "করো",
        "koren" to "করেন",
        "korbo" to "করব",
        "korbi" to "করবি",
        "korchi" to "করছি",
        "kortesi" to "করতেছি",
        "korish" to "করিস",
        "korte" to "করতে",
        "hobe" to "হবে",
        "hoy" to "হয়",
        "hoyeche" to "হয়েছে",
        "hoise" to "হয়েছে",
        "hoye" to "হয়ে",
        "hoyni" to "হয়নি",
        "parbo" to "পারব",
        "pari" to "পারি",
        "paro" to "পারো",
        "pare" to "পারে",
        "lagbe" to "লাগবে",
        "lagse" to "লাগছে",
        "lagche" to "লাগছে",
        "chai" to "চাই",
        "chao" to "চাও",
        "dao" to "দাও",
        "diyo" to "দিও",
        "jao" to "যাও",
        "jabo" to "যাব",
        "jacchi" to "যাচ্ছি",
        "jaitesi" to "যাইতেছি",
        "asho" to "আসো",
        "esho" to "এসো",
        "ashbo" to "আসব",
        "aschi" to "আসছি",
        "khobor" to "খবর",
        "shundor" to "সুন্দর",
        "sundor" to "সুন্দর",
        "onek" to "অনেক",
        "beshi" to "বেশি",
        "kom" to "কম",
        "kintu" to "কিন্তু",
        "na" to "না",
        "nh" to "না",
        "ha" to "হ্যাঁ",
        "haa" to "হ্যাঁ",
        "han" to "হ্যাঁ",
        "ji" to "জি",
        "shob" to "সব",
        "sob" to "সব",
        "shobai" to "সবাই",
        "sobai" to "সবাই",
        "kichu" to "কিছু",
        "kisu" to "কিছু",
        "mon" to "মন",
        "pran" to "প্রাণ",
        "gan" to "গান",
        "chobi" to "ছবি",
        "desh" to "দেশ",
        "manush" to "মানুষ",
        "ghor" to "ঘর",
        "bari" to "বাড়ি",
        "basha" to "বাসা",
        "kaj" to "কাজ",
        "kaaj" to "কাজ",
        "taka" to "টাকা",
        "somoy" to "সময়",
        "shomoy" to "সময়",
        "din" to "দিন",
        "rat" to "রাত",
        "raat" to "রাত",
        "sokal" to "সকাল",
        "shokal" to "সকাল",
        "dupur" to "দুপুর",
        "bikal" to "বিকাল",
        "sondha" to "সন্ধ্যা",
        "khabar" to "খাবার",
        "khabo" to "খাব",
        "khaise" to "খাইছে",
        "kheyecho" to "খেয়েছো",
        "pani" to "পানি",
        "cha" to "চা",
        "bhat" to "ভাত",
        "ghum" to "ঘুম",
        "ghumabo" to "ঘুমাব",
        "dekha" to "দেখা",
        "dekhi" to "দেখি",
        "dekho" to "দেখো",
        "shona" to "শোনা",
        "khela" to "খেলা",
        "kosto" to "কষ্ট",
        "khushi" to "খুশি",
        "rag" to "রাগ",
        "bhoy" to "ভয়",
        "voy" to "ভয়",
        "asha" to "আশা",
        "shotti" to "সত্যি",
        "sotti" to "সত্যি",
        "dorkar" to "দরকার",
        "dhonnobad" to "ধন্যবাদ",
        "shuru" to "শুরু",
        "shesh" to "শেষ",
        "sesh" to "শেষ",
        "notun" to "নতুন",
        "purano" to "পুরানো",
        "boro" to "বড়",
        "choto" to "ছোট",
        "thik" to "ঠিক",
        "bhul" to "ভুল",
        "vul" to "ভুল",
        "eta" to "এটা",
        "ota" to "ওটা",
        "sheta" to "সেটা",
        "ekhane" to "এখানে",
        "okhane" to "ওখানে",
        "shekhane" to "সেখানে",
        "ei" to "এই",
        "oi" to "ওই",
        "sei" to "সেই",
        "ar" to "আর",
        "aar" to "আর",
        "ba" to "বা",
        "to" to "তো",
        "tai" to "তাই",
        "jodi" to "যদি",
        "tahole" to "তাহলে",
        "jokhon" to "যখন",
        "tokhon" to "তখন",
        "porikkha" to "পরীক্ষা",
        "bondho" to "বন্ধ",
        "khola" to "খোলা",
        "bolo" to "বলো",
        "bolen" to "বলেন",
        "bolbo" to "বলব",
        "bolchi" to "বলছি",
        "bolsi" to "বলছি",
        "shuno" to "শোনো",
        "darao" to "দাঁড়াও",
        "bosho" to "বসো",
        "boso" to "বসো",
        "cholo" to "চলো",
        "colo" to "চলো",
        "ek" to "এক",
        "dui" to "দুই",
        "tin" to "তিন",
        "char" to "চার",
        "pach" to "পাঁচ",
        "panch" to "পাঁচ",
        "salam" to "সালাম",
        "assalamu" to "আসসালামু",
        "alaikum" to "আলাইকুম",
        "inshallah" to "ইনশাআল্লাহ",
        "alhamdulillah" to "আলহামদুলিল্লাহ",
        "mashallah" to "মাশাআল্লাহ",
        "allah" to "আল্লাহ",
        "hafez" to "হাফেজ",
        "ma" to "মা",
        "baba" to "বাবা",
        "bon" to "বোন",
        "ammu" to "আম্মু",
        "abbu" to "আব্বু",
        "chacha" to "চাচা",
        "mama" to "মামা",
        "khala" to "খালা"
    )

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

    data class ActiveToken(
        val word: String,
        val start: Int,
        val end: Int
    )

    private fun isTokenChar(ch: Char): Boolean =
        (ch in 'a'..'z') || (ch in 'A'..'Z') || (ch in '0'..'9') || ch == ':' || ch == '^' || ch == '`'

    /**
     * Extracts the Romanized token directly under/before the cursor for live Avro conversion.
     */
    fun extractActiveToken(text: String, cursor: Int): ActiveToken? {
        if (text.isEmpty()) return null
        val safeCursor = cursor.coerceIn(0, text.length)
        var start = safeCursor
        while (start > 0 && isTokenChar(text[start - 1])) {
            start--
        }
        var end = safeCursor
        while (end < text.length && isTokenChar(text[end])) {
            end++
        }
        if (start >= end) return null
        val word = text.substring(start, end)
        if (!word.any { it.isLetterOrDigit() }) return null
        return ActiveToken(word = word, start = start, end = end)
    }

    /**
     * Replaces a token slice with the chosen candidate and returns the updated (text, newCursor).
     */
    fun replaceToken(
        text: String,
        start: Int,
        end: Int,
        replacement: String,
        appendSpace: Boolean = false
    ): Pair<String, Int> {
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(safeStart, text.length)
        val suffix = if (appendSpace && (safeEnd >= text.length || !text[safeEnd].isWhitespace())) " " else ""
        val inserted = replacement + suffix
        val updated = text.substring(0, safeStart) + inserted + text.substring(safeEnd)
        return updated to (safeStart + inserted.length)
    }

    fun suggestions(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lower = trimmed.lowercase()
        val list = mutableListOf<String>()
        COMMON_WORDS[lower]?.let { list.add(it) }
        val phonetic = transliterate(trimmed)
        if (phonetic.isNotBlank() && phonetic !in list) list.add(phonetic)
        if (lower.endsWith("o") && list.none { it.endsWith("ো") }) {
            val withOkar = phonetic.trimEnd() + "ো"
            if (withOkar.length <= 24) list.add(withOkar)
        }
        if (trimmed !in list) list.add(trimmed)
        return list.take(3)
    }

    fun transliterate(input: String): String {
        if (input.isEmpty()) return ""
        COMMON_WORDS[input.lowercase()]?.let { return it }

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
