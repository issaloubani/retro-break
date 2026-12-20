package com.github.issaloubani.retrobreak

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
import org.cef.network.CefRequest
import org.cef.network.CefResponse
import java.io.IOException

internal const val ORIGIN = "https://retrobreak.local"

/** Largest ROM served. Real NES cartridges top out around 1 MB. */
private const val MAX_ROM_BYTES = 8L * 1024 * 1024

private val WEB_FILES = mapOf(
    "/web/index.html" to "text/html",
    "/web/jsnes.min.js" to "text/javascript",
)

/** Bytes and MIME type for a path under [ORIGIN], or null for 404. Only the page, JSNES and the game are served. */
internal fun serve(path: String, rom: () -> ByteArray?): Pair<ByteArray, String>? = when (path) {
    in WEB_FILES -> GameRequestHandler::class.java.getResourceAsStream(path)?.use { it.readBytes() }?.to(WEB_FILES.getValue(path))
    "/web/rom" -> rom()?.to("application/octet-stream")
    else -> null
}

/** Serves [serve] under [ORIGIN] and blocks every other network request: the game runs offline. */
internal class GameRequestHandler(private val file: VirtualFile) : CefRequestHandlerAdapter() {
    private val blocking = object : CefResourceRequestHandlerAdapter() {
        override fun onBeforeResourceLoad(browser: CefBrowser?, frame: CefFrame?, request: CefRequest?) = true
    }

    private val serving = object : CefResourceRequestHandlerAdapter() {
        override fun getResourceHandler(browser: CefBrowser?, frame: CefFrame?, request: CefRequest): CefResourceHandler =
            BytesHandler(request.url.removePrefix(ORIGIN).substringBefore('?').substringBefore('#'))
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

    private fun readRom(): ByteArray? = try {
        if (file.length > MAX_ROM_BYTES) null else file.contentsToByteArray(false)
    } catch (e: IOException) {
        null
    }

    private inner class BytesHandler(private val path: String) : CefResourceHandlerAdapter() {
        private var body: Pair<ByteArray, String>? = null
        private var offset = 0

        override fun processRequest(request: CefRequest, callback: CefCallback): Boolean {
            body = serve(path, ::readRom)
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
