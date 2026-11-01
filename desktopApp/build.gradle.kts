import org.jetbrains.compose.compose
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.20"
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.12.0-alpha03")
}

compose.desktop {
    application {
        mainClass = "com.ryntra.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Ryntra"
            packageVersion = "1.0.0"

            windows {
                menuGroup = "Ryntra"
                upgradeUuid = "A2B3C4D5-E6F7-4A8B-9C0D-1E2F3A4B5C6D"
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }
        }
    }
}
