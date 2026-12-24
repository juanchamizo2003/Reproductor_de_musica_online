package com.jdct.reproductor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Al encender el teléfono, el despertador con música vuelve a quedar programado */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED)
            runCatching { com.jdct.reproductor.data.Store.init(context); com.jdct.reproductor.data.Extras.schedule(context) }
    }
}
