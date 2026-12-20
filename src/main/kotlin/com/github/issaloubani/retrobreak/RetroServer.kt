package com.github.issaloubani.retrobreak

import com.google.gson.Gson
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.callback.CefCallback
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.handler.CefResourceHandler
import org.cef.handler.CefResourceHandlerAdapter
import org.cef.handler.CefResourceRequestHandler
import org.cef.handler.CefResourceRequestHandlerAdapter
import org.cef.misc.BoolRef
import org.cef.misc.IntRef
import org.cef.misc.StringRef
import org.cef.network.CefPostDataElement
import org.cef.network.CefRequest
import org.cef.network.CefResponse
import java.io.File
import java.io.IOException
import java.util.Vector

internal const val ORIGIN = "https://retrobreak.local"

private val WEB_FILES = mapOf(
    "/web/index.html" to "text/html",
    "/web/library.html" to "text/html",
    "/web/jsnes.min.js" to "text/javascript",
)

private const val JSON = "application/json"
private val OK = "{}".toByteArray() to JSON

/**
 * Serves the pages, the game and its saves under [ORIGIN], and blocks every other network request: everything runs offline.
 * [game] is the ROM for a game tab; the library tab has none and may ask to open games and settings in [project].
 */
internal class RetroServer(private val project: Project, private val game: VirtualFile?) : CefRequestHandlerAdapter() {
    private val rom: ByteArray? by lazy {
        try {
            game?.takeIf { it.length <= MAX_ROM_BYTES }?.contentsToByteArray(false)
        } catch (e: IOException) {
            null
        }
    }
    private val gameId: String? by lazy { rom?.let(RetroStore::gameId) }

    /** Bytes and MIME type for a request, or null for 404. Runs on a CEF IO thread. */
    private fun respond(method: String, path: String, query: String, body: ByteArray?): Pair<ByteArray, String>? {
        val post = method == "POST"
        if (!post && path in WEB_FILES) {
            return RetroServer::class.java.getResourceAsStream(path)?.use { it.readBytes() }?.to(WEB_FILES.getValue(path))
        }
        val kind = when (path) {
            "/api/state" -> if (query == "slot=manual") SaveKind.MANUAL_STATE else SaveKind.AUTO_STATE
            "/api/battery" -> SaveKind.BATTERY
            "/api/cover" -> SaveKind.COVER
            else -> null
        }
        return when {
            path == "/web/rom" && !post -> rom?.to("application/octet-stream")
            path == "/web/config.json" && !post -> RetroBreakSettings.get().configJson().toByteArray() to JSON
            path == "/api/game" && !post -> gameId?.let { id ->
                val info = mapOf(
                    "id" to id,
                    "name" to game!!.nameWithoutExtension,
                    "hasAuto" to RetroStore.has(id, SaveKind.AUTO_STATE),
                    "hasCover" to RetroStore.has(id, SaveKind.COVER),
                )
                Gson().toJson(info).toByteArray() to JSON
            }
            kind != null && post -> gameId?.takeIf { body != null && RetroStore.write(it, kind, body) }?.let { OK }
            kind != null -> gameId?.let { RetroStore.read(it, kind) }?.to(if (kind == SaveKind.COVER) "image/png" else "application/octet-stream")
            path == "/api/open-library" && post -> OK.also { onEdt { openLibrary(project) } }
            // Library tab only: covers of any game, the game list and actions in the IDE.
            game != null -> null
            path.startsWith("/api/covers/") && !post ->
                RetroStore.read(path.removePrefix("/api/covers/").removeSuffix(".png"), SaveKind.COVER)?.to("image/png")
            path == "/api/library" && !post -> Gson().toJson(RetroStore.library()).toByteArray() to JSON
            path == "/api/play" && post -> {
                val id = body?.toString(Charsets.UTF_8)
                RetroStore.library().firstOrNull { it.id == id }?.let { onEdt { open(File(it.path)) } }?.let { OK }
            }
            path == "/api/add" && post -> OK.also {
                onEdt {
                    val descriptor = FileChooserDescriptorFactory.createSingleFileDescriptor("nes").withTitle("Pick a NES Game")
                    FileChooser.chooseFile(descriptor, project, null) { FileEditorManager.getInstance(project).openFile(it, true) }
                }
            }
            path == "/api/settings" && post -> OK.also {
                onEdt { ShowSettingsUtil.getInstance().showSettingsDialog(project, RetroBreakConfigurable::class.java) }
            }
            path == "/api/crt" && post -> OK.also { RetroBreakSettings.get().state.crtEffect = body?.toString(Charsets.UTF_8) == "true" }
            else -> null
        }
    }

    private fun onEdt(action: () -> Unit) = ApplicationManager.getApplication().invokeLater {
        if (!project.isDisposed) action()
    }

    private fun open(file: File) {
        LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file)?.let { FileEditorManager.getInstance(project).openFile(it, true) }
    }

    private val blocking = object : CefResourceRequestHandlerAdapter() {
        override fun onBeforeResourceLoad(browser: CefBrowser?, frame: CefFrame?, request: CefRequest?) = true
    }

    private val serving = object : CefResourceRequestHandlerAdapter() {
        override fun getResourceHandler(browser: CefBrowser?, frame: CefFrame?, request: CefRequest): CefResourceHandler = BytesHandler()
    }

    override fun getResourceRequestHandler(
        browser: CefBrowser?,
        frame: CefFrame?,
        request: CefRequest,
        isNavigation: Boolean,
        isDownload: Boolean,
        requestInitiator: String?,
        disableDefaultHandling: BoolRef?,
    ): CefResourceRequestHandler? {
        val url = request.url ?: return null
        return when {
            url.startsWith("$ORIGIN/") -> serving
            url.substringBefore(':').lowercase() in setOf("http", "https", "ws", "wss", "ftp") -> blocking
            else -> null // blob: (the audio worklet) and data: stay inside the browser
        }
    }

    private fun bodyOf(request: CefRequest): ByteArray? {
        val elements = Vector<CefPostDataElement>()
        request.postData?.getElements(elements) ?: return null
        var total = 0
        val parts = elements.map { element ->
            val bytes = ByteArray(element.bytesCount)
            element.getBytes(bytes.size, bytes)
            total += bytes.size
            if (total > SaveKind.AUTO_STATE.maxBytes) return null
            bytes
        }
        return parts.fold(ByteArray(0)) { acc, part -> acc + part }
    }

    private inner class BytesHandler : CefResourceHandlerAdapter() {
        private var body: Pair<ByteArray, String>? = null
        private var offset = 0

        override fun processRequest(request: CefRequest, callback: CefCallback): Boolean {
            val target = request.url.removePrefix(ORIGIN).substringBefore('#')
            val method = request.method?.uppercase() ?: "GET"
            body = respond(method, target.substringBefore('?'), target.substringAfter('?', ""), if (method == "POST") bodyOf(request) else null)
            callback.Continue()
            return true
        }

        override fun getResponseHeaders(response: CefResponse, responseLength: IntRef, redirectUrl: StringRef) {
            val b = body
            response.status = if (b == null) 404 else 200
            response.mimeType = b?.second ?: "text/plain"
            response.setHeaderByName("Cache-Control", "no-cache", true)
            responseLength.set(b?.first?.size ?: 0)
        }

        override fun readResponse(dataOut: ByteArray, bytesToRead: Int, bytesRead: IntRef, callback: CefCallback): Boolean {
            val bytes = body?.first ?: return false.also { bytesRead.set(0) }
            val n = minOf(bytesToRead, bytes.size - offset)
            if (n <= 0) {
                bytesRead.set(0)
                return false
            }
            System.arraycopy(bytes, offset, dataOut, 0, n)
            offset += n
            bytesRead.set(n)
            return true
        }
    }
}
