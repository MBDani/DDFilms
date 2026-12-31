package com.merino.ddfilms.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PushNotificationClientTest {

    @Test
    fun normalizeWorkerUrl_appendsNotifyPathWhenMissing() {
        assertEquals(
            "https://ddfilms-notifications.example.workers.dev/notify",
            PushNotificationClient.normalizeWorkerUrl("https://ddfilms-notifications.example.workers.dev")
        )
    }

    @Test
    fun normalizeWorkerUrl_preservesExistingNotifyPath() {
        assertEquals(
            "https://ddfilms-notifications.example.workers.dev/notify",
            PushNotificationClient.normalizeWorkerUrl("  https://ddfilms-notifications.example.workers.dev/notify  ")
        )
    }

    @Test
    fun normalizeWorkerUrl_preservesTrailingSlash() {
        assertEquals(
            "https://ddfilms-notifications.example.workers.dev/",
            PushNotificationClient.normalizeWorkerUrl("https://ddfilms-notifications.example.workers.dev/")
        )
    }

    @Test
    fun normalizeWorkerUrl_returnsNullForBlankOrInvalidScheme() {
        assertNull(PushNotificationClient.normalizeWorkerUrl(null))
        assertNull(PushNotificationClient.normalizeWorkerUrl(""))
        assertNull(PushNotificationClient.normalizeWorkerUrl("   "))
        assertNull(PushNotificationClient.normalizeWorkerUrl("ftp://example.com/notify"))
    }
}
