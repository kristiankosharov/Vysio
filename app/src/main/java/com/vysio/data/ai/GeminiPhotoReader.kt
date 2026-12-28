package com.vysio.data.ai

import android.graphics.Bitmap
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.content
import com.vysio.data.cost.CostMeter
import com.vysio.data.model.Feature
import com.vysio.di.PhotoReaderModel
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends one photo to Gemini. The model is a dagger.Lazy: Firebase is touched only on the first real call,
 * so anything that merely depends on this class can be built in a test without Firebase.
 */
@Singleton
class GeminiPhotoReader @Inject constructor(
    @param:PhotoReaderModel private val model: dagger.Lazy<GenerativeModel>,
    private val meter: CostMeter,
) {
    // Image and text in the same content block. Today's date lets the model turn "this Friday" into a date.
    suspend fun ask(photo: Bitmap, feature: Feature = Feature.SNAP, today: LocalDate = LocalDate.now()): GenerateContentResponse =
        meter.metered(feature) {
            model.get().generateContent(
                content {
                    image(photo)
                    text("Today is $today. Turn this photo into a note.")
                }
            )
        }
}
