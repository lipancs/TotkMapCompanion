package com.totkcompanion.domain

enum class AppLanguage(val key: String, val label: String) {
    ZH("zh", "中文"),
    EN("en", "English");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.key == key } ?: ZH
    }
}
