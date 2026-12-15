package com.vysio.domain.usecase

import com.vysio.data.repository.PhotoRepository
import javax.inject.Inject

/** The user threw the review away, so the photo copy goes too. */
class DiscardPhotoUseCase @Inject constructor(private val photos: PhotoRepository) {
    suspend operator fun invoke(photoPath: String?) {
        if (photoPath != null) photos.delete(photoPath)
    }
}
