package com.personal.jarvis.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.jarvis.JarvisApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val config = JarvisApp.instance.configStore.current
        if (config.autoStartOnBoot && config.wakeWordEnabled) {
            JarvisForegroundService.startStandby(context)
        }
    }
}
