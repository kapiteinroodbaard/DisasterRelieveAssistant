package org.disasterrelieveassistant.share

import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.core.i18n.tr
import android.content.Context
import org.disasterrelieveassistant.BuildConfig
import org.disasterrelieveassistant.ui.InstallSteps
import java.io.BufferedInputStream
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Minimale HTTP-server die de eigen APK aanbiedt op het lokale netwerk (spec app-distribution, design D11).
 * Een ander toestel opent de URL uit de QR-code in de browser en downloadt het installatiebestand.
 */
class ApkServer(context: Context) {
    private val apk = File(context.applicationInfo.sourceDir)
    val fileName = "DisasterRelieveAssistant-v${BuildConfig.VERSION_NAME}.apk"
    private var server: ServerSocket? = null
    @Volatile var downloads = 0
        private set

    val port: Int get() = server?.localPort ?: 0

    fun start(): Int {
        server?.let { return it.localPort }
        val s = runCatching { ServerSocket(PORT) }.getOrElse { ServerSocket(0) }
        server = s
        thread(name = "apk-server", isDaemon = true) {
            while (!s.isClosed) {
                val c = runCatching { s.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { handle(c) }; runCatching { c.close() } }
            }
        }
        return s.localPort
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    private fun handle(c: Socket) {
        c.soTimeout = 30_000
        val input = BufferedInputStream(c.getInputStream())
        // Browsers met "alleen HTTPS" (Firefox, IronFox) proberen eerst TLS op deze poort. Zonder antwoord zou de
        // pagina blijven laden; direct sluiten laat de browser terugvallen op http of de knop "doorgaan" tonen.
        input.mark(1)
        val first = input.read()
        if (first < 0 || first == TLS_HANDSHAKE) return
        input.reset()
        val reader = input.bufferedReader()
        val requestLine = reader.readLine() ?: return
        while (true) { val l = reader.readLine() ?: break; if (l.isEmpty()) break }
        val parts = requestLine.split(" ")
        val head = parts.firstOrNull() == "HEAD" // alleen de kopregels, niet de hele APK
        val path = parts.getOrNull(1) ?: "/"
        val out = c.getOutputStream()
        if (path.endsWith(".apk")) {
            out.write(
                ("HTTP/1.1 200 OK\r\nContent-Type: application/vnd.android.package-archive\r\nContent-Length: ${apk.length()}\r\n" +
                    "Content-Disposition: attachment; filename=\"$fileName\"\r\nConnection: close\r\n\r\n").toByteArray(),
            )
            if (!head) {
                apk.inputStream().use { it.copyTo(out) }
                downloads++
            }
        } else {
            val html = """<!doctype html><html lang="${I18n.code}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Rampenhulp</title></head><body style="font-family:sans-serif;padding:16px">
                <h2>${tr("Rampenhulp installeren")}</h2>
                <p><a href="/$fileName" style="font-size:1.3em">${tr("%s downloaden", fileName)}</a> (${apk.length() / 1024 / 1024} MB)</p>
                <p>${tr("Je telefoon toont onderweg een paar waarschuwingen. Dat is normaal: de app komt niet uit een app-winkel.")}</p>
                <ol>${InstallSteps.joinToString("") { (step, warning) -> "<li><b>${escape(step)}</b>" + (warning?.let { "<br>" + escape(it) } ?: "") + "</li>" }}</ol>
                </body></html>""".toByteArray()
            out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n".toByteArray())
            if (!head) out.write(html)
        }
        out.flush()
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    companion object {
        const val PORT = 8080
        private const val TLS_HANDSHAKE = 0x16
    }
}
