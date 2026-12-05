package com.twinndroid.lab

/** A language Lab is (or will be) translated into, shown in its own name. */
class LabLanguage(val tag: String, val nativeName: String)

/** Pure language list and matching, so it runs in plain JVM tests. Empty tag means follow the phone. */
object LabLocales {
    val all = listOf(
        LabLanguage("en", "English"),
        LabLanguage("ar", "العربية"),
        LabLanguage("ar-EG", "العربية المصرية"),
        LabLanguage("pcm", "Naijá (Nigerian Pidgin)"),
        LabLanguage("bn", "বাংলা"),
        LabLanguage("de", "Deutsch"),
        LabLanguage("es", "Español"),
        LabLanguage("fr", "Français"),
        LabLanguage("hi", "हिन्दी"),
        LabLanguage("id", "Bahasa Indonesia"),
        LabLanguage("it", "Italiano"),
        LabLanguage("ja", "日本語"),
        LabLanguage("ko", "한국어"),
        LabLanguage("mr", "मराठी"),
        LabLanguage("pt-BR", "Português (Brasil)"),
        LabLanguage("ru", "Русский"),
        LabLanguage("ta", "தமிழ்"),
        LabLanguage("te", "తెలుగు"),
        LabLanguage("tr", "Türkçe"),
        LabLanguage("ur", "اردو"),
        LabLanguage("vi", "Tiếng Việt"),
        LabLanguage("zh-CN", "简体中文"),
        LabLanguage("zh-HK", "粵語（香港）"),
    )

    /**
     * Which listed tag a stored language setting means: exact match first, then same base language.
     * Returns "" for "follow the phone" (empty or unknown). The old code "in" counts as "id".
     */
    fun match(stored: String?): String {
        val first = stored.orEmpty().substringBefore(',').trim().replace('_', '-')
        if (first.isEmpty()) return ""
        val tag = if (first.substringBefore('-').equals("in", true)) "id" + first.removePrefix(first.substringBefore('-')) else first
        all.firstOrNull { it.tag.equals(tag, true) }?.let { return it.tag }
        val base = tag.substringBefore('-')
        return all.firstOrNull { it.tag.substringBefore('-').equals(base, true) }?.tag ?: ""
    }
}
