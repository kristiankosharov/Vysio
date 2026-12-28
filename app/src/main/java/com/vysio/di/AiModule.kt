package com.vysio.di

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.ai.type.Tool
import com.vysio.data.ai.ANSWER_MODEL
import com.vysio.data.ai.JudgeCaller
import com.vysio.data.ai.ToolChatStarter
import com.vysio.data.ai.verdictSchema
import com.vysio.data.ai.answerSchema
import com.vysio.data.ai.screenInstruction
import com.vysio.data.ai.screenSchema
import com.vysio.data.ai.AiToolkit
import com.vysio.data.model.Feature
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

/** Day 27: the Gemini model that designs the This week screen from the catalogue's blocks. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ScreenDesignModel

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    @Provides @Singleton @PhotoReaderModel
    fun photoReaderModel(): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = ANSWER_MODEL,
                systemInstruction = content { text(photoReaderInstruction) },
                generationConfig = generationConfig {
                    temperature = 0f // steady answers
                    responseMimeType = "application/json"
                    responseSchema = noteSchema
                },
            )

    @Provides @Singleton @NotesAnswerModel
    fun notesAnswerModel(): GenerativeModel = buildNotesAnswerModel(notesAnswerInstruction())

    @Provides @Singleton @ScreenDesignModel
    fun screenDesignModel(): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = ANSWER_MODEL,
                systemInstruction = content { text(screenInstruction) },
                generationConfig = generationConfig {
                    temperature = 0f
                    responseMimeType = "application/json"
                    responseSchema = screenSchema
                    maxOutputTokens = 1_000 // ten short blocks
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
            )

    /** Public so an experiment can build one with a rule taken out. */
    fun buildNotesAnswerModel(instruction: String): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = ANSWER_MODEL,
                systemInstruction = content { text(instruction) },
                generationConfig = generationConfig {
                    temperature = 0f
                    responseMimeType = "application/json"
                    responseSchema = answerSchema
                    maxOutputTokens = 300 // Day 25: an answer is 1 to 3 sentences
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL } // Day 25: thinking is billed as output
                },
            )

    /** A fresh chat for each message: the time in its rules is always now. */
    @Provides
    fun toolChatStarter(): ToolChatStarter = ToolChatStarter { tools, instruction ->
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = ANSWER_MODEL,
                generationConfig = generationConfig { temperature = 0f },
                tools = listOf(Tool.functionDeclarations(tools)),
                systemInstruction = content { text(instruction) },
            )
            .startChat()
    }

    /** The exam's judge. One model per model name and rubric, built on first use. */
    @Provides @Singleton
    fun judgeCaller(toolkit: AiToolkit): JudgeCaller {
        val models = mutableMapOf<Pair<String, String>, GenerativeModel>()
        return JudgeCaller { model, instruction, prompt ->
            val judge = synchronized(models) {
                models.getOrPut(model to instruction) {
                    Firebase.ai(backend = GenerativeBackend.googleAI())
                        .generativeModel(
                            modelName = model,
                            systemInstruction = content { text(instruction) },
                            generationConfig = generationConfig {
                                temperature = 0f
                                responseMimeType = "application/json"
                                responseSchema = verdictSchema
                            },
                        )
                }
            }
            toolkit.call(Feature.JUDGE, model) { judge.generateContent(prompt) }.text.orEmpty()
        }
    }
}
