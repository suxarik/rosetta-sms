package com.rosetta.sms.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rosetta.sms.rosetta
import kotlinx.coroutines.launch

/** Handles the "Translate" button on manual-mode prompt notifications. */
class TranslateActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.rosetta
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val msg = IncomingMessage(
            pkg = intent.getStringExtra(EXTRA_PKG).orEmpty(),
            sender = intent.getStringExtra(EXTRA_SENDER).orEmpty(),
            text = intent.getStringExtra(EXTRA_TEXT).orEmpty(),
        )
        val target = intent.getStringExtra(EXTRA_TARGET) ?: return
        val from = intent.getStringExtra(EXTRA_FROM)
        val pending = goAsync()
        app.appScope.launch {
            try {
                // The user asked explicitly, so allow downloading a language pack over mobile data.
                when (val r = app.engine.translate(msg.text, target, from, wifiOnly = false)) {
                    is TResult.Ok -> Notifier.updateWithTranslation(context, id, msg, r)
                    is TResult.Same -> Notifier.failed(context, id, msg, "Already in ${Langs.name(r.lang)}")
                    TResult.Undetermined -> Notifier.failed(context, id, msg, "Couldn't detect the language")
                    is TResult.Failed -> Notifier.failed(context, id, msg, "Translation failed — check your connection to download the language pack")
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_SENDER = "sender"
        const val EXTRA_TEXT = "text"
        const val EXTRA_TARGET = "target"
        const val EXTRA_FROM = "from"
    }
}
