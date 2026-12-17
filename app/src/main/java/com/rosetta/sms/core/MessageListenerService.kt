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

    private companion object {
        const val TAG = "RosettaListener"
        val LOOKS_LIKE_MESSAGING = Regex("mms|sms|messag", RegexOption.IGNORE_CASE)
    }

    private class Handled(val textHash: Int, val ourId: Int)

    private val handled = ConcurrentHashMap<String, Handled>()
    private val selfCancelled = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var smsAppsCache: Pair<Long, Set<String>>? = null

    override fun onListenerConnected() {
        Log.i(TAG, "listener connected; watching ${Apps.smsApps(this)}")
        EventLog.setConnected(true)
        EventLog.add(packageName, "Listener connected", "watching ${Apps.smsApps(this).joinToString()}")
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "listener disconnected")
        EventLog.setConnected(false)
        // System may unbind us (e.g. after memory pressure); ask to be rebound.
        requestRebind(ComponentName(this, MessageListenerService::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = rosetta
        val settings = app.store.settings.value
        val pkg = sbn.packageName
        if (!settings.enabled || pkg == packageName) return

        if (!isWatched(sbn, watchedApps(settings))) {
            // Help the user find the app that really posts their SMS notifications.
            val n = sbn.notification
            if (n.category == Notification.CATEGORY_MESSAGE || LOOKS_LIKE_MESSAGING.containsMatchIn(pkg)) EventLog.addCandidate(pkg)
            return
        }
        Log.i(TAG, "watched notification from $pkg")

        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) {
            EventLog.add(pkg, "Skipped", "group summary notification")
            return
        }
        val extracted = extract(sbn)
        val msg = extracted.msg
        if (msg == null) {
            EventLog.add(pkg, "Skipped", extracted.why)
            return
        }
        val hash = msg.text.hashCode()
        if (handled[sbn.key]?.textHash == hash) return // same content re-posted (e.g. read/reply update)
        handled[sbn.key] = Handled(hash, Notifier.idFor(sbn.key))

        app.appScope.launch {
            val detected = runCatching { app.engine.detect(msg.text) }.getOrNull()
            val decision = RuleEngine.decide(app.store.rules.value, settings, msg, detected)
            // Metadata only — message text and sender are never logged.
            Log.i(TAG, "detected=$detected mode=${decision.mode} target=${decision.target} rule=${decision.reason} len=${msg.text.length}")
            val lang = detected?.let { Langs.name(it) } ?: "language unknown"
            when (decision.mode) {
                Mode.OFF -> EventLog.add(pkg, "Off", "rule \"${decision.reason}\" ($lang)")
                Mode.MANUAL -> {
                    if (settings.manualPrompts && detected != null && detected != decision.target) {
                        Notifier.postPrompt(applicationContext, sbn, msg, detected, decision.target)
                        EventLog.add(pkg, "Manual", "prompt shown ($lang → ${Langs.name(decision.target)})")
                    } else {
                        EventLog.add(pkg, "Skipped", if (detected == null) "language not detected (${msg.text.length} chars)" else "already in ${Langs.name(decision.target)}")
                    }
                }
                Mode.AUTO -> {
                    val r = app.engine.translate(msg.text, decision.target, from = detected, wifiOnly = settings.wifiOnlyDownloads)
                    Log.i(TAG, "translate result=${r::class.simpleName}" + ((r as? TResult.Failed)?.let { " error=${it.error::class.simpleName}: ${it.error.message}" } ?: ""))
                    when (r) {
                        is TResult.Ok -> {
                            Notifier.postTranslated(applicationContext, sbn, msg, r)
                            EventLog.add(pkg, "Translated", "${Langs.name(r.from)} → ${Langs.name(r.to)}")
                            if (settings.replaceOriginal && sbn.isClearable) {
                                selfCancelled += sbn.key
                                cancelNotification(sbn.key)
                            }
                        }
                        is TResult.Same -> EventLog.add(pkg, "Skipped", "already in ${Langs.name(r.lang)}")
                        TResult.Undetermined -> EventLog.add(pkg, "Skipped", "language not detected (${msg.text.length} chars — too short?)")
                        is TResult.Failed -> EventLog.add(
                            pkg, "Failed",
                            "${r.error::class.simpleName} — language pack missing? " + if (settings.wifiOnlyDownloads) "(Wi-Fi-only downloads is on)" else "",
                        )
                    }
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (selfCancelled.remove(sbn.key)) return // we dismissed it ourselves; keep our translation
        handled.remove(sbn.key)?.let { Notifier.cancel(applicationContext, it.ourId) } // user read it in the app
    }

    /**
     * Some phones (vivo, for one) post an SMS app's notifications from a helper package such as
     * `com.android.mms.service` instead of the app itself. Those still open the SMS app, so a notification
     * counts as watched if its tap target, or the package itself, belongs to a watched app.
     */
    private fun isWatched(sbn: StatusBarNotification, watched: Set<String>): Boolean {
        val pkg = sbn.packageName
        if (pkg in watched) return true
        val creator = runCatching { sbn.notification.contentIntent?.creatorPackage }.getOrNull()
        if (creator != null && creator in watched) return true
        return watched.any { pkg.startsWith("$it.") }
    }

    private fun watchedApps(settings: Settings): Set<String> {
        val now = System.currentTimeMillis()
        val cached = smsAppsCache
        val sms = if (cached != null && now - cached.first < 60_000) cached.second
        else Apps.smsApps(this).also { smsAppsCache = now to it }
        return sms + settings.extraApps
    }

    private class Extracted(val msg: IncomingMessage?, val why: String = "")

    /** Pulls the newest message out of a notification (MessagingStyle when available, plain text otherwise). */
    private fun extract(sbn: StatusBarNotification): Extracted {
        val n = sbn.notification
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val last = style?.messages?.lastOrNull()

        // Don't translate the user's own outgoing messages echoed in the conversation notification.
        val me = style?.user?.key
        if (me != null && last?.person?.key == me) return Extracted(null, "your own outgoing message")

        val extras = n.extras
        val text = last?.text?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()?.toString()
            ?: n.tickerText?.toString()
        if (text.isNullOrBlank()) {
            // Some OEM SMS apps use a custom layout with no readable text. Report which fields exist (names only).
            val keys = extras.keySet().filter { it.startsWith("android.") }.joinToString { it.removePrefix("android.") }
            return Extracted(null, "no readable text (messagingStyle=${style != null}, fields: $keys)")
        }

        val sender = last?.person?.name?.toString()
            ?: style?.conversationTitle?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""
        return Extracted(IncomingMessage(sbn.packageName, sender.ifBlank { Apps.label(this, sbn.packageName) }, text))
    }
}
