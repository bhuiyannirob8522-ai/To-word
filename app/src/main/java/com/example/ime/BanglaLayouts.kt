package com.example.ime

/**
 * Bangladesh National (Jatiyo / BDS 1738) standard Bangla keyboard layout (11 / 10 / 9 keys):
 * Row 1: ৌ ৈ া ী ূ ব হ গ দ জ ড
 * Row 2: ো ে ি ু প র ক ত চ ট
 * Row 3: ্ ৃ ং ম ন ল স য ষ
 */
object JatiyoKeymap {

    val row1: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("ৌ", "ঔ", "ঔ", listOf("ঔ", "১")),
        BanglaKeySpec("ৈ", "ঐ", "ঐ", listOf("ঐ", "২")),
        BanglaKeySpec("া", "আ", "আ", listOf("আ", "অ", "৩")),
        BanglaKeySpec("ী", "ঈ", "ঈ", listOf("ঈ", "৪")),
        BanglaKeySpec("ূ", "ঊ", "ঊ", listOf("ঊ", "৫")),
        BanglaKeySpec("ব", "ভ", "ভ", listOf("ভ", "্ব", "ব্ব", "ব্র", "ব্দ", "৬")),
        BanglaKeySpec("হ", "ঙ", "ঙ", listOf("ঙ", "ঃ", "হ্ন", "৭")),
        BanglaKeySpec("গ", "ঘ", "ঘ", listOf("ঘ", "জ্ঞ", "গ্র", "গ্ধ", "৮")),
        BanglaKeySpec("দ", "ধ", "ধ", listOf("ধ", "দ্ধ", "দ্ব", "দ্র", "৯")),
        BanglaKeySpec("জ", "ঝ", "ঝ", listOf("ঝ", "জ্ঞ", "জ্জ", "ঞ্জ", "০")),
        BanglaKeySpec("ড", "ঢ", "ঢ", listOf("ঢ", "ড়", "ঢ়", "ড্ড"))
    )

    val row2: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("ো", "ও", "ও", listOf("ও", "ৌ")),
        BanglaKeySpec("ে", "এ", "এ", listOf("এ", "ৈ")),
        BanglaKeySpec("ি", "ই", "ই", listOf("ই", "ী")),
        BanglaKeySpec("ু", "উ", "উ", listOf("উ", "ূ")),
        BanglaKeySpec("প", "ফ", "ফ", listOf("ফ", "প্ত", "প্র", "প্প")),
        BanglaKeySpec("র", "ড়", "ড়", listOf("ড়", "ঢ়", "্র", "র্")),
        BanglaKeySpec("ক", "খ", "খ", listOf("খ", "ক্ষ", "ক্ত", "ক্র", "ক্ল")),
        BanglaKeySpec("ত", "থ", "থ", listOf("থ", "ৎ", "ত্র", "ত্ত", "ত্ব")),
        BanglaKeySpec("চ", "ছ", "ছ", listOf("ছ", "চ্চ", "চ্ছ", "ঞ্চ")),
        BanglaKeySpec("ট", "ঠ", "ঠ", listOf("ঠ", "ট্ট", "ট্র"))
    )

    val row3: List<BanglaKeySpec> = listOf(
        BanglaKeySpec("্", "অ", "অ", listOf("অ", "ক্ষ", "জ্ঞ", "্র", "্য", "ঃ")),
        BanglaKeySpec("ৃ", "ঋ", "ঋ", listOf("ঋ", "র্")),
        BanglaKeySpec("ং", "ঁ", "ঁ", listOf("ঁ", "ঃ", "ৎ")),
        BanglaKeySpec("ম", "ণ", "ণ", listOf("ণ", "ম্প", "ম্ব", "ম্ম")),
        BanglaKeySpec("ন", "ঞ", "ঞ", listOf("ঞ", "ন্ত", "ন্দ", "ন্ন")),
        BanglaKeySpec("ল", "ৎ", "ৎ", listOf("ৎ", "্ল", "ল্ল", "ল্প")),
        BanglaKeySpec("স", "শ", "শ", listOf("শ", "শ্র", "স্ত", "স্ক")),
        BanglaKeySpec("য", "য়", "য়", listOf("য়", "্য")),
        BanglaKeySpec("ষ", "ঢ়", "ঢ়", listOf("ঢ়", "ষ্ট", "ষ্ঠ", "ষ্ণ"))
    )

    val quickStrip: List<String> = listOf("া", "ি", "ী", "ু", "ে", "ো", "্", "ঃ", "ঁ", "ৎ", "ক্ষ", "জ্ঞ", "।")
}
