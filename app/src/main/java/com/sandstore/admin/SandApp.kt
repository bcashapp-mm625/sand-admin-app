package com.sandstore.admin

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

class SandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        createChannels(this)
    }

    companion object {
        const val CHANNEL = "sand_push"

        fun createChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) != null) return
            val ch = NotificationChannel(CHANNEL, "إشعارات سند", NotificationManager.IMPORTANCE_MAX)
            ch.description = "الطلبات الجديدة والرسائل والتنبيهات المهمة"
            ch.enableVibration(true)
            ch.setBypassDnd(false)
            ch.vibrationPattern = longArrayOf(140, 70, 140, 70, 240)
            ch.enableLights(true)
            ch.lightColor = 0xFFAD7A3B.toInt()
            ch.setShowBadge(true)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), attrs)
            nm.createNotificationChannel(ch)
        }
    }
}
