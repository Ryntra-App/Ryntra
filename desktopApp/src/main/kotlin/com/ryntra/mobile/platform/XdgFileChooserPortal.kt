package com.ryntra.mobile.platform

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

/**
 * File dialogs through the XDG Desktop Portal's FileChooser, over D-Bus with GIO.
 *
 * The portal is how a sandboxed app gets a file dialog at all: inside a Flatpak there is
 * no zenity or kdialog, and the files it returns are made readable to the sandbox. Outside
 * one it shows the desktop's own dialog, GTK or KDE. Each call returns null when no portal
 * answers, so the caller can fall back to its command-line dialogs.
 *
 * The portal replies with a `Response` signal sent only to the connection that asked, so
 * the request and the wait share one GIO connection, and the signal is dispatched on a
 * main context this thread owns for the length of the call. Calls block; run them off
 * the UI thread.
 */
internal object XdgFileChooserPortal {
    private val logger = Logger.getLogger(XdgFileChooserPortal::class.java.name)

    private val gio: Gio? by lazy {
        runCatching { Native.load("gio-2.0", Gio::class.java) }
            .onFailure { logger.log(Level.FINE, "GIO is not available", it) }
            .getOrNull()
    }

    /** The picked files, an empty list when the user cancelled, or null without a portal. */
    fun openFiles(title: String, filter: PlatformShell.FileFilter?, multiple: Boolean): List<File>? {
        val options = buildList {
            add("'multiple': <${if (multiple) "true" else "false"}>")
            filter?.let { add("'filters': <[${filterText(it)}]>") }
        }
        return request("OpenFile", title, options)
    }

    /** The chosen location as a one-item list, empty when cancelled, null without a portal. */
    fun saveFile(title: String, suggestedName: String): List<File>? =
        request("SaveFile", title, listOf("'current_name': <${quote(suggestedName)}>"))

    private fun request(method: String, title: String, extraOptions: List<String>): List<File>? {
        val gio = gio ?: return null
        val error = PointerByReference()
        val connection = gio.g_bus_get_sync(G_BUS_TYPE_SESSION, null, error) ?: return failed(gio, error, "session bus")
        val context = gio.g_main_context_new()
        gio.g_main_context_push_thread_default(context)
        var subscription = 0
        try {
            val token = "ryntra_" + UUID.randomUUID().toString().replace("-", "")
            val reply = ResponseHolder()
            // Subscribed before the call, so a reply cannot slip past; the handle is only
            // known once the call returns, so every Response is collected and matched then.
            subscription = gio.g_dbus_connection_signal_subscribe(
                connection,
                PORTAL_NAME,
                "org.freedesktop.portal.Request",
                "Response",
                null,
                null,
                0,
                reply.callback(gio),
                null,
                null,
            )
            val options = (listOf("'handle_token': <${quote(token)}>", "'modal': <true>") + extraOptions)
                .joinToString(", ", prefix = "{", postfix = "}")
            val parameters = gio.g_variant_parse(null, "('', ${quote(title)}, $options)", null, null, error)
                ?: return failed(gio, error, "portal arguments")
            val result = gio.g_dbus_connection_call_sync(
                connection,
                PORTAL_NAME,
                PORTAL_PATH,
                "org.freedesktop.portal.FileChooser",
                method,
                parameters,
                null,
                0,
                Int.MAX_VALUE,
                null,
                error,
            ) ?: return failed(gio, error, "FileChooser.$method")
            val handle = gio.g_variant_get_child_value(result, 0).let { child ->
                gio.g_variant_get_string(child, null).also { gio.g_variant_unref(child) }
            }
            gio.g_variant_unref(result)

            while (reply.responses[handle] == null) {
                gio.g_main_context_iteration(context, 1)
            }
            val response = reply.responses.getValue(handle)
            // 1 is a cancel and 2 any other close, such as Escape in the GTK dialog. The
            // portal answered either way, so neither may fall back to a second dialog.
            return if (response.code == RESPONSE_SUCCESS) response.uris.mapNotNull(::fileFromUri) else emptyList()
        } finally {
            if (subscription != 0) gio.g_dbus_connection_signal_unsubscribe(connection, subscription)
            gio.g_main_context_pop_thread_default(context)
            gio.g_main_context_unref(context)
            gio.g_object_unref(connection)
        }
    }

    private fun <T> failed(gio: Gio, error: PointerByReference, what: String): T? {
        // GError is { GQuark domain; gint code; gchar *message }: the message follows two ints.
        val message = error.value?.getPointer(GERROR_MESSAGE_OFFSET)?.getString(0)
        logger.log(Level.FINE, "Portal file chooser unavailable ($what): ${message ?: "no details"}")
        error.value?.let(gio::g_error_free)
        return null
    }

    private fun fileFromUri(uri: String): File? = runCatching { File(URI(uri)) }.getOrNull()

    private fun filterText(filter: PlatformShell.FileFilter): String {
        val patterns = filter.extensions
            .flatMap { listOf("*.${it.lowercase()}", "*.${it.uppercase()}") }
            .distinct()
            .joinToString(", ") { "(uint32 0, ${quote(it)})" }
        return "(${quote(filter.description)}, [$patterns])"
    }

    /** A GVariant text-format string literal. */
    private fun quote(value: String): String =
        "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'"

    private class Response(val code: Int, val uris: List<String>)

    /** Collects `Response` signals by request path; GIO calls it on the calling thread. */
    private class ResponseHolder {
        val responses = mutableMapOf<String, Response>()

        // Held here so the native side never calls into a collected callback.
        private var callback: SignalCallback? = null

        fun callback(gio: Gio): SignalCallback =
            SignalCallback { _, _, objectPath, _, _, parameters, _ ->
                if (objectPath != null && parameters != null) responses[objectPath] = parse(gio, parameters)
            }.also { callback = it }

        private fun parse(gio: Gio, parameters: Pointer): Response {
            val codeValue = gio.g_variant_get_child_value(parameters, 0)
            val code = gio.g_variant_get_uint32(codeValue)
            gio.g_variant_unref(codeValue)
            val results = gio.g_variant_get_child_value(parameters, 1)
            val urisValue = gio.g_variant_lookup_value(results, "uris", null)
            val uris = urisValue?.let { array ->
                (0 until gio.g_variant_n_children(array)).map { index ->
                    val item = gio.g_variant_get_child_value(array, index)
                    gio.g_variant_get_string(item, null).also { gio.g_variant_unref(item) }
                }.also { gio.g_variant_unref(array) }
            }.orEmpty()
            gio.g_variant_unref(results)
            return Response(code, uris)
        }
    }

    fun interface SignalCallback : Callback {
        fun invoke(
            connection: Pointer?,
            senderName: String?,
            objectPath: String?,
            interfaceName: String?,
            signalName: String?,
            parameters: Pointer?,
            userData: Pointer?,
        )
    }

    @Suppress("FunctionName", "LongParameterList")
    private interface Gio : Library {
        fun g_bus_get_sync(busType: Int, cancellable: Pointer?, error: PointerByReference?): Pointer?
        fun g_main_context_new(): Pointer
        fun g_main_context_push_thread_default(context: Pointer)
        fun g_main_context_pop_thread_default(context: Pointer)
        fun g_main_context_unref(context: Pointer)
        fun g_main_context_iteration(context: Pointer, mayBlock: Int): Int
        fun g_dbus_connection_signal_subscribe(
            connection: Pointer,
            sender: String?,
            interfaceName: String?,
            member: String?,
            objectPath: String?,
            arg0: String?,
            flags: Int,
            callback: SignalCallback,
            userData: Pointer?,
            userDataFree: Pointer?,
        ): Int
        fun g_dbus_connection_signal_unsubscribe(connection: Pointer, subscriptionId: Int)
        fun g_dbus_connection_call_sync(
            connection: Pointer,
            busName: String,
            objectPath: String,
            interfaceName: String,
            methodName: String,
            parameters: Pointer,
            replyType: Pointer?,
            flags: Int,
            timeoutMillis: Int,
            cancellable: Pointer?,
            error: PointerByReference?,
        ): Pointer?
        fun g_variant_parse(type: Pointer?, text: String, limit: Pointer?, endPointer: Pointer?, error: PointerByReference?): Pointer?
        fun g_variant_get_child_value(value: Pointer, index: Long): Pointer
        fun g_variant_n_children(value: Pointer): Long
        fun g_variant_get_uint32(value: Pointer): Int
        fun g_variant_get_string(value: Pointer, length: Pointer?): String
        fun g_variant_lookup_value(dictionary: Pointer, key: String, expectedType: Pointer?): Pointer?
        fun g_variant_unref(value: Pointer)
        fun g_object_unref(instance: Pointer)
        fun g_error_free(error: Pointer)
    }

    private const val G_BUS_TYPE_SESSION = 2
    private const val GERROR_MESSAGE_OFFSET = 8L
    private const val PORTAL_NAME = "org.freedesktop.portal.Desktop"
    private const val PORTAL_PATH = "/org/freedesktop/portal/desktop"
    private const val RESPONSE_SUCCESS = 0
}
