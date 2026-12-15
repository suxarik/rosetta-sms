package com.rosetta.sms.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony

data class AppInfo(val pkg: String, val label: String)

object Apps {
    fun label(ctx: Context, pkg: String): String = runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** Every app that can handle sms: links, plus the current default SMS app. This is what makes it work with "any" SMS app. */
    fun smsApps(ctx: Context): Set<String> {
        val pm = ctx.packageManager
        val out = pm.queryIntentActivities(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), 0)
            .map { it.activityInfo.packageName }
            .toMutableSet()
        runCatching { Telephony.Sms.getDefaultSmsPackage(ctx) }.getOrNull()?.let { out += it }
        out.remove(ctx.packageName)
        return out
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
