package com.twinmind.audiotranscriber.recording

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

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
                if (!isCalling) {
                    isCalling = true
                    onCallStarted()
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (isCalling) {
                    isCalling = false
                    onCallEnded()
                }
            }
        }
    }
}