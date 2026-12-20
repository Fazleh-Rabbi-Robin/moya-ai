package com.robin.moya.domain.usecases

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppMatcherTest {
    private val apps = listOf(
        AppEntry("WhatsApp", "com.whatsapp"),
        AppEntry("WhatsApp Business", "com.whatsapp.w4b"),
        AppEntry("Facebook Lite", "com.facebook.lite"),
        AppEntry("YouTube", "com.google.android.youtube"),
        AppEntry("Camera", "com.tecno.camera"),
        AppEntry("Settings", "com.android.settings"),
    )

    @Test fun exactLabelWins() = assertEquals("com.whatsapp", AppMatcher.match("whatsapp", apps)?.packageName)

    @Test fun ignoresCaseAndSpaces() = assertEquals("com.google.android.youtube", AppMatcher.match("You Tube", apps)?.packageName)

    @Test fun banglaAliasFindsApp() {
        assertEquals("com.google.android.youtube", AppMatcher.match("ইউটিউব", apps)?.packageName)
        assertEquals("com.facebook.lite", AppMatcher.match("ফেসবুক", apps)?.packageName)
    }

    @Test fun partialNamePicksShortestLabel() = assertEquals("com.whatsapp", AppMatcher.match("whatsapp app", apps)?.packageName)

    @Test fun unknownAppIsNull() {
        assertNull(AppMatcher.match("nonexistentapp", apps))
        assertNull(AppMatcher.match("", apps))
        assertNull(AppMatcher.match("ab", apps))
    }
}

class SafeUrlTest {
    @Test fun acceptsPlainHttps() = assertNotNull(SafeUrl.normalize("https://www.google.com/search?q=moya"))

    @Test fun rejectsOtherSchemesAndOddInput() {
        assertNull(SafeUrl.normalize("http://example.com"))
        assertNull(SafeUrl.normalize("javascript:alert(1)"))
        assertNull(SafeUrl.normalize("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(SafeUrl.normalize("file:///sdcard/x"))
        assertNull(SafeUrl.normalize("https://user:pass@example.com"))
        assertNull(SafeUrl.normalize("https://localhost"))
        assertNull(SafeUrl.normalize("https://exa mple.com"))
        assertNull(SafeUrl.normalize(""))
    }
}
