package com.example.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

val LocalLanguageCode = compositionLocalOf { "en" }

@Composable
fun tr(en: String, hi: String): String {
    return if (LocalLanguageCode.current == "hi") hi else en
}

fun trStatic(lang: String, en: String, hi: String): String {
    return if (lang == "hi") hi else en
}
