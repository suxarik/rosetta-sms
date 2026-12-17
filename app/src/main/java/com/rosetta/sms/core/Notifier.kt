package com.rosetta.sms.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import com.rosetta.sms.R
import com.rosetta.sms.ui.MessageActivity

object Notifier {
    const val TAG = "rosetta"
    private const val CH_TRANSLATED = "translated"
    private const val CH_PROMPT = "prompt"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // Heads-up but silent: the original app already made its sound when the message arrived.
        nm.createNotificationChannel(
            NotificationChannel(CH_TRANSLATED, ctx.getString(R.string.channel_auto), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_PROMPT, ctx.getString(R.string.channel_prompt), NotificationManager.IMPORTANCE_LOW)
        )
    }

    /** Stable per-conversation id so updates replace instead of stack. */
    fun idFor(key: String): Int = key.hashCode()

    /** Auto mode: show the translation in place of the original. Copies the original's actions (reply, mark read…). */
    fun postTranslated(ctx: Context, sbn: StatusBarNotification, msg: IncomingMessage, r: TResult.Ok) {
        val id = idFor(sbn.key)
        val b = base(ctx, CH_TRANSLATED, sbn, msg)
        styleTranslated(b, msg, r)
        b.setContentIntent(readIntent(ctx, id, msg, r, sbn.notification.contentIntent))
        copyActions(b, sbn.notification)
        notify(ctx, id, b.build())
    }

    /** Manual mode: quiet prompt with a Translate button. Original notification is left untouched. */
    fun postPrompt(ctx: Context, sbn: StatusBarNotification, msg: IncomingMessage, sourceLang: String?, target: String) {
        val id = idFor(sbn.key)
        val label = sourceLang?.let { Langs.name(it) }
        val b = base(ctx, CH_PROMPT, sbn, msg)
            .setContentText(if (label != null) "$label message · tap Translate" else "Tap Translate")
            .setStyle(null)
        // Translate must be action #0: updateWithTranslation() drops it and keeps the rest.
        b.addAction(0, "Translate to ${Langs.name(target)}", translateIntent(ctx, id, msg, target, sourceLang))
        copyActions(b, sbn.notification)
        notify(ctx, id, b.build())
    }

    /** Called after the user hits Translate on a prompt: swap the prompt for the result, keeping its other actions. */
    fun updateWithTranslation(ctx: Context, id: Int, msg: IncomingMessage, r: TResult.Ok) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val existing = nm.activeNotifications.firstOrNull { it.id == id && it.tag == TAG }?.notification
        val b = if (existing != null) base(ctx, CH_TRANSLATED, existing, existing.`when`, msg)
        else NotificationCompat.Builder(ctx, CH_TRANSLATED).setSmallIcon(R.drawable.ic_stat_translate).setContentTitle(msg.sender)
        styleTranslated(b, msg, r)
        // On a prompt, the content intent is still the original app's: keep it behind the "Original" button.
        b.setContentIntent(readIntent(ctx, id, msg, r, existing?.contentIntent))
        if (existing != null) {
            for (i in 1 until NotificationCompat.getActionCount(existing)) { // skip #0 = Translate
                NotificationCompat.getAction(existing, i)?.let(b::addAction)
            }
        }
        notify(ctx, id, b.build())
    }

    fun cancel(ctx: Context, id: Int) = NotificationManagerCompat.from(ctx).cancel(TAG, id)

    fun failed(ctx: Context, id: Int, msg: IncomingMessage, reason: String) {
        val b = NotificationCompat.Builder(ctx, CH_PROMPT)
            .setSmallIcon(R.drawable.ic_stat_translate)
            .setContentTitle(msg.sender)
            .setContentText(reason)
            .setAutoCancel(true)
        notify(ctx, id, b.build())
    }

    // --- internals ---------------------------------------------------------------------------

    private fun styleTranslated(b: NotificationCompat.Builder, msg: IncomingMessage, r: TResult.Ok) {
        b.setSubText("${Langs.name(r.from)} → ${Langs.name(r.to)}")
            .setContentText(r.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${r.text}\n\n“${msg.text}”"))
    }

    private fun base(ctx: Context, channel: String, sbn: StatusBarNotification, msg: IncomingMessage) =
        base(ctx, channel, sbn.notification, sbn.postTime, msg)

    private fun base(ctx: Context, channel: String, n: Notification, postTime: Long, msg: IncomingMessage) =
        NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_translate)
            .setContentTitle(msg.sender)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(n.contentIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setWhen(postTime)
            .also { b -> largeIcon(ctx, n)?.let(b::setLargeIcon) }

    private fun largeIcon(ctx: Context, n: Notification): Bitmap? = runCatching {
        n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap()
    }.getOrNull()

    private fun copyActions(b: NotificationCompat.Builder, from: Notification) {
        for (i in 0 until NotificationCompat.getActionCount(from)) {
            NotificationCompat.getAction(from, i)?.let(b::addAction)
        }
    }

    /** Tapping a translation opens Rosetta's reader (full text + Original button), not the original app. */
    private fun readIntent(ctx: Context, id: Int, msg: IncomingMessage, r: TResult.Ok, original: PendingIntent?): PendingIntent {
        val intent = Intent(ctx, MessageActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MessageActivity.EXTRA_SENDER, msg.sender)
            .putExtra(MessageActivity.EXTRA_ORIGINAL, msg.text)
            .putExtra(MessageActivity.EXTRA_TRANSLATION, r.text)
            .putExtra(MessageActivity.EXTRA_FROM, r.from)
            .putExtra(MessageActivity.EXTRA_TO, r.to)
            .putExtra(MessageActivity.EXTRA_PKG, msg.pkg)
            .putExtra(MessageActivity.EXTRA_OPEN_ORIGINAL, original)
        return PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun translateIntent(ctx: Context, id: Int, msg: IncomingMessage, target: String, from: String?): PendingIntent {
        val intent = Intent(ctx, TranslateActionReceiver::class.java)
            .putExtra(TranslateActionReceiver.EXTRA_ID, id)
            .putExtra(TranslateActionReceiver.EXTRA_PKG, msg.pkg)
            .putExtra(TranslateActionReceiver.EXTRA_SENDER, msg.sender)
            .putExtra(TranslateActionReceiver.EXTRA_TEXT, msg.text)
            .putExtra(TranslateActionReceiver.EXTRA_TARGET, target)
            .putExtra(TranslateActionReceiver.EXTRA_FROM, from)
        return PendingIntent.getBroadcast(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun notify(ctx: Context, id: Int, n: Notification) {
        val nm = NotificationManagerCompat.from(ctx)
        if (nm.areNotificationsEnabled()) {
            @Suppress("MissingPermission") // guarded by areNotificationsEnabled()
            nm.notify(TAG, id, n)
        }
    }
}
