package com.ryntra.mobile.platform

import java.io.File
import java.util.concurrent.TimeUnit

/** The desktop system Ryntra runs on; each platform service picks its implementation from it. */
enum class DesktopOs {
    Windows,
    Linux,
    Other,
    ;

    companion object {
        val current: DesktopOs by lazy {
            val name = System.getProperty("os.name").orEmpty().lowercase()
            when {
                name.startsWith("windows") -> Windows
                name.startsWith("linux") -> Linux
                else -> Other
            }
        }
    }
}

/**
 * Runs desktop helper programs (xdg-open, wl-copy, zenity…) the safe way: arguments as a
 * list, never through a shell, so nothing a user types or a link contains is parsed as a
 * command.
 */
internal object SystemCommands {
    /** True when [program] is an executable somewhere on PATH. */
    fun isAvailable(program: String): Boolean = locate(program) != null

    fun locate(program: String): File? =
        System.getenv("PATH").orEmpty()
            .split(File.pathSeparatorChar)
            .asSequence()
            .filter(String::isNotBlank)
            .map { File(it, program) }
            .firstOrNull { it.isFile && it.canExecute() }

    data class Result(val exitCode: Int, val output: String)

    /**
     * Runs [command] to completion, feeding [input] on stdin. Returns null when the program
     * could not be started or did not finish within [timeoutSeconds].
     */
    fun run(command: List<String>, input: ByteArray? = null, timeoutSeconds: Long = 10): Result? {
        val process = try {
            ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        } catch (_: java.io.IOException) {
            return null
        }
        // Read on a side thread: a program that hangs must not take the caller with it.
        val output = StringBuilder()
        val reader = Thread { output.append(process.inputStream.bufferedReader().readText()) }
            .apply { isDaemon = true; start() }
        try {
            process.outputStream.use { stdin -> input?.let(stdin::write) }
        } catch (_: java.io.IOException) {
            // The program exited without reading its input; its exit code says why.
        }
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        reader.join(READER_GRACE_MILLIS)
        return Result(process.exitValue(), output.toString())
    }

    /** Starts [command] and leaves it running, as clipboard owners on X11 must. */
    fun launch(command: List<String>, input: ByteArray? = null): Boolean = try {
        val process = ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        process.outputStream.use { stdin -> input?.let(stdin::write) }
        true
    } catch (_: java.io.IOException) {
        false
    }

    private const val READER_GRACE_MILLIS = 1_000L
}
