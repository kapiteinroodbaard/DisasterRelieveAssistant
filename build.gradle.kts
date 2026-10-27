plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// F-Droid: geen Google Play Services, Firebase of andere propriëtaire Google-SDK's.
// `./gradlew checkNoProprietaryDeps` faalt zodra zo'n artefact in de runtime-classpath van de app zit.
tasks.register("checkNoProprietaryDeps") {
    group = "verification"
    description = "Faalt als er Google Play Services- of Firebase-artefacten in de app zitten."
    dependsOn(":app:checkNoProprietaryDeps")
}
