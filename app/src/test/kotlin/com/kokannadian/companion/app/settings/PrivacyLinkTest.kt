package com.kokannadian.companion.app.settings

import android.content.Intent
import com.kokannadian.companion.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyLinkTest {
    private val url = "https://example.com/privacy"

    @Test fun rowHiddenWhenBlank() {
        assertNull(PrivacyLink.validUrl(null))
        assertNull(PrivacyLink.validUrl(""))
        assertNull(PrivacyLink.validUrl("   "))
    }

    @Test fun defaultBuildHasNoUrlSoRowIsHidden() {
        // Default build: no -PprivacyPolicyUrl, so the field is empty and the row is hidden.
        if (BuildConfig.PRIVACY_POLICY_URL.isEmpty()) assertNull(PrivacyLink.validUrl(BuildConfig.PRIVACY_POLICY_URL))
    }

    @Test fun rowShownWhenHttpsUrlSet() {
        assertEquals(url, PrivacyLink.validUrl(url))
        assertEquals(url, PrivacyLink.validUrl("  $url  "))
        assertEquals("HTTPS://example.com/p", PrivacyLink.validUrl("HTTPS://example.com/p"))
    }

    @Test fun nonHttpsIsRejected() {
        listOf(
            "http://example.com/privacy",
            "javascript:alert(1)",
            "file:///sdcard/privacy.html",
            "content://com.example/privacy",
            "intent://privacy#Intent;end",
            "mailto:me@example.com",
            "example.com/privacy",
            "https:///no-host",
            "https://exa mple.com/privacy",
            "https://[bad",
        ).forEach { assertNull(it, PrivacyLink.validUrl(it)) }
    }

    @Test fun intentIsActionViewWithTheUrl() {
        val spec = PrivacyLink.viewSpec(url)
        assertEquals(Intent.ACTION_VIEW, spec.action)
        assertEquals("android.intent.action.VIEW", spec.action)
        assertEquals(url, spec.uri)
    }

    @Test fun opensInBrowserWhenOneExists() {
        val seen = mutableListOf<PrivacyLink.ViewIntentSpec>()
        val out =
            PrivacyLink.open(url, tryView = {
                seen += it
                true
            }, copy = { error("should not copy") })
        assertEquals(PrivacyLink.Outcome.OPENED, out)
        assertEquals(listOf(PrivacyLink.ViewIntentSpec(Intent.ACTION_VIEW, url)), seen)
    }

    @Test fun copiesLinkWhenNoBrowser() {
        var copied: String? = null
        val out = PrivacyLink.open(url, tryView = { false }, copy = { copied = it })
        assertEquals(PrivacyLink.Outcome.COPIED, out)
        assertEquals(url, copied)
    }

    @Test fun invalidUrlDoesNothing() {
        var touched = false
        val out =
            PrivacyLink.open("http://example.com", tryView = {
                touched = true
                true
            }, copy = { touched = true })
        assertNull(out)
        assertTrue(!touched)
    }
}
