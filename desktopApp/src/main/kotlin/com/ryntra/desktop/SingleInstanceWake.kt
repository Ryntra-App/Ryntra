package com.ryntra.desktop

import com.ryntra.mobile.platform.DesktopOs
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import java.io.File
import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files

/**
 * Brings a Ryntra that sits in the tray back when the user starts it again.
 *
 * Nucleus's own single-instance hand-off does not reach a hidden window: the second
 * launch waited on it and the window stayed hidden. So a plain launch (no link to pass
 * on) first looks for a running Ryntra through a per-user channel; if one answers, the
 * launch asks it to show its window and exits. Launches that carry a link, such as the
 * OAuth callback, still go through Nucleus, which delivers the link.
 *
 * The channel is a named event on Windows and a Unix socket in the user's runtime
 * directory on Linux.
 */
internal object SingleInstanceWake {
    private val channel: WakeChannel? by lazy {
        when (DesktopOs.current) {
            DesktopOs.Windows -> WindowsEventChannel
            DesktopOs.Linux -> UnixSocketChannel
            DesktopOs.Other -> null
        }
    }

    /** True when another Ryntra was running and has been asked to show itself. */
    fun wakeRunningInstance(): Boolean = runCatching { channel?.wake() == true }.getOrDefault(false)

    /** Owns the channel for this instance and calls [onWake] each time another launch signals it. */
    fun listen(onWake: () -> Unit) {
        runCatching { channel?.listen(onWake) }
            .onFailure { System.err.println("Ryntra could not listen for relaunches: ${it.message}") }
    }

    private interface WakeChannel {
        fun wake(): Boolean
        fun listen(onWake: () -> Unit)
    }

    private fun startDaemon(name: String, body: () -> Unit) {
        Thread(body, name).apply { isDaemon = true }.start()
    }

    private object WindowsEventChannel : WakeChannel {
        private interface Kernel32 : Library {
            fun CreateEventW(attributes: Pointer?, manualReset: Boolean, initialState: Boolean, name: WString): Pointer?
            fun OpenEventW(access: Int, inheritHandle: Boolean, name: WString): Pointer?
            fun SetEvent(event: Pointer): Boolean
            fun CloseHandle(handle: Pointer): Boolean
            fun WaitForSingleObject(handle: Pointer, milliseconds: Int): Int
        }

        private val kernel32: Kernel32 by lazy { Native.load("kernel32", Kernel32::class.java) }

        override fun wake(): Boolean {
            val event = kernel32.OpenEventW(EVENT_MODIFY_STATE, false, WString(EVENT_NAME)) ?: return false
            val signalled = kernel32.SetEvent(event)
            kernel32.CloseHandle(event)
            return signalled
        }

        override fun listen(onWake: () -> Unit) {
            val event = kernel32.CreateEventW(null, false, false, WString(EVENT_NAME)) ?: return
            startDaemon("ryntra-instance-wake") {
                while (true) {
                    if (kernel32.WaitForSingleObject(event, INFINITE) == WAIT_OBJECT_0) onWake()
                }
            }
        }

        private const val EVENT_NAME = "Local\\Ryntra.ShowWindow"
        private const val EVENT_MODIFY_STATE = 0x0002
        private const val INFINITE = -1
        private const val WAIT_OBJECT_0 = 0
    }

    private object UnixSocketChannel : WakeChannel {
        // XDG_RUNTIME_DIR is per-user and private; without it, a user-named file in /tmp.
        private val socketFile: File by lazy {
            val runtime = System.getenv("XDG_RUNTIME_DIR")?.takeIf { it.isNotBlank() && File(it).isDirectory }
            if (runtime != null) {
                File(runtime, "ryntra-wake.sock")
            } else {
                File(System.getProperty("java.io.tmpdir"), "ryntra-wake-${System.getProperty("user.name")}.sock")
            }
        }

        override fun wake(): Boolean {
            if (!socketFile.exists()) return false
            return try {
                SocketChannel.open(UnixDomainSocketAddress.of(socketFile.toPath())).use { socket ->
                    socket.write(ByteBuffer.wrap(byteArrayOf(SHOW)))
                }
                true
            } catch (_: IOException) {
                // Nobody listening: the socket was left behind by a crash.
                false
            }
        }

        override fun listen(onWake: () -> Unit) {
            Files.deleteIfExists(socketFile.toPath())
            val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
            server.bind(UnixDomainSocketAddress.of(socketFile.toPath()))
            socketFile.deleteOnExit()
            startDaemon("ryntra-instance-wake") {
                while (true) {
                    try {
                        server.accept().use { client ->
                            val message = ByteBuffer.allocate(1)
                            if (client.read(message) == 1 && message.get(0) == SHOW) onWake()
                        }
                    } catch (_: IOException) {
                        // A launch that hung up early; keep serving the next one.
                    }
                }
            }
        }

        private const val SHOW: Byte = 1
    }
}
