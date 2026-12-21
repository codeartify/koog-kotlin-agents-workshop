package com.codeartify.membership

import com.fasterxml.jackson.annotation.JsonValue
import com.optimaize.langdetect.LanguageDetectorBuilder
import com.optimaize.langdetect.ngram.NgramExtractors
import com.optimaize.langdetect.profiles.LanguageProfileReader
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

enum class Language(@get:JsonValue val tag: String, val instruction: String) {
    GERMAN("de-CH", "Write all human-readable fields in Swiss Standard German, using du, umlauts and ss instead of ß."),
    ENGLISH("en", "Write all human-readable fields in English.");

    fun text(english: String, german: String) = if (this == GERMAN) german else english

    fun verifyResponse(passages: List<String>) {
        val expected = tag.substringBefore('-')
        val combined = passages.joinToString(" ")
        val mismatch = detector.detect(combined).orNull()?.language != expected ||
            passages.any { detector.detect(it).orNull()?.language?.let { code -> code != expected } == true }
        if (mismatch || (this == GERMAN && 'ß' in combined))
            throw ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unexpected response language")
    }

    companion object {
        fun from(header: String?): Language {
            val preferences = runCatching { java.util.Locale.LanguageRange.parse(header.orEmpty()) }.getOrDefault(emptyList())
            return preferences.firstNotNullOfOrNull { range ->
                when (range.range.substringBefore('-')) {
                    "en" -> ENGLISH
                    "de" -> GERMAN
                    else -> null
                }.takeIf { range.weight > 0 }
            } ?: GERMAN
        }

        private val detector by lazy {
            LanguageDetectorBuilder.create(NgramExtractors.standard())
                .withProfiles(LanguageProfileReader().readAllBuiltIn()).seed(1L).build()
        }
    }
}
