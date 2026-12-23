package com.amjad.mawaqeeti.util

import java.util.Locale

object Countries {

    fun displayName(code: String, languageCode: String): String = when (code) {
        // Android calls it "Palestinian Territories"
        "PS" -> if (languageCode == "ar") "فلسطين" else "Palestine"
        else -> Locale("", code).getDisplayCountry(Locale(languageCode)).ifEmpty { code }
    }

    /** For places saved by older versions, which stored the country as free text. */
    fun codeOf(name: String): String? {
        val wanted = name.trim()
        if (wanted.isEmpty()) return null
        return Locale.getISOCountries().firstOrNull { code ->
            wanted.equals(code, ignoreCase = true) ||
                listOf("en", "ar").any { language ->
                    wanted.equals(displayName(code, language), ignoreCase = true) ||
                        wanted.equals(Locale("", code).getDisplayCountry(Locale(language)), ignoreCase = true)
                }
        }
    }
}
