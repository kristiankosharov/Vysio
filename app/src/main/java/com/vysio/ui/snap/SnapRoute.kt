package com.vysio.ui.snap

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.ui.components.ErrorScreen
import com.vysio.ui.components.ReadingScreen
import com.vysio.ui.components.UnreadableScreen
import com.vysio.ui.notes.NotesScreen
import com.vysio.ui.review.ReviewScreen
import java.io.File

/** Owns the camera and picker launchers, and shows the screen that matches the state. */
@Composable
fun SnapRoute(
    onOpenNote: (Long) -> Unit,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onOpenMemory: () -> Unit,
    onOpenPhotoLab: () -> Unit,
    onOpenMeaningLab: () -> Unit,
    onOpenSearchTest: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenAttackLab: () -> Unit,
    onOpenCosts: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenThisWeek: () -> Unit,
    onOpenProduction: () -> Unit,
    vm: SnapViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by vm.state

    // Saveable: the camera app may take long enough for a rotation, or even process death.
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        cameraUri?.takeIf { saved }?.let { vm.onPhoto(it.toString()) }
        cameraUri = null
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.onPhoto(it.toString()) }
    }
    val takePhoto = {
        newCameraUri(context).also { cameraUri = it }.let(takePicture::launch)
    }
    val choosePhoto = {
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    AnimatedContent(
        targetState = state.snap,
        contentKey = { it::class }, // animate between screens, not on every change within one
        transitionSpec = {
            (fadeIn(tween(350, delayMillis = 90)) + scaleIn(tween(350, delayMillis = 90), initialScale = 0.92f))
                .togetherWith(fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 1.04f))
        },
        label = "screen",
    ) { snap ->
        when (snap) {
            SnapUiState.Idle -> NotesScreen(
                state.notes,
                onTakePhoto = takePhoto,
                onChoosePhoto = choosePhoto,
                onOpenNote = onOpenNote,
                menuOpen = menuOpen,
                onMenuOpenChange = onMenuOpenChange,
                onOpenMemory = onOpenMemory,
                onOpenPhotoLab = onOpenPhotoLab,
                onOpenMeaningLab = onOpenMeaningLab,
                onOpenSearchTest = onOpenSearchTest,
                onOpenExam = onOpenExam,
                onOpenAttackLab = onOpenAttackLab,
                onOpenCosts = onOpenCosts,
                onOpenHealth = onOpenHealth,
                onOpenThisWeek = onOpenThisWeek,
                onOpenProduction = onOpenProduction,
            )
            SnapUiState.Reading -> {
                BackHandler(onBack = vm::close)
                ReadingScreen()
            }
            is SnapUiState.Review -> {
                BackHandler(onBack = vm::discard)
                ReviewScreen(snap.note, snap.unsure, onSave = vm::save, onDiscard = vm::discard)
            }
            SnapUiState.Unreadable -> {
                BackHandler(onBack = vm::close)
                UnreadableScreen(onRetake = { vm.close(); takePhoto() }, onCancel = vm::close)
            }
            is SnapUiState.Error -> {
                BackHandler(onBack = vm::close)
                ErrorScreen(snap.reason.message(), onRetry = vm::retry, onCancel = vm::close)
            }
        }
    }
}

/** The camera writes here; the data layer then keeps its own small copy in filesDir. */
private fun newCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "snaps").apply { mkdirs() }
    val file = File(dir, "snap-${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
