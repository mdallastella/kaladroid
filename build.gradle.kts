buildscript {
    dependencies {
        // AGP compiles Kotlin itself; this sets the version it uses, which must match the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

// detekt runs once from the root, on sources only: 1.23 doesn't know AGP 9's built-in Kotlin.
detekt {
    source.setFrom("app/src")
    config.setFrom("config/detekt/detekt.yml")
    buildUponDefaultConfig = true
}

ktlint {
    version = libs.versions.ktlint
}
