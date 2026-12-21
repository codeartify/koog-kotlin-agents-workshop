package com.codeartify.membership.transformation

import com.codeartify.membership.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.web.server.ResponseStatusException

class LanguageTest {
    @Test fun `german is the default and regional English respects request preferences`() {
        assertEquals(Language.GERMAN, Language.from(null))
        assertEquals(Language.GERMAN, Language.from("fr-CH"))
        assertEquals(Language.ENGLISH, Language.from("de;q=0.3,en-GB"))
    }

    @Test fun `a wrong-language machine explanation is rejected even in a German plan`() {
        val german = "Trainiere regelmässig und besprich die nächste Steigerung mit deinem Trainer."
        val english = "Increase the weight gradually once you can complete each repetition comfortably."
        Language.GERMAN.verifyResponse(listOf(german))
        Language.ENGLISH.verifyResponse(listOf(english))
        assertThrows<ResponseStatusException> { Language.ENGLISH.verifyResponse(listOf(german)) }
        assertThrows<ResponseStatusException> { Language.GERMAN.verifyResponse(listOf(german, german, english)) }
        assertThrows<ResponseStatusException> { Language.GERMAN.verifyResponse(listOf(german.replace("ss","ß"))) }
    }
}
