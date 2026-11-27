package com.ritikqrscanner.app.domain.qr

import com.ritikqrscanner.app.domain.qr.UrlSafetyChecker.Warning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSafetyCheckerTest {
    @Test fun warnsAboutHttpShortenersAndLookalikes() {
        assertEquals(setOf(Warning.NON_HTTPS, Warning.SHORTENER),
            UrlSafetyChecker.assess("http://www.bit.ly/path").warnings)
        assertTrue(Warning.LOOKALIKE in UrlSafetyChecker.assess("https://paypa1.com").warnings)
        assertTrue(Warning.LOOKALIKE in UrlSafetyChecker.assess("https://раypal.com").warnings)
        assertTrue(Warning.LOOKALIKE in UrlSafetyChecker.assess("https://google.attacker.test").warnings)
        assertTrue(UrlSafetyChecker.assess("https://accounts.google.com").warnings.isEmpty())
        assertTrue(UrlSafetyChecker.assess("https://bit.ly.example.com").warnings.isEmpty())
    }

    @Test fun rejectsUnsupportedSchemesAndMisleadingAuthorities() {
        listOf("javascript:alert(1)", "https:///no-host", "https://google.com@evil.test/",
            "https://host.test:99999", "https://host.test\\evil.test",
            "https://host.test/\u202Epath").forEach { assertFalse(it, UrlSafetyChecker.assess(it).valid) }
        assertTrue(UrlSafetyChecker.assess("https://example.com/x?one=two%20words").valid)
    }
}
