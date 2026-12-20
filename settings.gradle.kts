import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform

rootProject.name = "retro-break"

pluginManagement {
    plugins {
        id("org.jetbrains.kotlin.jvm") version "2.3.21" // 2.4+ dropped -api-version 1.9, which 2024.2 (stdlib 1.9.24) needs
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("org.jetbrains.intellij.platform.settings") version "2.20.1"
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        intellijPlatform {
            defaultRepositories()
        }
    }
}
