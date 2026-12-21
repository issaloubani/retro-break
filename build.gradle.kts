import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
}

group = "com.github.issaloubani.retrobreak"
version = "1.0.0"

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
    pluginConfiguration {
        changeNotes = """
            <p>First release.</p>
            <ul>
              <li>Cartridge library with a spinning 3D cartridge, labels captured from your games, and an NES-style look</li>
              <li>Save states (F5 / F9), auto-save on pause, and battery saves</li>
              <li>Pause menu, CRT effect, remappable keys, gamepad support</li>
              <li>Retro Break tool window on the right to jump into a game</li>
            </ul>
        """.trimIndent()
    }
}

tasks.runIde {
    // The sandbox reloaded the plugin when Gradle touched its jar at startup, and the IDE's reload code
    // failed an internal assertion (PluginSet.withModule). Restart the sandbox to pick up changes instead.
    autoReload = false
}
