package com.dollarblock.di

import android.content.Context
import com.dollarblock.BuildConfig
import com.dollarblock.core.analytics.Analytics
import com.dollarblock.core.analytics.FirebaseAnalyticsSink
import com.dollarblock.core.analytics.LogcatAnalytics
import com.google.firebase.FirebaseApp
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** DI das métricas de uso (E22): Firebase fora do debug, logcat no debug. */
@Module
@InstallIn(SingletonComponent::class)
object AnalyticsModule {

    @Provides
    @Singleton
    fun provideAnalytics(@ApplicationContext context: Context): Analytics =
        // Sem google-services.json não há FirebaseApp: o app funciona igual, só não envia.
        if (BuildConfig.DEBUG || FirebaseApp.getApps(context).isEmpty()) {
            LogcatAnalytics()
        } else {
            FirebaseAnalyticsSink(context)
        }
}
