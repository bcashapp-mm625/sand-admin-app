package com.sandstore.admin

import android.content.Context
import android.content.SharedPreferences

/** Small store for the admin session token and the FCM token. */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences("sand-admin", Context.MODE_PRIVATE)
    }

    var adminToken: String
        get() = sp.getString("admin_token", "") ?: ""
        set(v) { sp.edit().putString("admin_token", v).apply() }

    var fcmToken: String
        get() = sp.getString("fcm_token", "") ?: ""
        set(v) { sp.edit().putString("fcm_token", v).apply() }

    var registeredFor: String
        get() = sp.getString("registered_for", "") ?: ""
        set(v) { sp.edit().putString("registered_for", v).apply() }

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) { sp.edit().putLong("last_update_check", v).apply() }

    var notifAsked: Boolean
        get() = sp.getBoolean("notif_asked", false)
        set(v) { sp.edit().putBoolean("notif_asked", v).apply() }

    var pendingDownloadId: Long
        get() = sp.getLong("dl_id", -1L)
        set(v) { sp.edit().putLong("dl_id", v).apply() }

    var pendingDownloadName: String
        get() = sp.getString("dl_name", "") ?: ""
        set(v) { sp.edit().putString("dl_name", v).apply() }
}
