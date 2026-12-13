package com.ryntra.desktop

import com.ryntra.mobile.platform.DesktopOs
import com.ryntra.mobile.platform.SystemCommands
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Registers the `ryntra://` URL protocol for this app, so Modrinth's OAuth redirect comes
 * back to it, refreshed on every start so a moved or updated install keeps working.
 *
 * Windows: electron-builder's MSI target does not write protocol registrations (NSIS and
 * macOS installers do, MSI does not), so the app writes per-user HKCU keys pointing at
 * the running executable, the way Chrome does.
 *
 * Linux: a hidden per-user .desktop entry claims the x-scheme-handler MIME types and is
 * made their default with xdg-mime. It points at the AppImage when run from one, since
 * the mounted path changes on every launch. A Flatpak is left alone: its exported desktop
 * entry already claims the scheme, and an entry written from inside the sandbox would
 * name a path the host cannot run.
 *
 * Development runs launch through `java`, which cannot own a protocol, so registration
 * is skipped there; sign in with a token while developing.
 */
object RyntraProtocol {
    fun registerForPackagedApp() {
        if (System.getenv("FLATPAK_ID") != null) return
        val executable = launchedExecutable() ?: return
        if (!File(executable).name.contains("ryntra", ignoreCase = true)) return
        when (DesktopOs.current) {
            DesktopOs.Windows -> registerOnWindows(executable)
            DesktopOs.Linux -> registerOnLinux(executable)
            DesktopOs.Other -> Unit
        }
    }

    private fun launchedExecutable(): String? {
        // An AppImage runs from a temporary mount; the file the user launched is this one.
        System.getenv("APPIMAGE")?.takeIf(String::isNotBlank)?.let { return it }
        val command = ProcessHandle.current().info().command().orElse("")
        val isJavaLauncher = File(command).name.let { it == "java" || it == "java.exe" || it == "javaw.exe" }
        return command.takeIf { it.isNotBlank() && !isJavaLauncher }
    }

    // ---- Windows ----

    private const val SCHEMES_ROOT = "HKEY_CURRENT_USER\\Software\\Classes"

    private fun registerOnWindows(executable: String) {
        if (!executable.endsWith(".exe", ignoreCase = true)) return
        val openCommand = "\\\"${executable.replace("\\", "\\\\")}\\\" \\\"%1\\\""

        // `reg add` mangles values that contain quotes when the JVM assembles
        // the command line, so the keys are written through a .reg import.
        val script = buildString {
            append("\uFEFFWindows Registry Editor Version 5.00\r\n\r\n")
            for (scheme in SCHEMES) {
                append("[$SCHEMES_ROOT\\$scheme]\r\n")
                append("@=\"URL:Ryntra Protocol\"\r\n")
                append("\"URL Protocol\"=\"\"\r\n\r\n")
                append("[$SCHEMES_ROOT\\$scheme\\shell\\open\\command]\r\n")
                append("@=\"$openCommand\"\r\n\r\n")
            }
        }
        val scriptFile: Path = Files.createTempFile("ryntra-protocol", ".reg")
        try {
            Files.write(scriptFile, script.toByteArray(StandardCharsets.UTF_16LE))
            val process = ProcessBuilder("reg", "import", scriptFile.toString())
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
        } finally {
            Files.deleteIfExists(scriptFile)
        }
    }

    // ---- Linux ----

    private const val LINUX_ENTRY = "ryntra-url-handler.desktop"

    private fun registerOnLinux(executable: String) {
        val dataHome = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() && File(it).isAbsolute }
            ?: File(System.getProperty("user.home"), ".local/share").path
        val applications = File(dataHome, "applications").apply { mkdirs() }
        val entry = """
            [Desktop Entry]
            Type=Application
            Name=Ryntra
            Exec=${desktopExecQuote(executable)} %u
            NoDisplay=true
            Terminal=false
            MimeType=${SCHEMES.joinToString("") { "x-scheme-handler/$it;" }}
        """.trimIndent() + "\n"
        val file = File(applications, LINUX_ENTRY)
        if (file.exists() && file.readText() == entry) return
        file.writeText(entry)
        for (scheme in SCHEMES) {
            SystemCommands.run(listOf("xdg-mime", "default", LINUX_ENTRY, "x-scheme-handler/$scheme"))
        }
        SystemCommands.run(listOf("update-desktop-database", applications.path))
    }

    /** Quotes a path for a .desktop Exec line, per the Desktop Entry spec. */
    private fun desktopExecQuote(path: String): String {
        val escaped = path.replace("\\", "\\\\").replace("\"", "\\\"").replace("`", "\\`").replace("$", "\\$")
        return "\"$escaped\""
    }

    private val SCHEMES = setOf("ryntra", "rinthy")
}
