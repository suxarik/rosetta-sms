package com.rosetta.sms.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService

/**
 * Android binds a notification listener only when notification access is granted, but after an app
 * update, a force-stop or on some OEM ROMs (observed on vivo) it is then NOT re-bound until the user
 * toggles notification access off and on. `requestRebind()` alone doesn't fix that.
 * Disabling and re-enabling the service component makes the system re-evaluate and bind it — the same
 * effect as the manual toggle.
 */
object ListenerHealth {
    fun rebind(ctx: Context) {
        val cn = ComponentName(ctx, MessageListenerService::class.java)
        val pm = ctx.packageManager
        runCatching {
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        }
        runCatching { NotificationListenerService.requestRebind(cn) }
    }
}
