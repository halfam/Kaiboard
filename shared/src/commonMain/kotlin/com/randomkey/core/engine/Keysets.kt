package com.randomkey.core.engine

object Keysets {
    val LETTERS: List<String> = listOf(
        "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
        "a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ",
        "z", "x", "c", "v", "b", "n", "m"
    )

    val DIGITS: List<String> = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0"
    )

    val PRIMARY_SYMBOLS: List<String> = listOf(
        "-", "/", ":", ";", "(", ")", "$", "&", "@", "\"",
        ".", ",", "?", "!", "'", "_", "+"
    )

    val EXTRA_SYMBOLS: List<String> = listOf(
        "[", "]", "{", "}", "#", "%", "^", "*", "=", "~",
        "\\", "|", "<", ">", "€", "£", "¥", "°", "¿", "¡",
        "§", "±", "×", "÷", "•", "`", "¬"
    )

    val EMOJIS: List<String> = listOf(
        "😀", "😂", "😍", "🤔", "😎", "😭", "😡", "👍",
        "👎", "❤️", "🔥", "✨", "🎉", "🙏", "👏", "💯",
        "🚀", "👀", "🤝", "💀", "✅", "⚡"
    )

    val SECONDARY_CHARS: Map<String, List<String>> = mapOf(
        "a" to listOf("á", "à", "ä", "â", "ã", "å", "æ"),
        "e" to listOf("é", "è", "ë", "ê", "€"),
        "i" to listOf("í", "ì", "ï", "î"),
        "o" to listOf("ó", "ò", "ö", "ô", "õ", "ø", "œ"),
        "u" to listOf("ú", "ù", "ü", "û"),
        "n" to listOf("ñ"),
        "c" to listOf("ç"),
        "s" to listOf("ß"),
        "y" to listOf("ý", "ÿ"),
        "?" to listOf("¿"),
        "!" to listOf("¡"),
        "-" to listOf("–", "—", "_"),
        "." to listOf("…", "·"),
        "\"" to listOf("«", "»", "“", "”"),
        "$" to listOf("€", "£", "¥")
    )
}
