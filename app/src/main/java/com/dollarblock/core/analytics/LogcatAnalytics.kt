package com.dollarblock.core.analytics

import android.util.Log

/** Build de debug (ou sem `google-services.json`): mostra os eventos no logcat e não envia nada. */
class LogcatAnalytics : Analytics {
    @Volatile
    private var enabled = false

    override fun log(event: AnalyticsEvent) {
        Log.d(TAG, "${if (enabled) "event" else "dropped"}: ${event.name} ${event.params}")
    }

    override fun setMonitoredApps(count: Int) {
        Log.d(TAG, "monitored_apps=${appCountBucket(count)}")
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        this.enabled = enabled
        Log.d(TAG, "collection enabled=$enabled")
    }

    override fun resetIdentity() {
        Log.d(TAG, "identity reset")
    }

    private companion object {
        const val TAG = "DollarBlockMetrics"
    }
}
