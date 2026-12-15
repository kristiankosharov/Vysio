package com.vysio.di

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.vysio.data.ai.noteSchema
import com.vysio.data.ai.photoReaderInstruction
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/** The Gemini model that turns a photo into a note. Other features will add their own qualifiers. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class PhotoReaderModel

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
}
