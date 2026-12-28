package com.example.ime

import com.example.R

/**
 * Ridmik-style sectioned Emoji Picker catalog:
 * - Dedicated Recent tab (only emojis actually used by the user, persisted locally)
 * - Cleanly separated tabs & named subsections:
 *   Smileys & People | Flowers, Animals & Nature | Food & Drink |
 *   Sports & Activities | Vehicles & Travel | Objects | Symbols & Hearts | Flags
 */
object EmojiCatalog {

    data class EmojiSection(
        val title: String,
        val emojis: List<String>
    )

    enum class Category(val label: String, val iconRes: Int) {
        RECENT("Recent", R.drawable.ic_kb_clock),
        SMILEYS("Smileys", R.drawable.ic_kb_emoji),
        NATURE("Nature", R.drawable.ic_kb_emoji_flower),
        FOOD("Food", R.drawable.ic_kb_food),
        SPORTS("Sports", R.drawable.ic_kb_emoji_sports),
        TRAVEL("Travel", R.drawable.ic_kb_emoji_car),
        OBJECTS("Objects", R.drawable.ic_kb_emoji_bulb),
        SYMBOLS("Symbols", R.drawable.ic_kb_heart),
        FLAGS("Flags", R.drawable.ic_kb_emoji_flag)
    }

    val sectionsByCategory: Map<Category, List<EmojiSection>> = mapOf(
        Category.SMILEYS to listOf(
            EmojiSection(
                "Smileys & Emotion",
                listOf(
                    "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂",
                    "🙂", "🙃", "😉", "😊", "😇", "🥰", "😍", "🤩",
                    "😘", "😗", "😚", "😋", "😛", "😜", "🤪", "😝",
                    "🤑", "🤗", "🤭", "🤫", "🤔", "🤐", "🤨", "😐",
                    "😑", "😶", "😏", "😒", "🙄", "😬", "😌", "😔",
                    "😪", "😴", "😷", "🤒", "🥵", "🥶", "😵", "🤯",
                    "🤠", "🥳", "😎", "🤓", "😕", "😟", "😮", "😳",
                    "🥺", "😢", "😭", "😱", "😖", "😣", "😫", "😩",
                    "😤", "😡", "😠", "🤬", "😈", "💀", "☠️", "🤡"
                )
            ),
            EmojiSection(
                "Hands & Gestures",
                listOf(
                    "👍", "👎", "👏", "🙌", "🫶", "🤝", "🙏", "✌️",
                    "🤞", "🫰", "🤟", "🤘", "👌", "🤌", "🤏", "👈",
                    "👉", "👆", "👇", "☝️", "👋", "🤚", "🖐️", "✋",
                    "👊", "✊", "💪", "🫵", "👀", "💋", "🫂", "🎉"
                )
            )
        ),
        Category.NATURE to listOf(
            EmojiSection(
                "Flowers & Plants",
                listOf(
                    "🌹", "🥀", "🌺", "🌻", "🌼", "🌷", "🌸", "🪷",
                    "💐", "🪻", "🌿", "☘️", "🍀", "🍁", "🍂", "🍃",
                    "🌱", "🪴", "🌲", "🌳", "🌴", "🌵", "🌾", "🍄"
                )
            ),
            EmojiSection(
                "Animals",
                listOf(
                    "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼",
                    "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵", "🐔",
                    "🐧", "🐦", "🦆", "🦅", "🦉", "🐝", "🦋", "🐢",
                    "🐍", "🐟", "🐬", "🐳", "🐘", "🦒", "🐎", "🐐"
                )
            ),
            EmojiSection(
                "Weather & Sky",
                listOf(
                    "☀️", "🌤️", "⛅", "☁️", "🌧️", "⛈️", "🌈", "⚡",
                    "🔥", "💧", "🌊", "❄️", "🌙", "⭐", "🌟", "✨"
                )
            )
        ),
        Category.FOOD to listOf(
            EmojiSection(
                "Meals & Snacks",
                listOf(
                    "🍕", "🍔", "🍟", "🌭", "🥪", "🌮", "🌯", "🥙",
                    "🍜", "🍝", "🍛", "🍚", "🍱", "🥟", "🍗", "🥩",
                    "🥗", "🍳", "🥚", "🍞", "🥐", "🥞", "🧀", "🍿"
                )
            ),
            EmojiSection(
                "Fruits",
                listOf(
                    "🥭", "🍉", "🍌", "🍎", "🍏", "🍊", "🍋", "🍓",
                    "🍇", "🍑", "🍒", "🍍", "🥥", "🥝", "🍐", "🍈"
                )
            ),
            EmojiSection(
                "Drinks & Sweets",
                listOf(
                    "☕", "🍵", "🧋", "🥤", "🧃", "🥛", "🍦", "🍨",
                    "🍧", "🍩", "🍪", "🎂", "🍰", "🧁", "🍫", "🍭"
                )
            )
        ),
        Category.SPORTS to listOf(
            EmojiSection(
                "Sports & Games",
                listOf(
                    "⚽", "🏏", "🏀", "🏈", "⚾", "🎾", "🏐", "🏸",
                    "🏓", "🥊", "🎯", "🎱", "♟️", "🎮", "🕹️", "🎲",
                    "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🎫", "🎪"
                )
            ),
            EmojiSection(
                "Celebration & Music",
                listOf(
                    "🎉", "🎊", "🎈", "🎁", "🎀", "🎆", "🎇", "🎵",
                    "🎶", "🎤", "🎧", "🎸", "🎹", "🥁", "🎬", "🎭"
                )
            )
        ),
        Category.TRAVEL to listOf(
            EmojiSection(
                "Cars & Vehicles",
                listOf(
                    "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑",
                    "🚒", "🚐", "🛻", "🚚", "🚛", "🚜", "🏍️", "🛵",
                    "🚲", "🛴", "🛺", "🚂", "🚆", "🚇", "🚊", "🚤",
                    "⛴️", "🚢", "✈️", "🛫", "🛬", "🚁", "🚀", "🛸"
                )
            ),
            EmojiSection(
                "Places & Landmarks",
                listOf(
                    "🏠", "🏡", "🏢", "🏥", "🏫", "🏦", "🏪", "🕌",
                    "🛕", "⛪", "🏰", "🗼", "🗽", "🏝️", "🏖️", "⛰️",
                    "🌋", "🏜️", "🏕️", "🌆", "🌃", "🌉", "🚦", "⛽"
                )
            )
        ),
        Category.OBJECTS to listOf(
            EmojiSection(
                "Tech & Daily",
                listOf(
                    "📱", "💻", "🖥️", "⌨️", "🖨️", "📷", "📸", "🎥",
                    "⌚", "⏰", "🔋", "💡", "🔦", "🔌", "📺", "📻"
                )
            ),
            EmojiSection(
                "Money, Work & Gifts",
                listOf(
                    "💰", "💸", "💵", "💳", "🪙", "💎", "👑", "💍",
                    "📚", "📖", "📝", "✏️", "📌", "📍", "🔒", "🔓",
                    "🔑", "🛍️", "📦", "📧", "✂️", "🔨", "⚙️", "🧿"
                )
            )
        ),
        Category.SYMBOLS to listOf(
            EmojiSection(
                "Hearts",
                listOf(
                    "❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜",
                    "🤎", "🖤", "🤍", "💔", "❤️‍🔥", "💕", "💞", "💓",
                    "💗", "💖", "💘", "💝", "💟", "💯", "💢", "💫"
                )
            ),
            EmojiSection(
                "Signs & Shapes",
                listOf(
                    "✅", "❌", "⭕", "❗", "❓", "‼️", "⁉️", "⚠️",
                    "🔔", "🔕", "💬", "💭", "🔄", "➕", "➖", "♾️",
                    "➡️", "⬅️", "⬆️", "⬇️", "↗️", "🔴", "🟢", "🔵"
                )
            )
        ),
        Category.FLAGS to listOf(
            EmojiSection(
                "Countries",
                listOf(
                    "🇧🇩", "🇮🇳", "🇵🇰", "🇳🇵", "🇱🇰", "🇧🇹", "🇲🇻", "🇦🇫",
                    "🇸🇦", "🇦🇪", "🇶🇦", "🇰🇼", "🇴🇲", "🇧🇭", "🇲🇾", "🇸🇬",
                    "🇮🇩", "🇹🇭", "🇻🇳", "🇯🇵", "🇰🇷", "🇨🇳", "🇹🇷", "🇮🇷",
                    "🇺🇸", "🇬🇧", "🇨🇦", "🇦🇺", "🇳🇿", "🇩🇪", "🇫🇷", "🇮🇹",
                    "🇪🇸", "🇵🇹", "🇳🇱", "🇧🇪", "🇨🇭", "🇸🇪", "🇳🇴", "🇩🇰",
                    "🇧🇷", "🇦🇷", "🇲🇽", "🇪🇬", "🇿🇦", "🇳🇬", "🇷🇺", "🇺🇦"
                )
            )
        )
    )
}
