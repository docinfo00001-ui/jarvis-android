package com.asad.jarvis.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.asad.jarvis.JarvisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class JarvisNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val title = n.extras?.getCharSequence("android.title")?.toString().orEmpty()
        val text = n.extras?.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val app = application as? JarvisApplication ?: return
        scope.launch {
            app.repository.remember(
                category = "APP_CONTEXT",
                key = pkg,
                content = "$title: $text".take(250),
                tags = "notification"
            )
        }
    }
}
