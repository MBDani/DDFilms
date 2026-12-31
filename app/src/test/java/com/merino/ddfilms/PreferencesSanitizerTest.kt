package com.merino.ddfilms

import com.merino.ddfilms.model.ReviewReport
import com.merino.ddfilms.utils.PreferencesSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesSanitizerTest {

    @Test
    fun sanitizeKeys_keepsAllowedKeysAndFlagsLegacyOnes() {
        val storedKeys = setOf(
            "theme_mode",
            "language_mode",
            "notifications_enabled",
            "notifications_prompted",
            "legacy_email_key",
            "legacy_password_key",
            "legacy_name_key"
        )

        val keysToDelete = PreferencesSanitizer.sanitizeKeys(storedKeys)
        assertEquals(
            setOf("legacy_email_key", "legacy_password_key", "legacy_name_key"),
            keysToDelete
        )
    }

    @Test
    fun sanitizeKeys_returnsEmptyWhenOnlyAllowedKeysPresent() {
        val keysToDelete = PreferencesSanitizer.sanitizeKeys(PreferencesSanitizer.ALLOWED_PREFERENCE_KEYS)
        assertTrue(keysToDelete.isEmpty())
    }

    @Test
    fun reviewReport_buildsTrimmedPayloadWithOptionalReason() {
        val payload = ReviewReport.buildReportPayload(
            reporterUid = "reporter-1",
            reviewId = "review-1",
            authorUid = "author-2",
            reason = "   Spoilers sin avisar   ",
            timestamp = "server-ts"
        )

        assertEquals("reporter-1", payload["reporterUid"])
        assertEquals("review-1", payload["reviewId"])
        assertEquals("author-2", payload["authorUid"])
        assertEquals("Spoilers sin avisar", payload["reason"])
        assertEquals("server-ts", payload["createdAt"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun reviewReport_rejectsSelfReport() {
        ReviewReport.buildReportPayload(
            reporterUid = "same-uid",
            reviewId = "review-1",
            authorUid = "same-uid",
            reason = null,
            timestamp = "server-ts"
        )
    }
}
