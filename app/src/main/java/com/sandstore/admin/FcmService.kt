package com.sandstore.admin

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class FcmService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        Prefs.init(this)
        Prefs.fcmToken = token
        Api.registerDevice(this, force = true)
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        Prefs.init(this)
        SandApp.createChannels(this)

        val n = msg.notification
        val title = n?.title ?: msg.data["title"] ?: "سند"
        val body = n?.body ?: msg.data["body"] ?: ""
        val tag = msg.data["tag"] ?: msg.data["type"] ?: "sand"

        val open = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("push_url", msg.data["url"] ?: "")
            putExtra("push_tag", tag)
        }
        val flags = if (android.os.Build.VERSION.SDK_INT >= 23)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT
        val pi = PendingIntent.getActivity(this, tag.hashCode(), open, flags)

        val notif = NotificationCompat.Builder(this, SandApp.CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(Color.parseColor("#AD7A3B"))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(tag.hashCode(), notif)
        } catch (e: SecurityException) {
            // notifications not allowed by the user
        }
    }
}
