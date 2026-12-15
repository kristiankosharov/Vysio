package com.vysio.ui.snap

import com.vysio.data.model.PhotoError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoErrorMessageTest {

    @Test fun everyErrorHasItsOwnMessage() {
        val messages = PhotoError.entries.map { it.message() }
        assertTrue(messages.all { it.isNotBlank() })
        assertEquals(PhotoError.entries.size, messages.toSet().size)
    }

    @Test fun quotaTellsTheUserToWait() {
        assertTrue(PhotoError.QUOTA.message().contains("minute"))
    }
}
