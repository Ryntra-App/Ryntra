import dev.nucleusframework.desktop.application.dsl.TargetFormat

version = "3.6.0"

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
    id("dev.nucleusframework") version "3.0.12"
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.kotlinx.serialization.json)
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.12.0-alpha03")

    // Nucleus runtime: native Tao windowing plus the application entry point.
    implementation("dev.nucleusframework:nucleus.nucleus-application:3.0.2")
    implementation("dev.nucleusframework:nucleus.window-runtime:3.0.2")
    // Native notifications for Modrinth updates while the app runs: Windows toasts and
    // freedesktop notifications on Linux, behind one common API.
    implementation("dev.nucleusframework:nucleus.notification-common:3.0.2")
    implementation("dev.nucleusframework:nucleus.notification-windows:3.0.2")
    implementation("dev.nucleusframework:nucleus.notification-linux:3.0.2")
    // System tray icon and menu without AWT, so closing the window can keep Ryntra running.
    implementation("dev.nucleusframework:nucleus.tray:3.0.2")
    // Live dark-mode detection, including the XDG settings portal on Linux.
    implementation("dev.nucleusframework:nucleus.darkmode-detector:3.0.2")
    // In-place updates from the latest*.yml feeds published with each GitHub release.
    implementation("dev.nucleusframework:nucleus.updater-runtime:3.0.2")

    // DPAPI (Crypt32) to encrypt the stored session token for the current Windows user.
    implementation("net.java.dev.jna:jna-platform:5.17.0")

    // Shared UI stack, same libraries the Android app renders with.
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation("io.coil-kt.coil3:coil-network-ktor3:${libs.versions.coil.get()}")
    implementation(libs.icons.lucide)
    implementation(compose.components.resources)
    implementation(libs.haze)
    implementation(libs.jetbrains.markdown)
    implementation(libs.kotlinx.coroutines.swing)
}

nucleus.application {
    mainClass = "com.ryntra.desktop.MainKt"

    // The packaged app runs on JDK 25 so it can ship an AOT cache: classes come
    // pre-loaded and pre-linked, which removes the stalls the first visit to each
    // screen otherwise has while the JIT warms up. Gradle finds the JDK through its
    // toolchain lookup (IntelliJ's ~/.jdks included), so no path is written here.
    //
    // The lookup runs while Gradle configures the build, and every build configures
    // this project, the Xcode framework build on a Mac included. A machine without
    // JDK 25 keeps the running JVM instead of failing there; packaging the desktop
    // app still needs JDK 25 for the AOT cache.
    val jdk25Home = runCatching {
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(25))
        }.get().metadata.installationPath.asFile.absolutePath
    }.getOrNull()
    if (jdk25Home != null) {
        javaHome = jdk25Home
    } else {
        logger.warn("JDK 25 not found: desktop packaging uses the running JVM and cannot build the AOT cache")
    }

    // Memory: the JVM otherwise sizes the heap from total RAM (an 8 GB ceiling and a
    // 512 MB start here) and hands little back to Windows. The live heap of a
    // dashboard is a few dozen MB, so it starts small, is capped, and shrinks back after
    // each full collection. Serial GC suits a heap this size: its pauses are a few
    // milliseconds, and it runs without G1's worker threads and remembered-set tables.
    jvmArgs += listOf(
        "-Xms32m",
        "-Xmx768m",
        "-XX:+UseSerialGC",
        "-XX:MinHeapFreeRatio=10",
        "-XX:MaxHeapFreeRatio=25",
        "-XX:+UseStringDeduplication",
        // Fewer JIT compiler threads; the AOT cache already covers startup.
        "-XX:CICompilerCount=2",
    )

    // GraalVM native image: an ahead-of-time compiled Ryntra with no JIT and no class
    // metadata to keep in memory. Build it with JAVA_HOME pointing at a GraalVM JDK 25
    // (the Nucleus tasks pick the running JVM when it qualifies). The JVM build above
    // stays the default; this is the leaner variant.
    graalvm {
        isEnabled.set(true)
        javaLanguageVersion.set(25)
        imageName.set("Ryntra")
        // Windows ANSI code pages (Cp1251 on a Russian system) are not in the default set.
        allCharsets.set(true)
        // Ktor looks up each response model's serializer reflectively. The tracing agent
        // only sees the screens it was shown, so every Ryntra class is registered instead
        // of letting an unvisited screen fail in the native build.
        reflectionForProjectClasses.set(true)
        nativeImageConfigBaseDir.set(layout.projectDirectory.dir("src/main/resources/META-INF/native-image"))
    }

    nativeDistributions {
        // Each target builds on its own system: MSI on Windows, the Linux packages on Linux.
        targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage, TargetFormat.Flatpak)
        // The AOT cache checks each jar's path and modification time. A Flatpak installs
        // under /app with every mtime zeroed by ostree, so the cache never matches there and
        // only adds 66 MB; the Flatpak build passes -Pryntra.aotCache=false.
        enableAotCache = providers.gradleProperty("ryntra.aotCache").orNull != "false"
        packageName = "Ryntra"
        packageVersion = "3.6.0"
        description = "Unofficial Modrinth dashboard"
        homepage = "https://github.com/Ryntra-App/Ryntra"

        // Nucleus's default module set misses what the Ktor Apache5 engine
        // needs; without these every request hangs until its timeout.
        modules("java.instrument", "java.management", "java.security.jgss", "jdk.net")

        // Modrinth OAuth finishes by redirecting the browser to ryntra://.
        protocol("Ryntra", "ryntra", "rinthy")

        linux {
            packageName = "ryntra"
            menuGroup = "Network"
            appCategory = "Network"
            shortcut = true
            debMaintainer = "imsawiq"
            iconFile.set(project.file("src/main/packaging/linux/ryntra.png"))
            // What the Linux build calls out to: xdg-open for links, secret-tool for the
            // keyring, a file dialog and a clipboard tool for the session's display server.
            // libXtst: Compose's scheduler runs on Skiko's AWT-based dispatcher, so the
            // bundled runtime loads AWT's X11 library even though no AWT window is shown.
            // libEGL / libGLESv2 / libGL: the window renders through OpenGL ES on Mesa or the GPU driver.
            debDepends = listOf(
                "libxtst6",
                "libegl1",
                "libgles2",
                "libgl1",
                "xdg-utils",
                "libsecret-tools",
                "zenity | kdialog",
                "wl-clipboard | xclip",
            )
            rpmRequires = listOf("libXtst", "libglvnd-egl", "libglvnd-gles", "libglvnd-glx", "xdg-utils", "libsecret", "zenity", "wl-clipboard")

            // The window is Tao on GTK 3, which the GNOME runtime ships and the plain
            // freedesktop one does not. Links and file dialogs go through portals.
            //
            // The session bus is given whole rather than filtered: Nucleus's tray library
            // sends a message xdg-dbus-proxy cannot parse, the proxy drops the connection and
            // the icon is lost wherever there is no XEmbed fallback (Wayland). Notifications
            // and the keyring use the same bus. Flathub would want this narrowed, which needs
            // a fix in Nucleus first.
            flatpak {
                runtime = "org.gnome.Platform"
                runtimeVersion = "49"
                sdk = "org.gnome.Sdk"
                finishArgs = listOf(
                    "--share=ipc",
                    "--share=network",
                    "--socket=wayland",
                    "--socket=fallback-x11",
                    "--device=dri",
                    "--socket=session-bus",
                    "--filesystem=xdg-download",
                    "--filesystem=xdg-pictures",
                )
            }
        }

        windows {
            menuGroup = "Ryntra"
            upgradeUuid = "A2B3C4D5-E6F7-4A8B-9C0D-1E2F3A4B5C6D"
            iconFile.set(project.file("src/main/resources/icon.ico"))
        }
    }
}
