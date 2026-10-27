plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    // Tink: op Android levert de app `tink-android`, op de JVM (tests) de gewone `tink`.
    compileOnly(libs.tink)
    testImplementation(libs.tink)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
