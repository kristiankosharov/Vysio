package com.vysio.domain.usecase

import com.vysio.data.model.PhotoReading
import com.vysio.data.repository.PhotoRepository
import javax.inject.Inject

class ReadPhotoUseCase @Inject constructor(private val photos: PhotoRepository) {
    suspend operator fun invoke(uri: String): PhotoReading = photos.read(uri)
}
