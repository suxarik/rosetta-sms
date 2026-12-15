package com.rosetta.sms

import android.app.Application
import android.content.Context
import com.rosetta.sms.core.Notifier
import com.rosetta.sms.core.Store
import com.rosetta.sms.core.TranslationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class RosettaApp : Application() {
    lateinit var store: Store
        private set
    val engine = TranslationEngine()
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        Notifier.createChannels(this)
    }
}

val Context.rosetta: RosettaApp get() = applicationContext as RosettaApp
