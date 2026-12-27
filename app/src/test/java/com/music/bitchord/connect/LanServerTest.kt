package com.music.bitchord.connect

import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanServerTest {

    /** The build leaves kotlin-reflect out for the start's sake; the server must do without it. */
    @Test
    fun theServerAnswersWithoutKotlinReflect() {
        assertTrue(runCatching { Class.forName("kotlin.reflect.jvm.internal.ReflectionFactoryImpl") }.isFailure)
        val server = embeddedServer(CIO, host = "127.0.0.1", port = 0) {
            install(WebSockets)
            routing {
                webSocket("/ws") { for (frame in incoming) if (frame is Frame.Text) send(Frame.Text("echo " + frame.readText())) }
            }
        }.start(wait = false)
        try {
            val port = runBlocking { server.engine.resolvedConnectors().first().port }
            val got = LinkedBlockingQueue<String>()
            OkHttpClient().newWebSocket(
                Request.Builder().url("ws://127.0.0.1:$port/ws").build(),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) { webSocket.send("hej") }
                    override fun onMessage(webSocket: WebSocket, text: String) { got.add(text) }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { got.add(t.toString()) }
                },
            )
            assertEquals("echo hej", got.poll(20, TimeUnit.SECONDS))
        } finally {
            server.stop(0, 0)
        }
    }
}
