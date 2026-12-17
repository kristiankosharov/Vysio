package com.vysio.ui.snap

import com.vysio.data.model.Note
import com.vysio.domain.model.NoteDraft
import com.vysio.data.model.NoteKind
import com.vysio.data.model.PhotoError
import com.vysio.data.model.PhotoReading
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.PhotoRepository
import com.vysio.domain.usecase.DiscardPhotoUseCase
import com.vysio.domain.usecase.ObserveNotesUseCase
import com.vysio.domain.usecase.ReadPhotoUseCase
import com.vysio.domain.usecase.SaveNoteUseCase
import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapViewModelTest {

    private val note = Note(
        kind = NoteKind.BILL, title = "Bill", text = "Total 10", date = null,
        amount = 10.0, todos = emptyList(), photoPath = "/p.jpg",
    )

    private class FakeNotes : NoteRepository {
        val saved = MutableStateFlow<List<Note>>(emptyList())
        override fun observeAll(): Flow<List<Note>> = saved
        override suspend fun getAll() = saved.value
        override suspend fun getById(id: Long) = saved.value.firstOrNull { it.id == id }
        override suspend fun insert(note: Note): Long { saved.value = listOf(note) + saved.value; return 1 }
    }

    private class FakePhotos(var reading: PhotoReading) : PhotoRepository {
        val deleted = mutableListOf<String>()
        var reads = 0
        var gate: CompletableDeferred<Unit>? = null // set it to hold a read open
        override suspend fun read(uri: String): PhotoReading { reads++; gate?.await(); return reading }
        override suspend fun delete(photoPath: String) { deleted += photoPath }
    }

    private val notes = FakeNotes()
    private val index = com.vysio.testing.FakeIndexScheduler()
    private val photos = FakePhotos(PhotoReading.Read(note, listOf("10")))

    /** As in the AppState docs: the ViewModel runs in the test's background scope and dispatcher. */
    private fun TransformTestScope.newViewModel() = SnapViewModel(
        ObserveNotesUseCase(notes), ReadPhotoUseCase(photos),
        SaveNoteUseCase(notes, index), DiscardPhotoUseCase(photos),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    /** Run the launched work, then let the transform recompose with what changed. */
    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun aReadPhotoGoesToReview() = transformTest {
        val vm = newViewModel()
        vm.onPhoto("content://x")
        settle()
        assertEquals(SnapUiState.Review(note, listOf("10")), vm.state.value.snap)
    }

    @Test fun saveStoresTheEditsAndGoesBackToTheList() = transformTest {
        val vm = newViewModel()
        vm.onPhoto("content://x")
        settle()
        vm.save(NoteDraft("Power bill", null, "12", "Pay", "Total 12"))
        settle()
        assertEquals(SnapUiState.Idle, vm.state.value.snap)
        assertEquals("Power bill", notes.saved.value.single().title)
        assertEquals(12.0, notes.saved.value.single().amount!!, 0.0)
        assertEquals(1, index.requests) // indexed for search after the save
    }

    @Test fun savedNotesShowUpInTheState() = transformTest {
        val vm = newViewModel()
        vm.onPhoto("content://x")
        settle()
        vm.save(NoteDraft("Power bill", null, "12", "Pay", "Total 12"))
        settle()
        assertEquals(listOf("Power bill"), vm.state.value.notes.map { it.title })
    }

    @Test fun discardDeletesThePhotoAndSavesNothing() = transformTest {
        val vm = newViewModel()
        vm.onPhoto("content://x")
        settle()
        vm.discard()
        settle()
        assertEquals(SnapUiState.Idle, vm.state.value.snap)
        assertEquals(listOf("/p.jpg"), photos.deleted)
        assertEquals(emptyList<Note>(), notes.saved.value)
    }

    @Test fun unreadableAndFailuresGetTheirOwnStates() = transformTest {
        val vm = newViewModel()
        photos.reading = PhotoReading.Unreadable
        vm.onPhoto("content://x")
        settle()
        assertEquals(SnapUiState.Unreadable, vm.state.value.snap)

        photos.reading = PhotoReading.Failed(PhotoError.QUOTA)
        vm.onPhoto("content://x")
        settle()
        assertEquals(SnapUiState.Error(PhotoError.QUOTA), vm.state.value.snap)
    }

    @Test fun retryReadsTheSamePhotoAgain() = transformTest {
        val vm = newViewModel()
        photos.reading = PhotoReading.Failed(PhotoError.SERVICE)
        vm.onPhoto("content://x")
        settle()
        photos.reading = PhotoReading.Read(note, emptyList())
        vm.retry()
        settle()
        assertEquals(2, photos.reads)
        assertEquals(SnapUiState.Review(note, emptyList()), vm.state.value.snap)
    }

    @Test fun closeLeavesAnErrorWithoutSavingAnything() = transformTest {
        val vm = newViewModel()
        photos.reading = PhotoReading.Failed(PhotoError.SERVICE)
        vm.onPhoto("content://x")
        settle()
        vm.close()
        settle()
        assertEquals(SnapUiState.Idle, vm.state.value.snap)
        assertEquals(emptyList<Note>(), notes.saved.value)
    }

    @Test fun retryWithoutAPhotoJustCloses() = transformTest {
        val vm = newViewModel()
        vm.retry()
        settle()
        assertEquals(SnapUiState.Idle, vm.state.value.snap)
        assertEquals(0, photos.reads)
    }

    @Test fun saveAndDiscardDoNothingOutsideReview() = transformTest {
        val vm = newViewModel()
        vm.save(NoteDraft("x", null, "", "", ""))
        vm.discard()
        settle()
        assertEquals(emptyList<Note>(), notes.saved.value)
        assertEquals(emptyList<String>(), photos.deleted)
    }

    @Test fun showsReadingWhileGeminiWorks() = transformTest {
        val vm = newViewModel()
        photos.gate = CompletableDeferred()
        vm.onPhoto("content://x")
        settle()
        assertEquals(SnapUiState.Reading, vm.state.value.snap)

        photos.gate!!.complete(Unit)
        settle()
        assertEquals(SnapUiState.Review(note, listOf("10")), vm.state.value.snap)
    }
}
