package com.rosetta.sms.core

import android.content.Context
import android.content.Intent
import android.provider.Telephony

data class AppInfo(val pkg: String, val label: String)

object Apps {
    fun label(ctx: Context, pkg: String): String = runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /**
     * The app that actually receives the user's SMS: the current default SMS app. Android delivers texts
     * only to it, and following it means switching SMS apps "just works". If it can't be determined we
     * fall back to genuine SMS receivers (SMS_DELIVER guarded by BROADCAST_SMS).
     * Not `smsto:` handlers — WhatsApp, Zoom etc. also open sms links.
     */
    fun smsApps(ctx: Context): Set<String> {
        val default = runCatching { Telephony.Sms.getDefaultSmsPackage(ctx) }.getOrNull()
        val out = if (default != null) setOf(default) else
            ctx.packageManager.queryBroadcastReceivers(Intent(Telephony.Sms.Intents.SMS_DELIVER_ACTION), 0)
                .filter { it.activityInfo.permission == android.Manifest.permission.BROADCAST_SMS }
                .map { it.activityInfo.packageName }
                .toSet()
        return out - ctx.packageName
    }

    fun launcherApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    fun watched(ctx: Context, settings: Settings): Set<String> = smsApps(ctx) + settings.extraApps
}
