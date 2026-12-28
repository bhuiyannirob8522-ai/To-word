package com.example.ime

data class BanglaKeySpec(
    val primary: String,
    val shift: String,
    val hint: String? = null,
    val alts: List<String> = emptyList()
)

/**
 * Exact Ridmik Probhat Bangla layout (12 / 9 / 9 keys):
 * Row 1: দ ূ ী র ট এ ু ি ও প ে ো
 * Row 2: া স ড ত গ হ জ ক ল
 * Row 3: য় শ চ আ ব ন ম ৃ ্
 * with shifted layers shown cleanly in the top-right corner + long-press juktoborno alternates.
 */
object ProbhatKeymap {

    val row1: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("দ", "ধ", "ধ", listOf("ধ", "১", "দ্ধ", "দ্ব", "দ্র")),
        BanglaKeySpec("ূ", "ঊ", "ঊ", listOf("ঊ", "২")),
        BanglaKeySpec("ী", "ঈ", "ঈ", listOf("ঈ", "৩")),
        BanglaKeySpec("র", "ড়", "ড়", listOf("ড়", "ঢ়", "৪", "্র", "র্")),
        BanglaKeySpec("ট", "ঠ", "ঠ", listOf("ঠ", "৫", "ট্ট", "ট্র")),
        BanglaKeySpec("এ", "ঐ", "ঐ", listOf("ঐ", "৬")),
        BanglaKeySpec("ু", "উ", "উ", listOf("উ", "৭")),
        BanglaKeySpec("ি", "ই", "ই", listOf("ই", "৮")),
        BanglaKeySpec("ও", "ঔ", "ঔ", listOf("ঔ", "৯")),
        BanglaKeySpec("প", "ফ", "ফ", listOf("ফ", "০", "প্ত", "প্র")),
        BanglaKeySpec("ে", "ৈ", "ৈ", listOf("ৈ")),
        BanglaKeySpec("ো", "ৌ", "ৌ", listOf("ৌ"))
    )

    val row2: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("া", "অ", "অ", listOf("অ", "আ")),
        BanglaKeySpec("স", "ষ", "ষ", listOf("ষ", "শ", "শ্র", "স্ত", "স্ক")),
        BanglaKeySpec("ড", "ঢ", "ঢ", listOf("ঢ", "ড়", "ঢ়", "ড্ড")),
        BanglaKeySpec("ত", "থ", "থ", listOf("থ", "ৎ", "ত্র", "ত্ত", "ত্ব")),
        BanglaKeySpec("গ", "ঘ", "ঘ", listOf("ঘ", "জ্ঞ", "গ্র", "গ্ধ")),
        BanglaKeySpec("হ", "ঃ", "ঃ", listOf("ঃ", "ঁ", "ং", "হ্ন")),
        BanglaKeySpec("জ", "ঝ", "ঝ", listOf("ঝ", "জ্ঞ", "জ্জ", "ঞ্জ")),
        BanglaKeySpec("ক", "খ", "খ", listOf("খ", "ক্ষ", "ক্ত", "ক্র", "ক্ল")),
        BanglaKeySpec("ল", "ং", "ং", listOf("ং", "্ল", "ল্ল", "ল্প"))
    )

    val row3: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("য়", "য", "য", listOf("য", "্য", "য়")),
        BanglaKeySpec("শ", "ঢ়", "ঢ়", listOf("ঢ়", "ষ", "শ্র", "শ্ল", "শ্চ")),
        BanglaKeySpec("চ", "ছ", "ছ", listOf("ছ", "চ্চ", "চ্ছ", "ঞ্চ")),
        BanglaKeySpec("আ", "ঋ", "ঋ", listOf("ঋ", "অ")),
        BanglaKeySpec("ব", "ভ", "ভ", listOf("ভ", "্ব", "ব্ব", "ব্র", "ব্দ")),
        BanglaKeySpec("ন", "ণ", "ণ", listOf("ণ", "ঞ", "ন্ত", "ন্দ", "ন্ন")),
        BanglaKeySpec("ম", "ঙ", "ঙ", listOf("ঙ", "ম্প", "ম্ব", "ম্ম")),
        BanglaKeySpec("ৃ", "ঁ", "ঁ", listOf("ঁ", "ঋ")),
        BanglaKeySpec("্", "ঁ", "ঁ", listOf("ঁ", "ৎ", "ক্ষ", "জ্ঞ", "্র", "্য"))
    )

    val commaAlts: List<String> = listOf(",", ";", ":", "'", "\"", "-", "—", "(", ")")
    val periodAlts: List<String> = listOf(".", ",", "?", "!", ":", ";", "৳", "-", "'")
    val banglaPeriodAlts: List<String> = listOf("।", "?", "!", ",", "৳", "ঃ", "ং", "ঁ", "—")
    val banglaPunctuationKeyLabel = "।"

    /**
     * Quick juktoborno / vowel bar shortcuts shown alongside idle Probhat suggestions.
     */
    val quickBanglaStrip: List<String> = listOf("া", "ি", "ী", "ু", "ে", "ো", "্", "ং", "ঁ", "ৎ", "ক্ষ", "জ্ঞ", "।")
}
