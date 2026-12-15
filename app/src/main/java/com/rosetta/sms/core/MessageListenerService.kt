package com.rosetta.sms.core

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.rosetta.sms.rosetta
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Hooks into whatever SMS (or chat) app the user runs by observing its notifications.
 * Android doesn't let one app modify another's UI, so for each incoming message we
 *   AUTO   → post our own translated notification (same tap target + reply actions) and optionally dismiss the original
 *   MANUAL → post a quiet notification with a "Translate" button
 *   OFF    → do nothing
 */
class MessageListenerService : NotificationListenerService() {

    private companion object { const val TAG = "RosettaListener" }

    private class Handled(val textHash: Int, val ourId: Int)

    private val handled = ConcurrentHashMap<String, Handled>()
    private val selfCancelled = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var smsAppsCache: Pair<Long, Set<String>>? = null

    override fun onListenerConnected() {
        Log.i(TAG, "listener connected; watching ${Apps.smsApps(this)}")
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "listener disconnected")
        // System may unbind us (e.g. after memory pressure); ask to be rebound.
        requestRebind(ComponentName(this, MessageListenerService::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = rosetta
        val settings = app.store.settings.value
        if (!settings.enabled || sbn.packageName == packageName) return
        if (sbn.packageName !in watchedApps(settings)) return
        Log.i(TAG, "watched notification from ${sbn.packageName}")
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val msg = extract(sbn) ?: return
        val hash = msg.text.hashCode()
        if (handled[sbn.key]?.textHash == hash) return // same content re-posted (e.g. read/reply update)
        handled[sbn.key] = Handled(hash, Notifier.idFor(sbn.key))

        app.appScope.launch {
            val detected = runCatching { app.engine.detect(msg.text) }.getOrNull()
            val decision = RuleEngine.decide(app.store.rules.value, settings, msg, detected)
            // Metadata only — message text and sender are never logged.
            Log.i(TAG, "detected=$detected mode=${decision.mode} target=${decision.target} rule=${decision.reason} len=${msg.text.length}")
            when (decision.mode) {
                Mode.OFF -> Unit
                Mode.MANUAL -> {
                    if (settings.manualPrompts && detected != null && detected != decision.target) {
                        Notifier.postPrompt(applicationContext, sbn, msg, detected, decision.target)
                    }
                }
                Mode.AUTO -> {
                    val r = app.engine.translate(msg.text, decision.target, from = detected, wifiOnly = settings.wifiOnlyDownloads)
                    Log.i(TAG, "translate result=${r::class.simpleName}" + ((r as? TResult.Failed)?.let { " error=${it.error::class.simpleName}: ${it.error.message}" } ?: ""))
                    if (r is TResult.Ok) {
                        Notifier.postTranslated(applicationContext, sbn, msg, r)
                        if (settings.replaceOriginal && sbn.isClearable) {
                            selfCancelled += sbn.key
                            cancelNotification(sbn.key)
                        }
                    }
                    // Same / Undetermined / Failed: leave the original notification alone.
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (selfCancelled.remove(sbn.key)) return // we dismissed it ourselves; keep our translation
        handled.remove(sbn.key)?.let { Notifier.cancel(applicationContext, it.ourId) } // user read it in the app
    }

    private fun watchedApps(settings: Settings): Set<String> {
        val now = System.currentTimeMillis()
        val cached = smsAppsCache
        val sms = if (cached != null && now - cached.first < 60_000) cached.second
        else Apps.smsApps(this).also { smsAppsCache = now to it }
        return sms + settings.extraApps
    }

    /** Pulls the newest message out of a notification (MessagingStyle when available, plain text otherwise). */
    private fun extract(sbn: StatusBarNotification): IncomingMessage? {
        val n = sbn.notification
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val last = style?.messages?.lastOrNull()

        // Don't translate the user's own outgoing messages echoed in the conversation notification.
        val me = style?.user?.key
        if (me != null && last?.person?.key == me) return null

        val text = last?.text?.toString()
            ?: n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (text.isNullOrBlank()) return null

        val sender = last?.person?.name?.toString()
            ?: style?.conversationTitle?.toString()
            ?: n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: Apps.label(this, sbn.packageName)
        return IncomingMessage(sbn.packageName, sender.ifBlank { Apps.label(this, sbn.packageName) }, text)
    }
}
