package com.belugachat.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.belugachat.app.chat.AttachmentStore
import com.belugachat.app.chat.ChatEngine
import com.belugachat.app.data.AppDatabase
import com.belugachat.app.data.MessageStatus
import com.belugachat.app.data.ModelEntity
import com.belugachat.app.data.Part
import com.belugachat.app.data.ProviderEntity
import com.belugachat.app.data.ProviderKind
import com.belugachat.app.data.ProviderRepository
import com.belugachat.app.data.Reasoning
import com.belugachat.app.data.Role
import com.belugachat.app.data.SecretCipher
import com.belugachat.app.data.SettingsStore
import com.belugachat.app.ext.ExtensionsRepository
import com.belugachat.app.ext.McpConnections
import com.belugachat.app.llm.Content
import com.belugachat.app.llm.LlmMessage
import com.belugachat.app.llm.LlmRequest
import com.belugachat.app.llm.OpenAiClient
import com.belugachat.app.llm.StreamEvent
import com.belugachat.app.tools.ToolRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstantStopTest {
    private lateinit var serverSocket: ServerSocket
    private lateinit var db: AppDatabase
    private lateinit var scope: CoroutineScope
    private val releaseServer = CountDownLatch(1)

    private val passThroughCipher = object : SecretCipher {
        override fun encrypt(plain: String): String = plain
        override fun decrypt(encoded: String): String = encoded
    }

    @Before
    fun setUp() {
        serverSocket = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        releaseServer.countDown()
        runCatching { serverSocket.close() }
        scope.cancel()
        db.close()
    }

    private fun startHangingSseServer(firstText: String): String {
        thread(isDaemon = true) {
            runCatching {
                serverSocket.accept().use { client ->
                    val input = client.getInputStream().bufferedReader()
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val out = client.getOutputStream()
                    val header = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n"
                    val event = "data: {\"choices\":[{\"delta\":{\"content\":\"$firstText\"}}]}\n\n"
                    out.write((header + event).toByteArray(Charsets.UTF_8))
                    out.flush()
                    // Hold socket open until client cancels or test finishes.
                    releaseServer.await(20, TimeUnit.SECONDS)
                }
            }
        }
        return "http://127.0.0.1:${serverSocket.localPort}/v1"
    }

    @Test
    fun openAiStreamCancelsImmediatelyWhileHanging() = runBlocking {
        val baseUrl = startHangingSseServer("Hello")
        val client = OpenAiClient(baseUrl, "sk", "openai")
        val seen = mutableListOf<String>()
        val job = launch(Dispatchers.IO) {
            client.stream(LlmRequest("gpt-5", "", listOf(LlmMessage("user", listOf(Content.Text("hi")))))).collect {
                if (it is StreamEvent.TextDelta) seen += it.text
            }
        }
        val deadline = System.currentTimeMillis() + 3000
        while (seen.isEmpty() && System.currentTimeMillis() < deadline) {
            delay(10)
        }
        assertTrue("Expected first streamed chunk before cancellation", seen.isNotEmpty())

        val startCancel = System.currentTimeMillis()
        job.cancel()
        withTimeout(500) { job.join() }
        val elapsed = System.currentTimeMillis() - startCancel
        assertTrue("Expected cancellation in <500ms, took ${elapsed}ms", elapsed < 500)
    }

    @Test
    fun chatEngineStopFlipsStateImmediatelyAndPersistsStoppedMessage() = runBlocking {
        val baseUrl = startHangingSseServer("Partial answer")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsStore(context)
        val providers = ProviderRepository(db, passThroughCipher)
        val extensions = ExtensionsRepository(context, db, passThroughCipher, McpConnections())
        val tools = ToolRegistry(db, extensions)
        val attachments = AttachmentStore(context)
        val engine = ChatEngine(db, providers, tools, extensions, attachments, settings, scope)

        db.providers().upsertProvider(
            ProviderEntity("p1", "Mock", ProviderKind.OPENAI, "custom", baseUrl, "sk", 1L, true),
        )
        db.providers().insertModels(listOf(ModelEntity("p1", "m1", "Mock Model", true, 0)))

        val conv = engine.createConversation("p1", "m1", Reasoning.DEFAULT)
        val sendJob = launch { engine.send(conv.id, "Write a long essay", emptyList()) }

        // Wait until the first partial text chunk is published in live state.
        withTimeout(3000) {
            engine.live.first { map ->
                val run = map[conv.id]
                run != null && run.parts.filterIsInstance<Part.Text>().any { it.text.contains("Partial") }
            }
        }
        assertTrue(engine.isRunning(conv.id))

        val t0 = System.currentTimeMillis()
        engine.stop(conv.id)
        // Immediately after stop(), isRunning must be false and live.stopping must be true.
        assertFalse(engine.isRunning(conv.id))
        assertTrue(engine.live.value[conv.id]?.stopping == true)

        withTimeout(1000) {
            engine.live.first { !it.containsKey(conv.id) }
        }
        val elapsed = System.currentTimeMillis() - t0
        assertTrue("Stop took too long: ${elapsed}ms", elapsed < 1000)
        sendJob.join()

        val assistant = db.chats().messages(conv.id).last { it.role == Role.ASSISTANT }
        assertEquals(MessageStatus.STOPPED, assistant.status)
        assertNull(assistant.error)
        assertTrue(assistant.plainText.contains("Partial"))
    }
}
