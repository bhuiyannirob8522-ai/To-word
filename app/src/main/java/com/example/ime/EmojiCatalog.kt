package com.example.ime

/**
 * Curated iOS-style categorized emoji picker catalog.
 * Renders using crisp native color emoji glyphs inside an iPhone-inspired tabbed grid drawer.
 */
object EmojiCatalog {

    enum class Category(val label: String, val iconRes: Int) {
        RECENT("Recent", com.example.R.drawable.ic_kb_clock),
        SMILEYS("Smileys", com.example.R.drawable.ic_kb_emoji),
        HEARTS("Hearts", com.example.R.drawable.ic_kb_heart),
        VIBES("Vibes", com.example.R.drawable.ic_kb_star),
        FOOD("Food", com.example.R.drawable.ic_kb_food),
        SYMBOLS("Symbols", com.example.R.drawable.ic_kb_shapes)
    }

    val defaultRecent = listOf(
        "😂", "❤️", "🔥", "😭", "😍", "🥺", "🙏", "✨",
        "💀", "😊", "👍", "💯", "😎", "🥰", "🤣", "🇧🇩"
    )

    val byCategory: Map<Category, List<String>> = mapOf(
        Category.SMILEYS to listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂",
            "🙂", "🙃", "😉", "😊", "😇", "🥰", "😍", "🤩",
            "😘", "😗", "😚", "😋", "😛", "😜", "🤪", "😝",
            "🤑", "🤗", "🤭", "🤫", "🤔", "🤐", "🤨", "😐",
            "😑", "😶", "😏", "😒", "🙄", "😬", "😌", "😔",
            "😪", "😴", "😷", "🤒", "🥵", "🥶", "😵", "🤯",
            "🤠", "🥳", "😎", "🤓", "😕", "😟", "😮", "😳",
            "🥺", "😢", "😭", "😱", "😖", "😣", "😫", "😩",
            "😤", "😡", "😠", "🤬", "😈", "💀", "☠️", "🤡"
        ),
        Category.HEARTS to listOf(
            "❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜",
            "🤎", "🖤", "🤍", "💔", "❤️‍🔥", "💕", "💞", "💓",
            "💗", "💖", "💘", "💝", "💟", "🫶", "🤝", "👏",
            "🙌", "🙏", "👍", "👎", "👊", "✊", "✌️", "🤞",
            "🫰", "🤟", "🤘", "👌", "🤌", "🤏", "👋", "🤚",
            "🖐️", "✋", "💪", "🫵", "👀", "👁️", "💋", "🫂"
        ),
        Category.VIBES to listOf(
            "🔥", "✨", "⚡", "💥", "💫", "🌟", "⭐", "🌙",
            "☀️", "🌈", "🎉", "🎊", "🎈", "🎁", "🎂", "🏆",
            "🥇", "🎯", "🎮", "🎧", "🎵", "🎶", "🎤", "📸",
            "📱", "💻", "👑", "💎", "🌹", "🌸", "🌺", "🌻",
            "🦋", "🐱", "🐶", "🐼", "🦁", "🚀", "✈️", "🚗",
            "🏍️", "⚽", "🏏", "🎬", "🛍️", "💸", "🤑", "🧿"
        ),
        Category.FOOD to listOf(
            "☕", "🍵", "🧋", "🥤", "🧃", "🥛", "💧", "🍦",
            "🍨", "🍧", "🍩", "🍪", "🎂", "🍰", "🧁", "🍫",
            "🍬", "🍭", "🍕", "🍔", "🍟", "🌭", "🥪", "🌮",
            "🍜", "🍝", "🍛", "🍚", "🍱", "🥟", "🍗", "🥩",
            "🥗", "🍳", "🥚", "🍞", "🥐", "🥞", "🍉", "🍓",
            "🥭", "🍌", "🍎", "🍇", "🍋", "🍑", "🍒", "🥥"
        ),
        Category.SYMBOLS to listOf(
            "💯", "✅", "❌", "⭕", "❗", "❓", "‼️", "⁉️",
            "💬", "💭", "🗯️", "📢", "🔔", "🔕", "📌", "📍",
            "🔗", "🔒", "🔓", "🔑", "⏳", "⏰", "📅", "💡",
            "🟢", "🔵", "🟡", "🔴", "🟣", "⚫", "⚪", "➡️",
            "⬅️", "⬆️", "⬇️", "↗️", "🔄", "➕", "➖", "♾️",
            "🇧🇩", "🇮🇳", "🇵🇰", "🇺🇸", "🇬🇧", "🇨🇦", "🇸🇦", "🇯🇵"
        )
    )
}
