package com.dollarblock.core.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/** Envia as métricas ao Google Analytics for Firebase. */
class FirebaseAnalyticsSink(context: Context) : Analytics {
    private val firebase = FirebaseAnalytics.getInstance(context)

    override fun log(event: AnalyticsEvent) {
        val params = Bundle().apply { event.params.forEach { (key, value) -> putString(key, value) } }
        firebase.logEvent(event.name, params)
    }

    override fun setMonitoredApps(count: Int) {
        firebase.setUserProperty("monitored_apps", appCountBucket(count))
    }

    override fun setCollectionEnabled(enabled: Boolean) = firebase.setAnalyticsCollectionEnabled(enabled)

    override fun resetIdentity() = firebase.resetAnalyticsData()
}
