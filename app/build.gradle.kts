import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Ondertekening: keystore.properties (niet in git) wijst naar keystore/release.jks.
val keystoreProps = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f ->
    Properties().apply { f.inputStream().use { load(it) } }
}

android {
    namespace = "org.disasterrelieveassistant"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.disasterrelieveassistant"
        minSdk = 29
        targetSdk = 36
        // Semantic versioning (zie CLAUDE.md "Versiebeheer"). Bump bij ELKE build.
        // versionCode = MAJOR*10000 + MINOR*100 + PATCH, strikt oplopend (F-Droid).
        versionCode = 22600
        versionName = "2.26.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps != null) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            // Klein houden: de APK wordt tijdens een ramp via Bluetooth/wifi doorgegeven.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Alleen ARM (vrijwel alle telefoons); debug-builds houden x86 voor de emulator.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            signingConfig = signingConfigs.findByName("release")
            // Reproduceerbaar (F-Droid publiceert onze eigen ondertekende APK als zijn build bit-voor-bit gelijk is):
            // geen git-informatie in de APK, die verschilt bij een build uit een niet-schone werkmap.
            vcsInfo.include = false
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

    // F-Droid: geen versleutelde dependency-metadata in de APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/9/OSGI-INF/MANIFEST.MF")
        }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// Reproduceerbaar: het baseline-profiel (assets/dexopt/baseline.prof) is niet altijd bit-voor-bit gelijk.
tasks.configureEach { if (name.contains("ArtProfile")) enabled = false }

// APK-naam: DisasterRelieveAssistant-v<versionName>.apk
@Suppress("DEPRECATION")
android.applicationVariants.all {
    val variant = this
    outputs.all {
        (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
            if (variant.buildType.name == "release") "DisasterRelieveAssistant-v${variant.versionName}.apk"
            else "DisasterRelieveAssistant-v${variant.versionName}-${variant.buildType.name}.apk"
    }
}

dependencies {
    implementation(project(":transport"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.tink.android)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)
    implementation(libs.maplibre.android)
    implementation(libs.zxing.core)
    // Websocket naar Nostr-relays (delen via internet); zit via MapLibre al in de app.
    implementation(libs.okhttp)
    implementation(libs.zxing.embedded)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
}

tasks.register("checkNoProprietaryDeps") {
    group = "verification"
    description = "Faalt als er Google Play Services- of Firebase-artefacten in de app zitten."
    val runtime = configurations.named("releaseRuntimeClasspath")
    doLast {
        val forbidden = listOf("com.google.android.gms", "com.google.firebase", "com.google.android.play")
        val bad = runtime.get().incoming.resolutionResult.allComponents
            .mapNotNull { it.moduleVersion }
            .filter { mv -> forbidden.any { mv.group.startsWith(it) } }
        if (bad.isNotEmpty()) throw GradleException("Propriëtaire afhankelijkheden gevonden: $bad")
        println("OK: geen Google Play Services / Firebase in releaseRuntimeClasspath")
    }
}
