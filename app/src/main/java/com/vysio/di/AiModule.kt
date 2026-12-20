package com.vysio.di

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.Tool
import com.vysio.data.ai.ToolChatStarter
import com.vysio.data.ai.answerSchema
import com.vysio.data.ai.noteSchema
import com.vysio.data.ai.notesAnswerInstruction
import com.vysio.data.ai.photoReaderInstruction
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/** The Gemini model that turns a photo into a note. Other features will add their own qualifiers. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class PhotoReaderModel

/** The Gemini model that answers questions from the user's notes, with citations. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class NotesAnswerModel

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    @Provides @Singleton @PhotoReaderModel
    fun photoReaderModel(): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = "gemini-3.5-flash-lite",
                systemInstruction = content { text(photoReaderInstruction) },
                generationConfig = generationConfig {
                    temperature = 0f // steady answers
                    responseMimeType = "application/json"
                    responseSchema = noteSchema
                },
            )

    @Provides @Singleton @NotesAnswerModel
    fun notesAnswerModel(): GenerativeModel = buildNotesAnswerModel(notesAnswerInstruction())

    /** Public so an experiment can build one with a rule taken out. */
    fun buildNotesAnswerModel(instruction: String): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = "gemini-3.5-flash-lite",
                systemInstruction = content { text(instruction) },
                generationConfig = generationConfig {
                    temperature = 0f
                    responseMimeType = "application/json"
                    responseSchema = answerSchema
                },
            )

    /** A fresh chat for each message: the time in its rules is always now. */
    @Provides
    fun toolChatStarter(): ToolChatStarter = ToolChatStarter { tools, instruction ->
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig { temperature = 0f },
                tools = listOf(Tool.functionDeclarations(tools)),
                systemInstruction = content { text(instruction) },
            )
            .startChat()
    }
}
