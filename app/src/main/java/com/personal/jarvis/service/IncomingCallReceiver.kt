package com.personal.jarvis.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.personal.jarvis.JarvisApp
import com.personal.jarvis.core.skills.ContactResolver

/**
 * Listens for incoming cellular phone calls and asks JarvisForegroundService
 * to announce the caller and listen for voice answer/reject commands.
 */
class IncomingCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val config = JarvisApp.instance.configStore.current
        if (!config.announceIncomingCalls) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state == TelephonyManager.EXTRA_STATE_RINGING) {
            @Suppress("DEPRECATION")
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            val callerName = if (
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                ContactResolver.lookupCallerName(incomingNumber, context)
            } else {
                null
            }
            val displayCaller = callerName ?: incomingNumber ?: "Unknown caller"
            JarvisForegroundService.notifyIncomingCall(context, displayCaller)
        }
    }
}
