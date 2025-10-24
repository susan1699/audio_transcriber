package com.twinmind.audiotranscriber.recording


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

// Note: This needs to be registered dynamically in the Service and declared in AndroidManifest

class PhoneCallReceiver(
    private val onCallStarted: () -> Unit,
    private val onCallEnded: () -> Unit
) : BroadcastReceiver() {

    private var isCalling = false

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING,
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                // Incoming or Outgoing call detected
                if (!isCalling) {
                    isCalling = true
                    onCallStarted() // Signals the service to pause
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                // Call ended or rejected
                if (isCalling) {
                    isCalling = false
                    onCallEnded() // Signals the service to resume
                }
            }
        }
    }
}