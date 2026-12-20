import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
}

group = "com.github.issaloubani.retrobreak"
version = "0.1.0"

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2024.2.6")
    }
}

kotlin {
    compilerOptions {
        // 2024.2 ships Kotlin stdlib 1.9.24 and the plugin doesn't bundle its own.
        apiVersion = KotlinVersion.KOTLIN_1_9
    }
}

intellijPlatform {
    // Kotlin only, no GUI Designer forms. Ant's javac2 also fails on Microsoft OpenJDK.
    instrumentCode = false
}

tasks.runIde {
    // The sandbox reloaded the plugin when Gradle touched its jar at startup, and the IDE's reload code
    // failed an internal assertion (PluginSet.withModule). Restart the sandbox to pick up changes instead.
    autoReload = false
}
