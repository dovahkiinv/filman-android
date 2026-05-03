package com.filman.player.core.i18n

sealed interface UiText {
    data class Key(
        val key: String,
        val args: List<Any> = emptyList()
    ) : UiText

    data class Raw(
        val value: String
    ) : UiText

    companion object {
        fun key(key: String, vararg args: Any): UiText = Key(
            key = key,
            args = args.toList()
        )

        fun raw(value: String): UiText = Raw(value)
    }
}

fun UiText.resolve(strings: FilmanStrings): String = when (this) {
    is UiText.Key -> strings.get(key, *args.toTypedArray())
    is UiText.Raw -> value
}
