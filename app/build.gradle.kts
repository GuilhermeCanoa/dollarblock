import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services) apply false
}

// Métricas de uso (E22). O google-services.json fica fora do git (repositório público): sem ele o
// projeto compila igual, só não envia nada. O pre-release-check.sh exige o arquivo para liberar versão.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) load(f.inputStream())
}

android {
    namespace = "com.dollarblock"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dollarblock"
        minSdk = 26
        targetSdk = 36
        versionCode = 18
        versionName = "1.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        buildConfigField(
            "String",
            "STRIPE_PUBLISHABLE_KEY",
            "\"${localProps.getProperty("STRIPE_PUBLISHABLE_KEY", "")}\"",
        )
    }

    signingConfigs {
        create("release") {
            val storeFilePath = localProps.getProperty("RELEASE_STORE_FILE")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8: ofusca + otimiza + remove código e recursos não usados. Exigido pelo Play
            // Console (otimização de DEX). O mapping.txt vai dentro do AAB e o Play usa para
            // desofuscar stack traces em Falhas e ANRs.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (localProps.getProperty("RELEASE_STORE_FILE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        // Mesmo código do release (R8, BuildConfig.DEBUG = false), assinado com a chave de
        // debug: instala POR CIMA do app de debug sem apagar os dados. Serve para testar o
        // R8 num celular de verdade (`:app:installMinified`). Não vai para a loja.
        create("minified") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Necessário para o Robolectric resolver recursos/manifesto nos testes de DAO Room.
            isIncludeAndroidResources = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

// Schemas do Room versionados (E28): base para testar migrações daqui em diante.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Core / lifecycle / activity
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // AppCompat — per-app language (AppCompatDelegate.setApplicationLocales + autoStoreLocales)
    implementation(libs.androidx.appcompat)

    // Compose (BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    // Room (persistência local: apps monitorados, uso diário)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // WorkManager (sincronização periódica de tempo de uso via UsageStatsManager)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Lifecycle (Compose) — collectAsStateWithLifecycle / LifecycleEventEffect
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Room — persistência de eventos (histórico)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Métricas de uso (E22)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)

    // DataStore — preferências (apps bloqueados)
    implementation(libs.androidx.datastore.preferences)

    // Google Pay — caminho Stripe (desabilitado via PaymentConfig, mantido para reuso — E16)
    implementation(libs.play.services.wallet)

    // Google Play Billing — cobrança do passe do dia (provider ativo — E16)
    implementation(libs.billing.ktx)

    // Tooling / debug
    debugImplementation(libs.androidx.ui.tooling)

    // Test
    testImplementation(libs.junit)
    // org.json is stubbed in JVM unit tests; bring the real impl for StripeToken tests.
    testImplementation("org.json:json:20231013")
    // Testes de DAO Room rodando na JVM (sem emulador) via Robolectric.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
