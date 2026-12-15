package com.vysio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vysio.ui.components.AuroraBackground
import com.vysio.ui.experiment.ExperimentRoute
import com.vysio.ui.snap.SnapRoute

private enum class Screen { Notes, Lab }

/** The two top-level screens. The Lab slides in from the right; back slides it out again. */
@Composable
fun VysioRoot() {
    var screen by rememberSaveable { mutableStateOf(Screen.Notes) }
    AuroraBackground {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                if (targetState == Screen.Lab) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "root",
        ) { target ->
            when (target) {
                Screen.Notes -> SnapRoute(onOpenLab = { screen = Screen.Lab })
                Screen.Lab -> {
                    BackHandler { screen = Screen.Notes }
                    ExperimentRoute(onBack = { screen = Screen.Notes })
                }
            }
        }
    }
}
