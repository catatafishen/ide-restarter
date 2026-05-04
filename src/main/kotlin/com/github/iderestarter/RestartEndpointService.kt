package com.github.iderestarter

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.logger
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * Lightweight HTTP server that listens on localhost and exposes a `/api/ide-restarter/restart`
 * endpoint. A POST triggers the IDE's built-in restart action.
 */
@Service(Service.Level.APP)
class RestartEndpointService {

    private val log = logger<RestartEndpointService>()

    @Volatile
    private var server: HttpServer? = null

    val port: Int get() = server?.address?.port ?: -1

    fun start() {
        if (server != null) return

        val srv = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        srv.createContext("/api/ide-restarter/restart") { exchange ->
            if (exchange.requestMethod != "POST") {
                val msg = "Method not allowed. Use POST."
                exchange.sendResponseHeaders(405, msg.length.toLong())
                exchange.responseBody.use { it.write(msg.toByteArray()) }
                return@createContext
            }
            log.info("Restart request received — scheduling IDE restart")
            val msg = "Restarting IDE..."
            exchange.sendResponseHeaders(200, msg.length.toLong())
            exchange.responseBody.use { it.write(msg.toByteArray()) }

            ApplicationManager.getApplication().invokeLater {
                ApplicationManager.getApplication().restart()
            }
        }

        srv.createContext("/api/ide-restarter/ping") { exchange ->
            val msg = "ok"
            exchange.sendResponseHeaders(200, msg.length.toLong())
            exchange.responseBody.use { it.write(msg.toByteArray()) }
        }

        srv.start()
        server = srv
        log.info("IDE Restarter listening on http://localhost:${srv.address.port}")
    }

    fun stop() {
        server?.stop(0)
        server = null
        log.info("IDE Restarter endpoint stopped")
    }
}
