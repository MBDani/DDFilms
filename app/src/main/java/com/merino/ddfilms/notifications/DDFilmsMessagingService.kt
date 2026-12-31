package com.merino.ddfilms.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class DDFilmsMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationHelper.saveFcmTokenToFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        val senderUid = data["senderUid"]
        if (currentUid != null && senderUid == currentUid) {
            return
        }

        val lang = com.merino.ddfilms.utils.LanguageManager.getLanguage(this)
        val isSpanish = lang.lowercase().startsWith("es")

        val title = if (isSpanish) {
            data["titleEs"] ?: remoteMessage.notification?.title ?: data["title"] ?: "DDFilms"
        } else {
            data["titleEn"] ?: remoteMessage.notification?.title ?: data["title"] ?: "DDFilms"
        }

        val body = if (isSpanish) {
            data["bodyEs"] ?: remoteMessage.notification?.body ?: data["body"] ?: ""
        } else {
            data["bodyEn"] ?: remoteMessage.notification?.body ?: data["body"] ?: ""
        }

        if (body.isNotEmpty()) {
            NotificationHelper.showNotification(applicationContext, title, body)
        }
    }
}
