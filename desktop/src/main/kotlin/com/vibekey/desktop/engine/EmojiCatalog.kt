package com.vibekey.desktop.engine

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Curated iOS-style categorized emoji picker catalog shared with VibeKey Android.
 */
object EmojiCatalog {

    enum class Category(val label: String, val icon: ImageVector) {
        RECENT("Recent", Icons.Rounded.Schedule),
        SMILEYS("Smileys", Icons.Rounded.SentimentSatisfied),
        HEARTS("Hearts", Icons.Rounded.Favorite),
        VIBES("Vibes", Icons.Rounded.Star),
        FOOD("Food", Icons.Rounded.LocalCafe),
        SYMBOLS("Symbols", Icons.Rounded.Category)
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
