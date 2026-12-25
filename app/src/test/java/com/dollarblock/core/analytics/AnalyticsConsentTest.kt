package com.dollarblock.core.analytics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.dollarblock.data.local.prefs.AnalyticsPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Um teste só: o DataStore é único por processo, então os passos seguem em sequência. */
@RunWith(RobolectricTestRunner::class)
class AnalyticsConsentTest {

    private class Recorder : Analytics {
        var collecting: Boolean? = null
        var resets = 0
        override fun log(event: AnalyticsEvent) = Unit
        override fun setMonitoredApps(count: Int) = Unit
        override fun setCollectionEnabled(enabled: Boolean) { collecting = enabled }
        override fun resetIdentity() { resets++ }
    }

    @Test
    fun `so envia depois do aviso e respeita o desligar`() = runTest {
        val recorder = Recorder()
        val preferences = AnalyticsPreferences(ApplicationProvider.getApplicationContext<Context>())
        val consent = AnalyticsConsent(preferences, recorder)

        consent.applyStored()
        assertEquals("antes do aviso nada sai", false, recorder.collecting)

        consent.markNoticeShown()
        assertEquals("ligado por padrão depois do aviso", true, recorder.collecting)

        consent.setEnabled(false)
        assertEquals(false, recorder.collecting)
        assertEquals(1, recorder.resets)

        // Refazer o onboarding ("Apagar meus dados") mostra o aviso de novo, mas não religa.
        consent.markNoticeShown()
        assertEquals(false, recorder.collecting)

        consent.setEnabled(true)
        assertEquals(true, recorder.collecting)
    }
}
