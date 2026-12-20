package com.vysio.data.repository

import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.ai.ToolChatStarter
import com.vysio.data.model.AnswerError
import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec
import com.vysio.testing.fixedClock
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AssistantRepositoryImplTest {
    private val chat = mockk<Chat>()
    private var declarations: List<FunctionDeclaration> = emptyList()
    private var instruction = ""
    private val repo = AssistantRepositoryImpl(
        ToolChatStarter { tools, rules -> declarations = tools; instruction = rules; chat },
        fixedClock,
    )
    private val specs = listOf(
        ToolSpec("createTask", "Add one task", listOf(ToolParam("title", "What"), ToolParam("due", "When", optional = true))),
    )

    private fun response(text: String?, calls: List<FunctionCallPart> = emptyList()) = mockk<GenerateContentResponse> {
        every { this@mockk.text } returns text
        every { functionCalls } returns calls
    }

    @Test fun startsAChatWithTheToolsAndTheTime() {
        repo.openChat(specs, extraRules = "- Be brief.")
        assertEquals(1, declarations.size)
        assertTrue(instruction.startsWith("You are Vysio, an assistant for the user's notes. It is now 2026-12-20T08:00."))
        assertTrue(instruction.endsWith("- Be brief."))
    }

    @Test fun wordsOrToolCalls() = runTest {
        val args = mapOf("title" to JsonPrimitive("Call the plumber"))
        coEvery { chat.sendMessage("hi") } returns response("Hello!")
        coEvery { chat.sendMessage("silent") } returns response(null)
        coEvery { chat.sendMessage("add it") } returns response(null, listOf(FunctionCallPart("createTask", args, "c1")))
        val session = repo.openChat(specs)

        assertEquals(ModelTurn.Text("Hello!"), session.send("hi"))
        assertEquals(ModelTurn.Text(""), session.send("silent"))
        assertEquals(ModelTurn.Calls(listOf(ToolCall("createTask", args, "c1"))), session.send("add it"))
    }

    @Test fun sendsEveryResultBackInOneMessage() = runTest {
        val sent = slot<Content>()
        coEvery { chat.sendMessage(capture(sent)) } returns response("Done: both added.")
        val a = buildJsonObject { put("status", "created") }
        val b = buildJsonObject { put("status", "already exists") }

        val turn = repo.openChat(specs).sendResults(listOf(ToolResult("createTask", a, "c1"), ToolResult("createTask", b, "c2")))

        assertEquals(ModelTurn.Text("Done: both added."), turn)
        val parts = sent.captured.parts.map { it as FunctionResponsePart }
        assertEquals(listOf("c1", "c2"), parts.map { it.id })
        assertEquals(listOf(a, b), parts.map { it.response })
    }

    @Test fun aLostConnectionIsATurnThatFailed() = runTest {
        coEvery { chat.sendMessage(any<String>()) } throws IOException("no network")
        assertEquals(ModelTurn.Failed(AnswerError.OFFLINE), repo.openChat(specs).send("hi"))
    }
}
